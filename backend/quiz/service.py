"""Quiz generation and grading service."""

from __future__ import annotations

import uuid
from typing import Any

from backend.database.database import StudyDatabase
from backend.gemini.gemini_service import GeminiService
from backend.retrieval.retrieval import RetrievalService


class QuizService:
    def __init__(self, db: StudyDatabase, retrieval: RetrievalService, gemini: GeminiService) -> None:
        self.db = db
        self.retrieval = retrieval
        self.gemini = gemini

    def generate_quiz(
        self,
        user_id: str,
        document_id: str,
        topic: str,
        difficulty: str,
        question_type: str,
        count: int,
    ) -> dict[str, Any]:
        doc = self.db.get_document(document_id)
        if not doc:
            raise ValueError("Document not found.")
        query = topic.strip() or doc["title"]
        chunks = self.retrieval.search_chunks(
            user_id=user_id,
            query=query,
            document_id=document_id,
            top_k=10,
        )
        questions = self.gemini.generate_quiz(
            document_title=doc["title"],
            topic=topic,
            difficulty=difficulty,
            question_type=question_type,
            count=max(1, min(count, 20)),
            retrieved_chunks=chunks,
        )
        return {
            "document_id": document_id,
            "document_title": doc["title"],
            "topic": topic or doc["subject"],
            "questions": questions,
        }

    def grade_and_save_attempt(
        self,
        user_id: str,
        document_id: str,
        document_title: str,
        topic: str,
        difficulty: str,
        question_type: str,
        submitted_questions: list[dict[str, Any]],
        duration_seconds: int = 0,
    ) -> dict[str, Any]:
        graded: list[dict[str, Any]] = []
        correct_count = 0
        weak_topics: list[str] = []

        for q in submitted_questions:
            expected = str(q.get("correct_answer", "")).strip()
            actual = str(q.get("user_answer", "")).strip()
            q_type = str(q.get("question_type", "MCQ")).upper()
            if q_type == "MCQ":
                is_correct = expected.lower() == actual.lower() and bool(actual)
            else:
                # Token overlap for short answer (exclude common stopwords & require strong overlap)
                stopwords = {"the", "and", "for", "with", "that", "this", "from", "into", "are", "was"}
                exp_words = {w for w in expected.lower().split() if len(w) >= 3 and w not in stopwords}
                act_words = {w for w in actual.lower().split() if len(w) >= 3 and w not in stopwords}
                if not exp_words:
                    is_correct = expected.lower() == actual.lower() and bool(actual)
                else:
                    overlap = len(exp_words & act_words) / len(exp_words)
                    is_correct = expected.lower() == actual.lower() or expected.lower() in actual.lower() or overlap >= 0.65

            if is_correct:
                correct_count += 1
            else:
                tag = str(q.get("topic_tag", "")).strip() or topic or "General"
                if tag not in weak_topics:
                    weak_topics.append(tag)

            graded.append({**q, "is_correct": is_correct})

        total = max(1, len(graded))
        score_percent = int(round((correct_count * 100.0) / total))
        attempt_id = f"quiz_{uuid.uuid4().hex[:16]}"
        saved = self.db.save_quiz_attempt(
            attempt_id=attempt_id,
            user_id=user_id,
            document_id=document_id,
            document_title=document_title,
            topic=topic or "General",
            difficulty=difficulty,
            question_type=question_type,
            total_questions=total,
            correct_count=correct_count,
            score_percent=score_percent,
            weak_topics=weak_topics,
            questions=graded,
            duration_seconds=duration_seconds,
        )
        self.db.log_activity(
            user_id=user_id,
            subject=topic or "Quiz",
            topic=document_title,
            duration_minutes=max(3, duration_seconds // 60),
            activity_type="QUIZ",
        )
        return {
            **saved,
            "weak_topics": weak_topics,
            "questions": graded,
        }
