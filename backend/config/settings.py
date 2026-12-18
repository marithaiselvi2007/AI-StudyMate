"""Environment configuration for AI StudyMate FastAPI & Streamlit backend."""

from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path

try:
    from dotenv import load_dotenv
    load_dotenv(Path(__file__).resolve().parents[1] / ".env")
except ImportError:
    pass


@dataclass(frozen=True)
class Settings:
    gemini_api_key: str = os.getenv("GEMINI_API_KEY", "")
    gemini_model: str = os.getenv("GEMINI_MODEL", "gemini-2.5-flash")
    embedding_model: str = os.getenv("EMBEDDING_MODEL", "all-MiniLM-L6-v2")
    sqlite_db_path: str = os.getenv("SQLITE_DB_PATH", str(Path(__file__).resolve().parents[1] / "data" / "studymate.db"))
    chroma_persist_dir: str = os.getenv("CHROMA_PERSIST_DIR", str(Path(__file__).resolve().parents[1] / "chroma_db"))
    upload_storage_dir: str = os.getenv("UPLOAD_STORAGE_DIR", str(Path(__file__).resolve().parents[1] / "data" / "uploads"))
    admin_username: str = os.getenv("ADMIN_USERNAME", "admin")
    admin_password: str = os.getenv("ADMIN_PASSWORD", "")
    admin_api_token: str = os.getenv("ADMIN_API_TOKEN", "")
    cors_origins: str = os.getenv("BACKEND_CORS_ORIGINS", "*")


def get_settings() -> Settings:
    return Settings(
        gemini_api_key=os.getenv("GEMINI_API_KEY", ""),
        gemini_model=os.getenv("GEMINI_MODEL", "gemini-2.5-flash"),
        embedding_model=os.getenv("EMBEDDING_MODEL", "all-MiniLM-L6-v2"),
        sqlite_db_path=os.getenv("SQLITE_DB_PATH", str(Path(__file__).resolve().parents[1] / "data" / "studymate.db")),
        chroma_persist_dir=os.getenv("CHROMA_PERSIST_DIR", str(Path(__file__).resolve().parents[1] / "chroma_db")),
        upload_storage_dir=os.getenv("UPLOAD_STORAGE_DIR", str(Path(__file__).resolve().parents[1] / "data" / "uploads")),
        admin_username=os.getenv("ADMIN_USERNAME", "admin"),
        admin_password=os.getenv("ADMIN_PASSWORD", ""),
        admin_api_token=os.getenv("ADMIN_API_TOKEN", ""),
        cors_origins=os.getenv("BACKEND_CORS_ORIGINS", "*"),
    )
