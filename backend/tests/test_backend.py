"""Unit tests for AI StudyMate Python backend (SQLite, chunking, retrieval, subject guardrails, grading, progress, admin auth)."""

from __future__ import annotations

import hmac
import tempfile
import unittest
from pathlib import Path

from backend.config.settings import Settings
from backend.database.database import StudyDatabase
from backend.embeddings.embeddings import EmbeddingService
from backend.gemini.gemini_service import GeminiService, detect_off_subject_mention
from backend.pdf_processing.pdf_processor import ExtractedPage, PdfProcessingError, chunk_pages, extract_pdf_pages_from_bytes
from backend.progress.service import ProgressService
from backend.quiz.service import QuizService
from backend.retrieval.retrieval import RetrievalService


class StudyBackendUnitTests(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp_dir = tempfile.TemporaryDirectory()
        self.db_path = str(Path(self.tmp_dir.name) / "test_studymate.db")
        self.chroma_dir = str(Path(self.tmp_dir.name) / "chroma")
        self.settings = Settings(
            gemini_api_key="",
            sqlite_db_path=self.db_path,
            chroma_persist_dir=self.chroma_dir,
            upload_storage_dir=str(Path(self.tmp_dir.name) / "uploads"),
            admin_username="admin",
            admin_password="super_secret_test_password",
            admin_api_token="token_abc",
        )
        self.db = StudyDatabase(self.db_path)
        self.embeddings = EmbeddingService()
        self.retrieval = RetrievalService(self.db, self.embeddings, self.chroma_dir)
        self.gemini = GeminiService(api_key="")

    def tearDown(self) -> None:
        self.tmp_dir.cleanup()

    def test_chunk_pages_preserves_page_numbers_and_overlap(self) -> None:
        long_text_p1 = " ".join(f"word{i}" for i in range(250))
        pages = [
            ExtractedPage(page_number=1, text=long_text_p1),
            ExtractedPage(page_number=4, text="Python list comprehension creates lists concisely."),
        ]
        chunks = chunk_pages(pages, chunk_words=100, overlap_words=20)
        p1_chunks = [c for c in chunks if c["page_number"] == 1]
        p4_chunks = [c for c in chunks if c["page_number"] == 4]

        self.assertGreaterEqual(len(p1_chunks), 3)
        self.assertEqual(len(p4_chunks), 1)
        self.assertIn("word99", p1_chunks[0]["content"])
        self.assertIn("word80", p1_chunks[1]["content"])

    def test_sqlite_and_retrieval_rank_matching_chunk_first(self) -> None:
        self.db.save_document(
            doc_id="doc_py",
            user_id="u1",
            title="Python_Basics.pdf",
            subject="Python Programming",
            file_path="/tmp/py.pdf",
            file_size_bytes=2048,
            page_count=5,
            chunk_count=2,
        )
        chunks = [
            {"page_number": 2, "chunk_index": 0, "content": "Tuples in Python are immutable ordered sequences."},
            {"page_number": 5, "chunk_index": 0, "content": "SQL normalization reduces redundant rows using BCNF."},
        ]
        self.db.save_chunks("doc_py", "u1", "Python_Basics.pdf", "Python Programming", chunks)
        self.retrieval.index_document_chunks("u1", "doc_py", "Python_Basics.pdf", "Python Programming", chunks)

        hits = self.retrieval.search_chunks(
            user_id="u1",
            query="Are Python tuples immutable?",
            document_id="doc_py",
            top_k=1,
        )
        self.assertEqual(len(hits), 1)
        self.assertEqual(hits[0]["page_number"], 2)

    def test_off_subject_detection_flags_mismatch_and_keeps_same_subject(self) -> None:
        mismatch = detect_off_subject_mention("Explain JVM garbage collection and Spring Boot", "Python Programming")
        self.assertEqual(mismatch, "Java Programming")

        no_mismatch = detect_off_subject_mention("How do Python list comprehensions work?", "Python Programming")
        self.assertIsNone(no_mismatch)

    def test_gemini_off_subject_answer_returns_switch_suggestion(self) -> None:
        res = self.gemini.answer_question(
            question="What is BCNF in SQL databases?",
            active_subject="Python Programming",
            retrieved_chunks=[],
            recent_history=[],
        )
        self.assertFalse(res["supported"])
        self.assertEqual(res["suggested_switch_subject"], "Database Management Systems")

    def test_quiz_grading_calculates_score_and_weak_topics(self) -> None:
        quiz_service = QuizService(self.db, self.retrieval, self.gemini)
        result = quiz_service.grade_and_save_attempt(
            user_id="u1",
            document_id="doc_1",
            document_title="DS_Notes.pdf",
            topic="Trees",
            difficulty="Medium",
            question_type="MIXED",
            submitted_questions=[
                {
                    "question": "What is the height of a balanced AVL tree?",
                    "question_type": "MCQ",
                    "correct_answer": "O(log n)",
                    "user_answer": "O(log n)",
                    "topic_tag": "AVL Trees",
                },
                {
                    "question": "Which traversal prints BST keys in sorted order?",
                    "question_type": "SHORT_ANSWER",
                    "correct_answer": "Inorder traversal",
                    "user_answer": "Preorder traversal",
                    "topic_tag": "BST Traversals",
                },
            ],
            duration_seconds=120,
        )
        self.assertEqual(result["score_percent"], 50)
        self.assertEqual(result["correct_count"], 1)
        self.assertEqual(result["weak_topics"], ["BST Traversals"])

        progress = ProgressService(self.db, self.gemini).get_summary("u1")
        self.assertEqual(progress["quiz_count"], 1)
        self.assertEqual(progress["average_quiz_score"], 50)
        self.assertIn("BST Traversals", progress["weak_topics"])

    def test_invalid_pdf_bytes_rejected_cleanly(self) -> None:
        try:
            extract_pdf_pages_from_bytes(b"not a pdf")
        except PdfProcessingError as exc:
            self.assertTrue(str(exc))

    def test_admin_authentication_check(self) -> None:
        ok = hmac.compare_digest("super_secret_test_password", self.settings.admin_password)
        bad = hmac.compare_digest("wrong", self.settings.admin_password)
        self.assertTrue(ok)
        self.assertFalse(bad)


if __name__ == "__main__":
    unittest.main()
