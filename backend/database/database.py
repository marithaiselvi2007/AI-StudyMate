"""SQLite persistence layer for documents, chunks, conversations, quizzes, flashcards, and progress."""

from __future__ import annotations

import json
import sqlite3
import time
from contextlib import contextmanager
from pathlib import Path
from typing import Any, Iterator


class StudyDatabase:
    def __init__(self, db_path: str) -> None:
        self.db_path = db_path
        Path(db_path).parent.mkdir(parents=True, exist_ok=True)
        self._init_schema()

    @contextmanager
    def _connect(self) -> Iterator[sqlite3.Connection]:
        conn = sqlite3.connect(self.db_path)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON;")
        try:
            yield conn
            conn.commit()
        finally:
            conn.close()

    def _init_schema(self) -> None:
        with self._connect() as conn:
            conn.executescript(
                """
                CREATE TABLE IF NOT EXISTS documents (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    title TEXT NOT NULL,
                    subject TEXT NOT NULL DEFAULT 'General',
                    file_path TEXT NOT NULL DEFAULT '',
                    file_size_bytes INTEGER NOT NULL DEFAULT 0,
                    page_count INTEGER NOT NULL DEFAULT 0,
                    chunk_count INTEGER NOT NULL DEFAULT 0,
                    status TEXT NOT NULL DEFAULT 'READY',
                    error_message TEXT NOT NULL DEFAULT '',
                    created_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS document_chunks (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    document_id TEXT NOT NULL,
                    user_id TEXT NOT NULL,
                    document_title TEXT NOT NULL,
                    subject TEXT NOT NULL DEFAULT 'General',
                    page_number INTEGER NOT NULL,
                    chunk_index INTEGER NOT NULL,
                    content TEXT NOT NULL,
                    embedding_status TEXT NOT NULL DEFAULT 'INDEXED',
                    FOREIGN KEY(document_id) REFERENCES documents(id) ON DELETE CASCADE
                );

                CREATE TABLE IF NOT EXISTS chat_conversations (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    subject TEXT NOT NULL DEFAULT '',
                    title TEXT NOT NULL,
                    created_at_ms INTEGER NOT NULL,
                    updated_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS chat_messages (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    conversation_id TEXT NOT NULL,
                    user_id TEXT NOT NULL,
                    subject TEXT NOT NULL DEFAULT '',
                    role TEXT NOT NULL,
                    message TEXT NOT NULL,
                    supported INTEGER NOT NULL DEFAULT 1,
                    citations_json TEXT NOT NULL DEFAULT '[]',
                    suggested_switch_subject TEXT NOT NULL DEFAULT '',
                    created_at_ms INTEGER NOT NULL,
                    FOREIGN KEY(conversation_id) REFERENCES chat_conversations(id) ON DELETE CASCADE
                );

                CREATE TABLE IF NOT EXISTS summaries (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id TEXT NOT NULL,
                    document_id TEXT NOT NULL,
                    document_title TEXT NOT NULL,
                    topic TEXT NOT NULL,
                    mode TEXT NOT NULL,
                    difficulty TEXT NOT NULL,
                    length TEXT NOT NULL,
                    title TEXT NOT NULL,
                    content TEXT NOT NULL,
                    citations_json TEXT NOT NULL DEFAULT '[]',
                    created_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS quiz_attempts (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    document_id TEXT NOT NULL,
                    document_title TEXT NOT NULL,
                    topic TEXT NOT NULL,
                    difficulty TEXT NOT NULL,
                    question_type TEXT NOT NULL,
                    total_questions INTEGER NOT NULL,
                    correct_count INTEGER NOT NULL,
                    score_percent INTEGER NOT NULL,
                    weak_topics_json TEXT NOT NULL DEFAULT '[]',
                    questions_json TEXT NOT NULL DEFAULT '[]',
                    duration_seconds INTEGER NOT NULL DEFAULT 0,
                    created_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS flashcards (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    document_id TEXT NOT NULL,
                    document_title TEXT NOT NULL,
                    topic TEXT NOT NULL,
                    question TEXT NOT NULL,
                    answer TEXT NOT NULL,
                    source_page INTEGER NOT NULL DEFAULT 1,
                    mastery_status TEXT NOT NULL DEFAULT 'NEW',
                    favorite INTEGER NOT NULL DEFAULT 0,
                    created_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS study_activities (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id TEXT NOT NULL,
                    subject TEXT NOT NULL,
                    topic TEXT NOT NULL,
                    duration_minutes INTEGER NOT NULL,
                    activity_type TEXT NOT NULL,
                    epoch_day INTEGER NOT NULL,
                    created_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS study_tasks (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    title TEXT NOT NULL,
                    subject TEXT NOT NULL,
                    topic TEXT NOT NULL DEFAULT '',
                    target_date_epoch_day INTEGER NOT NULL,
                    duration_minutes INTEGER NOT NULL DEFAULT 30,
                    completed INTEGER NOT NULL DEFAULT 0,
                    created_at_ms INTEGER NOT NULL
                );
                """
            )

    @staticmethod
    def _now_ms() -> int:
        return int(time.time() * 1000)

    # Documents & Chunks
    def save_document(
        self,
        doc_id: str,
        user_id: str,
        title: str,
        subject: str,
        file_path: str,
        file_size_bytes: int,
        page_count: int,
        chunk_count: int,
        status: str = "READY",
        error_message: str = "",
    ) -> dict[str, Any]:
        now = self._now_ms()
        with self._connect() as conn:
            conn.execute(
                """
                INSERT INTO documents (id, user_id, title, subject, file_path, file_size_bytes, page_count, chunk_count, status, error_message, created_at_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    title=excluded.title,
                    subject=excluded.subject,
                    file_path=excluded.file_path,
                    file_size_bytes=excluded.file_size_bytes,
                    page_count=excluded.page_count,
                    chunk_count=excluded.chunk_count,
                    status=excluded.status,
                    error_message=excluded.error_message
                """,
                (doc_id, user_id, title, subject, file_path, file_size_bytes, page_count, chunk_count, status, error_message, now),
            )
            row = conn.execute("SELECT * FROM documents WHERE id = ?", (doc_id,)).fetchone()
            return dict(row)

    def save_chunks(self, document_id: str, user_id: str, document_title: str, subject: str, chunks: list[dict[str, Any]]) -> None:
        with self._connect() as conn:
            conn.execute("DELETE FROM document_chunks WHERE document_id = ?", (document_id,))
            conn.executemany(
                """
                INSERT INTO document_chunks (document_id, user_id, document_title, subject, page_number, chunk_index, content, embedding_status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                [
                    (
                        document_id,
                        user_id,
                        document_title,
                        subject,
                        int(c["page_number"]),
                        int(c["chunk_index"]),
                        str(c["content"]),
                        str(c.get("embedding_status", "INDEXED")),
                    )
                    for c in chunks
                ],
            )

    def list_documents(self, user_id: str | None = None) -> list[dict[str, Any]]:
        with self._connect() as conn:
            if user_id:
                rows = conn.execute("SELECT * FROM documents WHERE user_id = ? ORDER BY created_at_ms DESC", (user_id,)).fetchall()
            else:
                rows = conn.execute("SELECT * FROM documents ORDER BY created_at_ms DESC").fetchall()
            return [dict(r) for r in rows]

    def get_document(self, doc_id: str) -> dict[str, Any] | None:
        with self._connect() as conn:
            row = conn.execute("SELECT * FROM documents WHERE id = ?", (doc_id,)).fetchone()
            return dict(row) if row else None

    def get_document_chunks(self, document_id: str | None = None, user_id: str | None = None) -> list[dict[str, Any]]:
        with self._connect() as conn:
            if document_id:
                rows = conn.execute(
                    "SELECT * FROM document_chunks WHERE document_id = ? ORDER BY page_number ASC, chunk_index ASC",
                    (document_id,),
                ).fetchall()
            elif user_id:
                rows = conn.execute(
                    "SELECT * FROM document_chunks WHERE user_id = ? ORDER BY document_id ASC, page_number ASC, chunk_index ASC",
                    (user_id,),
                ).fetchall()
            else:
                rows = conn.execute("SELECT * FROM document_chunks ORDER BY id ASC").fetchall()
            return [dict(r) for r in rows]

    def delete_document(self, doc_id: str, user_id: str | None = None) -> bool:
        with self._connect() as conn:
            if user_id:
                cur = conn.execute("DELETE FROM documents WHERE id = ? AND user_id = ?", (doc_id, user_id))
            else:
                cur = conn.execute("DELETE FROM documents WHERE id = ?", (doc_id,))
            return cur.rowcount > 0

    # Conversations & Messages
    def upsert_conversation(self, conv_id: str, user_id: str, subject: str, title: str | None = None) -> dict[str, Any]:
        now = self._now_ms()
        conv_title = title or (subject if subject else "New Study Chat")
        with self._connect() as conn:
            conn.execute(
                """
                INSERT INTO chat_conversations (id, user_id, subject, title, created_at_ms, updated_at_ms)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    subject=excluded.subject,
                    title=excluded.title,
                    updated_at_ms=excluded.updated_at_ms
                """,
                (conv_id, user_id, subject, conv_title, now, now),
            )
            row = conn.execute("SELECT * FROM chat_conversations WHERE id = ?", (conv_id,)).fetchone()
            return dict(row)

    def add_chat_message(
        self,
        conversation_id: str,
        user_id: str,
        subject: str,
        role: str,
        message: str,
        supported: bool = True,
        citations: list[dict[str, Any]] | None = None,
        suggested_switch_subject: str = "",
    ) -> dict[str, Any]:
        now = self._now_ms()
        with self._connect() as conn:
            cur = conn.execute(
                """
                INSERT INTO chat_messages (
                    conversation_id, user_id, subject, role, message, supported, citations_json, suggested_switch_subject, created_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    conversation_id,
                    user_id,
                    subject,
                    role,
                    message,
                    1 if supported else 0,
                    json.dumps(citations or []),
                    suggested_switch_subject or "",
                    now,
                ),
            )
            row = conn.execute("SELECT * FROM chat_messages WHERE id = ?", (cur.lastrowid,)).fetchone()
            return dict(row)

    def list_conversation_messages(self, conversation_id: str, limit: int = 20) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute(
                "SELECT * FROM chat_messages WHERE conversation_id = ? ORDER BY created_at_ms DESC, id DESC LIMIT ?",
                (conversation_id, limit),
            ).fetchall()
            return [dict(r) for r in reversed(rows)]

    # Summaries
    def save_summary(
        self,
        user_id: str,
        document_id: str,
        document_title: str,
        topic: str,
        mode: str,
        difficulty: str,
        length: str,
        title: str,
        content: str,
        citations: list[dict[str, Any]],
    ) -> dict[str, Any]:
        now = self._now_ms()
        with self._connect() as conn:
            cur = conn.execute(
                """
                INSERT INTO summaries (user_id, document_id, document_title, topic, mode, difficulty, length, title, content, citations_json, created_at_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (user_id, document_id, document_title, topic, mode, difficulty, length, title, content, json.dumps(citations), now),
            )
            row = conn.execute("SELECT * FROM summaries WHERE id = ?", (cur.lastrowid,)).fetchone()
            return dict(row)

    # Quizzes
    def save_quiz_attempt(
        self,
        attempt_id: str,
        user_id: str,
        document_id: str,
        document_title: str,
        topic: str,
        difficulty: str,
        question_type: str,
        total_questions: int,
        correct_count: int,
        score_percent: int,
        weak_topics: list[str],
        questions: list[dict[str, Any]],
        duration_seconds: int = 0,
    ) -> dict[str, Any]:
        now = self._now_ms()
        with self._connect() as conn:
            conn.execute(
                """
                INSERT OR REPLACE INTO quiz_attempts (
                    id, user_id, document_id, document_title, topic, difficulty, question_type,
                    total_questions, correct_count, score_percent, weak_topics_json, questions_json, duration_seconds, created_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    attempt_id,
                    user_id,
                    document_id,
                    document_title,
                    topic,
                    difficulty,
                    question_type,
                    total_questions,
                    correct_count,
                    score_percent,
                    json.dumps(weak_topics),
                    json.dumps(questions),
                    duration_seconds,
                    now,
                ),
            )
            row = conn.execute("SELECT * FROM quiz_attempts WHERE id = ?", (attempt_id,)).fetchone()
            return dict(row)

    def list_quiz_attempts(self, user_id: str) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute("SELECT * FROM quiz_attempts WHERE user_id = ? ORDER BY created_at_ms DESC", (user_id,)).fetchall()
            return [dict(r) for r in rows]

    # Flashcards
    def save_flashcards(self, cards: list[dict[str, Any]]) -> list[dict[str, Any]]:
        now = self._now_ms()
        with self._connect() as conn:
            conn.executemany(
                """
                INSERT OR REPLACE INTO flashcards (
                    id, user_id, document_id, document_title, topic, question, answer, source_page, mastery_status, favorite, created_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                [
                    (
                        c["id"],
                        c["user_id"],
                        c["document_id"],
                        c["document_title"],
                        c["topic"],
                        c["question"],
                        c["answer"],
                        int(c.get("source_page", 1)),
                        c.get("mastery_status", "NEW"),
                        1 if c.get("favorite") else 0,
                        now,
                    )
                    for c in cards
                ],
            )
        return cards

    def update_flashcard(self, card_id: str, mastery_status: str | None = None, favorite: bool | None = None) -> dict[str, Any] | None:
        with self._connect() as conn:
            row = conn.execute("SELECT * FROM flashcards WHERE id = ?", (card_id,)).fetchone()
            if not row:
                return None
            new_status = mastery_status if mastery_status is not None else row["mastery_status"]
            new_fav = (1 if favorite else 0) if favorite is not None else row["favorite"]
            conn.execute(
                "UPDATE flashcards SET mastery_status = ?, favorite = ? WHERE id = ?",
                (new_status, new_fav, card_id),
            )
            updated = conn.execute("SELECT * FROM flashcards WHERE id = ?", (card_id,)).fetchone()
            return dict(updated) if updated else None

    def list_flashcards(self, user_id: str) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute("SELECT * FROM flashcards WHERE user_id = ? ORDER BY created_at_ms DESC", (user_id,)).fetchall()
            return [dict(r) for r in rows]

    # Activities & Planner
    def log_activity(self, user_id: str, subject: str, topic: str, duration_minutes: int, activity_type: str) -> dict[str, Any]:
        now = self._now_ms()
        epoch_day = now // 86_400_000
        with self._connect() as conn:
            cur = conn.execute(
                """
                INSERT INTO study_activities (user_id, subject, topic, duration_minutes, activity_type, epoch_day, created_at_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                (user_id, subject, topic, max(1, int(duration_minutes)), activity_type, epoch_day, now),
            )
            row = conn.execute("SELECT * FROM study_activities WHERE id = ?", (cur.lastrowid,)).fetchone()
            return dict(row)

    def list_activities(self, user_id: str) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute("SELECT * FROM study_activities WHERE user_id = ? ORDER BY created_at_ms DESC", (user_id,)).fetchall()
            return [dict(r) for r in rows]

    def upsert_task(
        self,
        task_id: str,
        user_id: str,
        title: str,
        subject: str,
        topic: str,
        target_date_epoch_day: int,
        duration_minutes: int,
        completed: bool,
    ) -> dict[str, Any]:
        now = self._now_ms()
        with self._connect() as conn:
            conn.execute(
                """
                INSERT INTO study_tasks (id, user_id, title, subject, topic, target_date_epoch_day, duration_minutes, completed, created_at_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    title=excluded.title,
                    subject=excluded.subject,
                    topic=excluded.topic,
                    target_date_epoch_day=excluded.target_date_epoch_day,
                    duration_minutes=excluded.duration_minutes,
                    completed=excluded.completed
                """,
                (task_id, user_id, title, subject, topic, target_date_epoch_day, duration_minutes, 1 if completed else 0, now),
            )
            row = conn.execute("SELECT * FROM study_tasks WHERE id = ?", (task_id,)).fetchone()
            return dict(row)

    def list_tasks(self, user_id: str) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute("SELECT * FROM study_tasks WHERE user_id = ? ORDER BY completed ASC, target_date_epoch_day ASC", (user_id,)).fetchall()
            return [dict(r) for r in rows]
