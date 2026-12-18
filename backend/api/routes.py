"""FastAPI REST endpoints for AI StudyMate mobile client and authenticated admin tools."""

from __future__ import annotations

import hmac
from typing import Any

from fastapi import APIRouter, Depends, File, Form, Header, HTTPException, UploadFile, status
from pydantic import BaseModel, Field

from backend.pdf_processing.pdf_processor import PdfProcessingError
from backend.services.study_service import StudyBackendService


class ChatAskRequest(BaseModel):
    user_id: str
    conversation_id: str = "default"
    subject: str = ""
    question: str
    document_id: str | None = None
    preferred_language: str = "English"


class SummaryRequest(BaseModel):
    user_id: str
    document_id: str
    topic: str = ""
    mode: str = "Topic Summary"
    difficulty: str = "Medium"
    length: str = "Medium"
    preferred_language: str = "English"


class QuizGenerateRequest(BaseModel):
    user_id: str
    document_id: str
    topic: str = ""
    difficulty: str = "Medium"
    question_type: str = "MCQ"
    count: int = 5


class QuizSubmitRequest(BaseModel):
    user_id: str
    document_id: str
    document_title: str
    topic: str
    difficulty: str = "Medium"
    question_type: str = "MCQ"
    questions: list[dict[str, Any]]
    duration_seconds: int = 0


class FlashcardGenerateRequest(BaseModel):
    user_id: str
    document_id: str
    topic: str = ""
    count: int = 6


class FlashcardPatchRequest(BaseModel):
    mastery_status: str | None = None
    favorite: bool | None = None


class ActivityLogRequest(BaseModel):
    user_id: str
    subject: str
    topic: str
    duration_minutes: int = Field(default=10, ge=1, le=600)
    activity_type: str = "STUDY"


class StudyTaskRequest(BaseModel):
    user_id: str
    task_id: str | None = None
    title: str
    subject: str
    topic: str = ""
    target_date_epoch_day: int
    duration_minutes: int = 30
    completed: bool = False


class AdminLoginRequest(BaseModel):
    username: str
    password: str


def verify_admin_credentials(username: str, password: str, service: StudyBackendService) -> bool:
    expected_user = service.settings.admin_username
    expected_pass = service.settings.admin_password
    if not expected_pass:
        return False
    return hmac.compare_digest(username, expected_user) and hmac.compare_digest(password, expected_pass)


def create_router(service: StudyBackendService) -> APIRouter:
    router = APIRouter()

    def require_admin(x_admin_token: str | None = Header(default=None)) -> None:
        expected = service.settings.admin_api_token
        if not expected or not x_admin_token or not hmac.compare_digest(x_admin_token, expected):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Valid X-Admin-Token header required for administrative endpoints.",
            )

    @router.get("/health")
    def health_check() -> dict[str, Any]:
        return {
            "status": "ok",
            "gemini_configured": service.gemini.is_configured,
            **service.retrieval.stats(),
        }

    # Documents
    @router.post("/api/documents/upload")
    async def upload_document(
        user_id: str = Form(...),
        subject: str = Form(default="General"),
        doc_id: str | None = Form(default=None),
        file: UploadFile = File(...),
    ) -> dict[str, Any]:
        try:
            content = await file.read()
            return service.ingest_pdf(
                user_id=user_id,
                filename=file.filename or "study_material.pdf",
                subject=subject,
                pdf_bytes=content,
                doc_id=doc_id,
            )
        except PdfProcessingError as exc:
            raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail=str(exc)) from exc

    @router.get("/api/documents")
    def list_documents(user_id: str) -> dict[str, Any]:
        return {"documents": service.db.list_documents(user_id)}

    @router.get("/api/documents/{doc_id}/chunks")
    def get_document_chunks(doc_id: str) -> dict[str, Any]:
        return {"chunks": service.db.get_document_chunks(document_id=doc_id)}

    @router.delete("/api/documents/{doc_id}")
    def delete_document(doc_id: str, user_id: str) -> dict[str, Any]:
        deleted = service.delete_document(user_id=user_id, doc_id=doc_id)
        if not deleted:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Document not found.")
        return {"deleted": True, "document_id": doc_id}

    # Subject-Aware AI Chat
    @router.post("/api/chat/ask")
    def ask_chat(req: ChatAskRequest) -> dict[str, Any]:
        try:
            return service.ask_chat(
                user_id=req.user_id,
                conversation_id=req.conversation_id,
                subject=req.subject,
                question=req.question,
                document_id=req.document_id,
                preferred_language=req.preferred_language,
            )
        except RuntimeError as exc:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(exc)) from exc

    # Summaries
    @router.post("/api/summaries/generate")
    def generate_summary(req: SummaryRequest) -> dict[str, Any]:
        try:
            return service.generate_summary(
                user_id=req.user_id,
                document_id=req.document_id,
                topic=req.topic,
                mode=req.mode,
                difficulty=req.difficulty,
                length=req.length,
                preferred_language=req.preferred_language,
            )
        except ValueError as exc:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(exc)) from exc

    # Quizzes
    @router.post("/api/quizzes/generate")
    def generate_quiz(req: QuizGenerateRequest) -> dict[str, Any]:
        try:
            return service.quiz_service.generate_quiz(
                user_id=req.user_id,
                document_id=req.document_id,
                topic=req.topic,
                difficulty=req.difficulty,
                question_type=req.question_type,
                count=req.count,
            )
        except ValueError as exc:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(exc)) from exc

    @router.post("/api/quizzes/submit")
    def submit_quiz(req: QuizSubmitRequest) -> dict[str, Any]:
        return service.quiz_service.grade_and_save_attempt(
            user_id=req.user_id,
            document_id=req.document_id,
            document_title=req.document_title,
            topic=req.topic,
            difficulty=req.difficulty,
            question_type=req.question_type,
            submitted_questions=req.questions,
            duration_seconds=req.duration_seconds,
        )

    # Flashcards
    @router.post("/api/flashcards/generate")
    def generate_flashcards(req: FlashcardGenerateRequest) -> dict[str, Any]:
        try:
            cards = service.flashcard_service.generate_and_save(
                user_id=req.user_id,
                document_id=req.document_id,
                topic=req.topic,
                count=req.count,
            )
            return {"flashcards": cards}
        except ValueError as exc:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(exc)) from exc

    @router.patch("/api/flashcards/{card_id}")
    def patch_flashcard(card_id: str, req: FlashcardPatchRequest) -> dict[str, Any]:
        updated = service.flashcard_service.update_card(
            card_id=card_id,
            mastery_status=req.mastery_status,
            favorite=req.favorite,
        )
        if not updated:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Flashcard not found.")
        return updated

    # Learning Progress & Planner
    @router.get("/api/progress/{user_id}")
    def get_progress(user_id: str) -> dict[str, Any]:
        return service.progress_service.get_summary(user_id)

    @router.get("/api/progress/{user_id}/recommendations")
    def get_recommendations(user_id: str) -> dict[str, Any]:
        return {"recommendations": service.progress_service.get_recommendations(user_id)}

    @router.post("/api/progress/activity")
    def log_activity(req: ActivityLogRequest) -> dict[str, Any]:
        return service.db.log_activity(
            user_id=req.user_id,
            subject=req.subject,
            topic=req.topic,
            duration_minutes=req.duration_minutes,
            activity_type=req.activity_type,
        )

    @router.post("/api/planner/tasks")
    def save_planner_task(req: StudyTaskRequest) -> dict[str, Any]:
        return service.progress_service.create_or_update_task(
            user_id=req.user_id,
            title=req.title,
            subject=req.subject,
            topic=req.topic,
            target_date_epoch_day=req.target_date_epoch_day,
            duration_minutes=req.duration_minutes,
            completed=req.completed,
            task_id=req.task_id,
        )

    # Authenticated Admin Endpoints (used by Streamlit Admin Dashboard or Admin API clients)
    @router.post("/api/admin/login")
    def admin_login(req: AdminLoginRequest) -> dict[str, Any]:
        if not verify_admin_credentials(req.username, req.password, service):
            raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid admin credentials.")
        return {"authenticated": True, "token": service.settings.admin_api_token}

    @router.get("/api/admin/overview", dependencies=[Depends(require_admin)])
    def admin_overview() -> dict[str, Any]:
        return {
            "documents": service.db.list_documents(),
            "chunks_count": len(service.db.get_document_chunks()),
            "vector_stats": service.retrieval.stats(),
            "gemini_configured": service.gemini.is_configured,
        }

    return router
