"""Google Gemini service (google-genai) for subject-scoped RAG chat, summaries, quizzes, flashcards, and coaching."""

from __future__ import annotations

import json
import re
from typing import Any

try:
    from google import genai
    from google.genai import types
except ImportError:  # pragma: no cover
    genai = None  # type: ignore[assignment]
    types = None  # type: ignore[assignment]

STUDY_SUBJECT_PRESETS = [
    "Python Programming",
    "Java Programming",
    "Data Structures",
    "Artificial Intelligence",
    "Machine Learning",
    "Database Management Systems",
    "Computer Networks",
    "Mathematics",
    "Science",
]

SUBJECT_KEYWORDS: dict[str, list[str]] = {
    "Python Programming": ["python", "pandas", "numpy", "pytest", "pip", "django", "flask", "fastapi", "list comprehension"],
    "Java Programming": ["java", "jvm", "jdk", "spring boot", "public static void main", "system.out", "maven"],
    "Data Structures": ["linked list", "binary tree", "avl tree", "hash table", "quicksort", "mergesort", "dijkstra", "stack", "queue", "heap"],
    "Artificial Intelligence": ["a* search", "minimax", "alpha-beta", "turing test", "expert system", "heuristic search"],
    "Machine Learning": ["gradient descent", "neural network", "backpropagation", "random forest", "svm", "overfitting", "scikit-learn", "regression"],
    "Database Management Systems": ["sql", "bcnf", "normalization", "foreign key", "acid properties", "rdbms", "relational algebra"],
    "Computer Networks": ["tcp/ip", "osi model", "http", "dns", "routing", "subnetting", "packet switching", "udp"],
    "Mathematics": ["calculus", "integral", "derivative", "eigenvalue", "matrix", "differential equation", "probability"],
    "Science": ["photosynthesis", "mitochondria", "thermodynamics", "periodic table", "quantum", "biology", "physics", "chemistry"],
}


def detect_off_subject_mention(question: str, active_subject: str) -> str | None:
    active = (active_subject or "").strip()
    if not active:
        return None
    q_lower = question.lower()
    if active.lower() in q_lower:
        return None
    for kw in SUBJECT_KEYWORDS.get(active, []):
        if re.search(rf"\b{re.escape(kw)}\b", q_lower):
            return None

    for candidate, keywords in SUBJECT_KEYWORDS.items():
        if candidate.lower() == active.lower():
            continue
        if re.search(rf"\b{re.escape(candidate.lower())}\b", q_lower) or any(
            re.search(rf"\b{re.escape(kw)}\b", q_lower) for kw in keywords
        ):
            return candidate
    return None


class GeminiService:
    def __init__(self, api_key: str, model_name: str = "gemini-2.5-flash") -> None:
        self.api_key = (api_key or "").strip()
        self.model_name = model_name
        self._client = genai.Client(api_key=self.api_key) if (genai is not None and self.api_key) else None

    @property
    def is_configured(self) -> bool:
        return self._client is not None

    @staticmethod
    def _format_chunks(chunks: list[dict[str, Any]]) -> str:
        if not chunks:
            return "NO_CHUNKS_AVAILABLE"
        return "\n\n".join(
            f"[Document: {c.get('document_title', 'Document')} | Page: {c.get('page_number', 1)}]\n{c.get('content', '')}"
            for c in chunks
        )

    @staticmethod
    def _parse_json(raw_text: str, default: dict[str, Any]) -> dict[str, Any]:
        cleaned = raw_text.strip()
        if cleaned.startswith("```"):
            cleaned = re.sub(r"^```(?:json)?\s*", "", cleaned)
            cleaned = re.sub(r"\s*```$", "", cleaned)
        try:
            parsed = json.loads(cleaned)
            return parsed if isinstance(parsed, dict) else default
        except json.JSONDecodeError:
            return default

    def _generate_json(self, prompt: str, default: dict[str, Any]) -> dict[str, Any]:
        if self._client is None:
            raise RuntimeError("GEMINI_API_KEY is not configured in backend/.env.")
        response = self._client.models.generate_content(
            model=self.model_name,
            contents=prompt,
            config=types.GenerateContentConfig(response_mime_type="application/json"),
        )
        return self._parse_json(response.text or "{}", default)

    def answer_question(
        self,
        question: str,
        active_subject: str,
        retrieved_chunks: list[dict[str, Any]],
        recent_history: list[dict[str, str]],
        preferred_language: str = "English",
        strict_pdf_only: bool = False,
    ) -> dict[str, Any]:
        mismatch = detect_off_subject_mention(question, active_subject)
        if mismatch:
            return {
                "supported": False,
                "answer": (
                    f"This conversation is currently focused on {active_subject}, "
                    f"while your question appears to be about {mismatch}. "
                    f"Would you like to switch this conversation's subject to {mismatch}?"
                ),
                "citations": [],
                "suggested_switch_subject": mismatch,
            }

        if strict_pdf_only and not retrieved_chunks:
            return {
                "supported": False,
                "answer": "This information is not available in your uploaded study materials.",
                "citations": [],
                "suggested_switch_subject": "",
            }

        history_str = "\n".join(
            f"{'Student' if m.get('role') == 'user' else 'Tutor'}: {str(m.get('message', ''))[:350]}"
            for m in recent_history[-6:]
        ) or "None"

        subject_line = active_subject.strip() or "General Study"
        has_chunks = bool(retrieved_chunks)
        prompt = f"""
You are AI StudyMate, a strict subject-focused and source-grounded academic tutor.
Active conversation subject: {subject_line}
Preferred language: {preferred_language}

Return strictly valid JSON with keys:
- "supported": boolean
- "suggested_switch_subject": string (empty unless the student asked about a different subject than "{subject_line}")
- "answer": string
- "citations": list of objects {{"document_name": string, "page_number": integer, "supporting_quote": string}}

RULES:
1. Keep all answers focused on "{subject_line}". If the question asks about a different academic subject, set "supported": false, "suggested_switch_subject": "<Detected Subject>", "citations": [], and ask if the student wants to switch subjects.
2. {"Answer strictly from STUDY EXCERPTS. If unsupported by excerpts, set supported=false, citations=[], answer='This information is not available in your uploaded study materials.'." if has_chunks else f"No PDF excerpt filter is active, so teach clearly within {subject_line} and return citations=[]."}

RECENT CONVERSATION:
{history_str}

STUDY EXCERPTS:
{self._format_chunks(retrieved_chunks)}

STUDENT QUESTION:
{question}
""".strip()

        parsed = self._generate_json(
            prompt,
            {
                "supported": False,
                "suggested_switch_subject": "",
                "answer": "This information is not available in your uploaded study materials.",
                "citations": [],
            },
        )
        supported = bool(parsed.get("supported", False))
        suggested = str(parsed.get("suggested_switch_subject", "") or "").strip()
        if suggested.lower() == subject_line.lower():
            suggested = ""
        citations = parsed.get("citations") if (supported and has_chunks) else []
        if not isinstance(citations, list):
            citations = []
        answer = str(parsed.get("answer", "")).strip()
        if not supported and not suggested and has_chunks:
            answer = "This information is not available in your uploaded study materials."
        return {
            "supported": supported,
            "answer": answer or "This information is not available in your uploaded study materials.",
            "citations": citations,
            "suggested_switch_subject": suggested,
        }

    def generate_summary(
        self,
        document_title: str,
        topic: str,
        mode: str,
        difficulty: str,
        length: str,
        retrieved_chunks: list[dict[str, Any]],
        preferred_language: str = "English",
    ) -> dict[str, Any]:
        if not retrieved_chunks:
            return {
                "title": f"{mode}: {document_title}",
                "content": "This information is not available in your uploaded study materials.",
                "citations": [],
            }
        prompt = f"""
Create a grounded study {mode} in {preferred_language}.
Document: {document_title}
Topic: {topic or 'Overall document'}
Difficulty: {difficulty}
Length: {length}
Return valid JSON: {{"title": string, "content": string, "citations": [{{"document_name": string, "page_number": int, "supporting_quote": string}}]}}.
Base strictly on STUDY EXCERPTS.

STUDY EXCERPTS:
{self._format_chunks(retrieved_chunks)}
""".strip()
        return self._generate_json(
            prompt,
            {
                "title": f"{mode}: {document_title}",
                "content": "This information is not available in your uploaded study materials.",
                "citations": [],
            },
        )

    def generate_quiz(
        self,
        document_title: str,
        topic: str,
        difficulty: str,
        question_type: str,
        count: int,
        retrieved_chunks: list[dict[str, Any]],
    ) -> list[dict[str, Any]]:
        if not retrieved_chunks:
            return []
        prompt = f"""
Generate {count} study quiz questions strictly grounded in STUDY EXCERPTS.
Document: {document_title}
Topic: {topic or 'Key Concepts'}
Difficulty: {difficulty}
Type: {question_type} (MCQ with 4 options or SHORT_ANSWER with empty options list)
Return valid JSON: {{"questions": [{{"question": string, "question_type": "MCQ"|"SHORT_ANSWER", "options": [string], "correct_answer": string, "explanation": string, "topic_tag": string, "source_document": string, "source_page": int}}]}}.

STUDY EXCERPTS:
{self._format_chunks(retrieved_chunks)}
""".strip()
        parsed = self._generate_json(prompt, {"questions": []})
        questions = parsed.get("questions", [])
        return questions if isinstance(questions, list) else []

    def generate_flashcards(
        self,
        document_title: str,
        topic: str,
        count: int,
        retrieved_chunks: list[dict[str, Any]],
    ) -> list[dict[str, Any]]:
        if not retrieved_chunks:
            return []
        prompt = f"""
Create {count} study flashcards grounded strictly in STUDY EXCERPTS.
Document: {document_title}
Topic: {topic or 'Key Concepts'}
Return valid JSON: {{"flashcards": [{{"question": string, "answer": string, "topic": string, "source_page": int}}]}}.

STUDY EXCERPTS:
{self._format_chunks(retrieved_chunks)}
""".strip()
        parsed = self._generate_json(prompt, {"flashcards": []})
        cards = parsed.get("flashcards", [])
        return cards if isinstance(cards, list) else []

    def generate_recommendations(
        self,
        weak_topics: list[str],
        strong_topics: list[str],
        average_score: int,
        study_minutes_total: int,
    ) -> str:
        if self._client is None:
            return (
                f"1. Review weak topics ({', '.join(weak_topics) or 'recent notes'}).\n"
                f"2. Aim to improve your {average_score}% quiz average with 5-question practice sets.\n"
                f"3. Keep building on your {study_minutes_total} logged study minutes."
            )
        prompt = (
            "Provide 3 concise study recommendations based strictly on these metrics: "
            f"weak_topics={weak_topics}, strong_topics={strong_topics}, "
            f"average_score={average_score}%, total_minutes={study_minutes_total}."
        )
        res = self._client.models.generate_content(model=self.model_name, contents=prompt)
        return (res.text or "").strip()
