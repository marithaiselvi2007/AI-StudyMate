"""Unified application service coordinating PDF ingestion, RAG chat, summaries, quizzes, flashcards, and progress."""

from __future__ import annotations

import uuid
from pathlib import Path
from typing import Any

from backend.config.settings import Settings
from backend.database.database import StudyDatabase
from backend.embeddings.embeddings import EmbeddingService
from backend.flashcards.service import FlashcardService
from backend.gemini.gemini_service import GeminiService
from backend.pdf_processing.pdf_processor import process_pdf_bytes
from backend.progress.service import ProgressService
from backend.quiz.service import QuizService
from backend.retrieval.retrieval import RetrievalService


class StudyBackendService:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.db = StudyDatabase(settings.sqlite_db_path)
        self.embeddings = EmbeddingService(settings.embedding_model)
        self.retrieval = RetrievalService(self.db, self.embeddings, settings.chroma_persist_dir)
        self.gemini = GeminiService(settings.gemini_api_key, settings.gemini_model)
        self.quiz_service = QuizService(self.db, self.retrieval, self.gemini)
        self.flashcard_service = FlashcardService(self.db, self.retrieval, self.gemini)
        self.progress_service = ProgressService(self.db, self.gemini)

    def ingest_pdf(
        self,
        user_id: str,
        filename: str,
        subject: str,
        pdf_bytes: bytes,
        doc_id: str | None = None,
    ) -> dict[str, Any]:
        doc_key = doc_id or f"doc_{uuid.uuid4().hex[:16]}"
        clean_title = Path(filename or "document.pdf").name
        clean_subject = subject.strip() or "General"

        page_count, pages, chunks = process_pdf_bytes(pdf_bytes)

        upload_dir = Path(self.settings.upload_storage_dir)
        upload_dir.mkdir(parents=True, exist_ok=True)
        stored_path = upload_dir / f"{doc_key}_{clean_title}"
        stored_path.write_bytes(pdf_bytes)

        doc_record = self.db.save_document(
            doc_id=doc_key,
            user_id=user_id,
            title=clean_title,
            subject=clean_subject,
            file_path=str(stored_path),
            file_size_bytes=len(pdf_bytes),
            page_count=page_count,
            chunk_count=len(chunks),
            status="READY",
        )
        self.db.save_chunks(doc_key, user_id, clean_title, clean_subject, chunks)
        self.retrieval.index_document_chunks(user_id, doc_key, clean_title, clean_subject, chunks)
        self.db.log_activity(user_id, clean_subject, clean_title, 5, "PDF_READ")
        return {
            **doc_record,
            "pages_with_text": len(pages),
        }

    def delete_document(self, user_id: str, doc_id: str) -> bool:
        existing = self.db.get_document(doc_id)
        if existing and existing.get("file_path"):
            path = Path(existing["file_path"])
            if path.exists():
                path.unlink(missing_ok=True)
        self.retrieval.delete_document_vectors(doc_id)
        return self.db.delete_document(doc_id, user_id=user_id)

    def ask_chat(
        self,
        user_id: str,
        conversation_id: str,
        subject: str,
        question: str,
        document_id: str | None = None,
        preferred_language: str = "English",
    ) -> dict[str, Any]:
        clean_subject = subject.strip()
        self.db.upsert_conversation(conversation_id, user_id, clean_subject)
        history = self.db.list_conversation_messages(conversation_id, limit=8)

        user_docs = self.db.list_documents(user_id)
        retrieved: list[dict[str, Any]] = []
        strict_pdf_only = bool(document_id)

        if document_id:
            retrieved = self.retrieval.search_chunks(user_id, question, document_id=document_id, top_k=6)
        elif user_docs:
            # Prioritize chunks from documents matching the active subject
            retrieved = self.retrieval.search_chunks(
                user_id=user_id,
                query=question,
                subject=clean_subject or None,
                top_k=6,
            )
            if not clean_subject and retrieved:
                strict_pdf_only = True

        self.db.add_chat_message(
            conversation_id=conversation_id,
            user_id=user_id,
            subject=clean_subject,
            role="user",
            message=question,
        )

        result = self.gemini.answer_question(
            question=question,
            active_subject=clean_subject,
            retrieved_chunks=retrieved,
            recent_history=history,
            preferred_language=preferred_language,
            strict_pdf_only=strict_pdf_only,
        )

        self.db.add_chat_message(
            conversation_id=conversation_id,
            user_id=user_id,
            subject=clean_subject,
            role="model",
            message=result["answer"],
            supported=bool(result["supported"]),
            citations=result["citations"],
            suggested_switch_subject=result.get("suggested_switch_subject", ""),
        )
        self.db.log_activity(user_id, clean_subject or "AI Chat", question[:40], 3, "AI_CHAT")
        return result

    def generate_summary(
        self,
        user_id: str,
        document_id: str,
        topic: str,
        mode: str,
        difficulty: str,
        length: str,
        preferred_language: str = "English",
    ) -> dict[str, Any]:
        doc = self.db.get_document(document_id)
        if not doc:
            raise ValueError("Document not found.")
        query = topic.strip() or doc["title"]
        chunks = self.retrieval.search_chunks(user_id, query, document_id=document_id, top_k=8)
        result = self.gemini.generate_summary(
            document_title=doc["title"],
            topic=topic,
            mode=mode,
            difficulty=difficulty,
            length=length,
            retrieved_chunks=chunks,
            preferred_language=preferred_language,
        )
        self.db.save_summary(
            user_id=user_id,
            document_id=document_id,
            document_title=doc["title"],
            topic=topic or "Full Document",
            mode=mode,
            difficulty=difficulty,
            length=length,
            title=result.get("title", f"{mode}: {doc['title']}"),
            content=result.get("content", ""),
            citations=result.get("citations", []),
        )
        self.db.log_activity(user_id, doc["subject"], topic or doc["title"], 5, "SUMMARY")
        return result
