"""FastAPI entrypoint for AI StudyMate RAG backend."""

from __future__ import annotations

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from backend.api.routes import create_router
from backend.config.settings import Settings, get_settings
from backend.services.study_service import StudyBackendService


def create_app(custom_settings: Settings | None = None) -> FastAPI:
    settings = custom_settings or get_settings()
    service = StudyBackendService(settings)

    app = FastAPI(
        title="AI StudyMate RAG Backend",
        version="1.0.0",
        description="FastAPI + Gemini + Sentence Transformers + ChromaDB + PyMuPDF + SQLite backend for AI StudyMate Android app.",
    )

    origins = [o.strip() for o in settings.cors_origins.split(",") if o.strip()] or ["*"]
    app.add_middleware(
        CORSMiddleware,
        allow_origins=origins,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )
    app.include_router(create_router(service))
    app.state.study_service = service
    return app


app = create_app()
