"""Learning progress, daily activity analytics, and study planner service."""

from __future__ import annotations

import json
import time
import uuid
from collections import Counter
from typing import Any

from backend.database.database import StudyDatabase
from backend.gemini.gemini_service import GeminiService


class ProgressService:
    def __init__(self, db: StudyDatabase, gemini: GeminiService) -> None:
        self.db = db
        self.gemini = gemini

    def get_summary(self, user_id: str) -> dict[str, Any]:
        docs = self.db.list_documents(user_id)
        quizzes = self.db.list_quiz_attempts(user_id)
        cards = self.db.list_flashcards(user_id)
        activities = self.db.list_activities(user_id)
        tasks = self.db.list_tasks(user_id)

        today_epoch_day = int(time.time() // 86400)
        total_minutes = sum(int(a["duration_minutes"]) for a in activities)
        today_minutes = sum(int(a["duration_minutes"]) for a in activities if int(a["epoch_day"]) == today_epoch_day)

        days = sorted({int(a["epoch_day"]) for a in activities}, reverse=True)
        streak = 0
        expected = today_epoch_day
        for day in days:
            if day == expected or (streak == 0 and day == today_epoch_day - 1):
                streak += 1
                expected = day - 1
            elif day < expected:
                break

        avg_score = int(round(sum(int(q["score_percent"]) for q in quizzes) / len(quizzes))) if quizzes else 0
        weak_counter: Counter[str] = Counter()
        for q in quizzes:
            try:
                weak_list = json.loads(q.get("weak_topics_json", "[]"))
                for topic in weak_list:
                    if topic:
                        weak_counter[str(topic)] += 1
            except json.JSONDecodeError:
                continue

        weak_topics = [topic for topic, _ in weak_counter.most_common(5)]
        strong_topics = [
            q["topic"] for q in quizzes if int(q["score_percent"]) >= 80
        ][:5]

        return {
            "user_id": user_id,
            "document_count": len(docs),
            "quiz_count": len(quizzes),
            "average_quiz_score": avg_score,
            "flashcards_total": len(cards),
            "flashcards_understood": sum(1 for c in cards if c["mastery_status"] == "UNDERSTOOD"),
            "total_study_minutes": total_minutes,
            "today_study_minutes": today_minutes,
            "streak_days": streak,
            "weak_topics": weak_topics,
            "strong_topics": list(dict.fromkeys(strong_topics)),
            "tasks_pending": sum(1 for t in tasks if not t["completed"]),
            "tasks_completed": sum(1 for t in tasks if t["completed"]),
            "recent_activities": activities[:10],
        }

    def get_recommendations(self, user_id: str) -> str:
        summary = self.get_summary(user_id)
        return self.gemini.generate_recommendations(
            weak_topics=summary["weak_topics"],
            strong_topics=summary["strong_topics"],
            average_score=summary["average_quiz_score"],
            study_minutes_total=summary["total_study_minutes"],
        )

    def create_or_update_task(
        self,
        user_id: str,
        title: str,
        subject: str,
        topic: str,
        target_date_epoch_day: int,
        duration_minutes: int,
        completed: bool,
        task_id: str | None = None,
    ) -> dict[str, Any]:
        tid = task_id or f"task_{uuid.uuid4().hex[:14]}"
        saved = self.db.upsert_task(
            task_id=tid,
            user_id=user_id,
            title=title.strip(),
            subject=subject.strip() or "General",
            topic=topic.strip(),
            target_date_epoch_day=target_date_epoch_day,
            duration_minutes=duration_minutes,
            completed=completed,
        )
        if completed:
            self.db.log_activity(user_id, saved["subject"], saved["topic"] or saved["title"], duration_minutes, "PLANNER_TASK")
        return saved
