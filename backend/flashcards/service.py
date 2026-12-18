"""Flashcard generation and mastery tracking service."""

from __future__ import annotations

import uuid
from typing import Any

from backend.database.database import StudyDatabase
from backend.gemini.gemini_service import GeminiService
from backend.retrieval.retrieval import RetrievalService


class FlashcardService:
    def __init__(self, db: StudyDatabase, retrieval: RetrievalService, gemini: GeminiService) -> None:
        self.db = db
        self.retrieval = retrieval
        self.gemini = gemini

    def generate_and_save(
        self,
        user_id: str,
        document_id: str,
        topic: str,
        count: int = 6,
    ) -> list[dict[str, Any]]:
        doc = self.db.get_document(document_id)
        if not doc:
            raise ValueError("Document not found.")
        query = topic.strip() or doc["title"]
        chunks = self.retrieval.search_chunks(
            user_id=user_id,
            query=query,
            document_id=document_id,
            top_k=8,
        )
        raw_cards = self.gemini.generate_flashcards(
            document_title=doc["title"],
            topic=topic,
            count=max(1, min(count, 20)),
            retrieved_chunks=chunks,
        )
        records = [
            {
                "id": f"fc_{uuid.uuid4().hex[:14]}",
                "user_id": user_id,
                "document_id": document_id,
                "document_title": doc["title"],
                "topic": str(c.get("topic") or topic or doc["subject"]),
                "question": str(c.get("question", "")).strip(),
                "answer": str(c.get("answer", "")).strip(),
                "source_page": max(1, int(c.get("source_page", 1))),
                "mastery_status": "NEW",
                "favorite": False,
            }
            for c in raw_cards
            if str(c.get("question", "")).strip() and str(c.get("answer", "")).strip()
        ]
        if records:
            self.db.save_flashcards(records)
            self.db.log_activity(user_id, doc["subject"], topic or doc["title"], 4, "FLASHCARDS")
        return records

    def update_card(
        self,
        card_id: str,
        mastery_status: str | None = None,
        favorite: bool | None = None,
    ) -> dict[str, Any] | None:
        return self.db.update_flashcard(card_id, mastery_status=mastery_status, favorite=favorite)
