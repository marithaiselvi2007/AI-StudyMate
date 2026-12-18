"""Authenticated Streamlit administrative and RAG testing dashboard for AI StudyMate."""

from __future__ import annotations

import hmac
import sys
from pathlib import Path
from typing import Any

_REPO_ROOT = str(Path(__file__).resolve().parents[1])
if _REPO_ROOT not in sys.path:
    sys.path.insert(0, _REPO_ROOT)

import streamlit as st

from backend.config.settings import get_settings
from backend.gemini.gemini_service import STUDY_SUBJECT_PRESETS
from backend.pdf_processing.pdf_processor import PdfProcessingError
from backend.services.study_service import StudyBackendService

st.set_page_config(
    page_title="AI StudyMate Admin & Testing Console",
    page_icon="📚",
    layout="wide",
)


@st.cache_resource
def load_backend_service() -> StudyBackendService:
    return StudyBackendService(get_settings())


def authenticate(username: str, password: str, expected_user: str, expected_pass: str) -> bool:
    if not expected_pass:
        return False
    return hmac.compare_digest(username.strip(), expected_user) and hmac.compare_digest(password, expected_pass)


def render_login_gate(service: StudyBackendService) -> bool:
    if st.session_state.get("admin_authenticated"):
        return True

    st.title("AI StudyMate Admin & RAG Testing Console")
    st.caption("Authentication is required to inspect documents, vector indexes, and run administrative tests.")

    if not service.settings.admin_password:
        st.error(
            "ADMIN_PASSWORD is not configured in backend/.env. "
            "Set ADMIN_USERNAME and ADMIN_PASSWORD in backend/.env before signing in."
        )

    with st.form("admin_login_form"):
        username = st.text_input("Admin Username", value="")
        password = st.text_input("Admin Password", type="password", value="")
        submitted = st.form_submit_button("Sign In")

    if submitted:
        if authenticate(username, password, service.settings.admin_username, service.settings.admin_password):
            st.session_state["admin_authenticated"] = True
            st.session_state["admin_user"] = username.strip()
            st.rerun()
        else:
            st.error("Invalid administrator credentials.")
    return False


def main() -> None:
    service = load_backend_service()
    if not render_login_gate(service):
        return

    with st.sidebar:
        st.success(f"Signed in as: {st.session_state.get('admin_user', 'admin')}")
        if st.button("Sign Out"):
            st.session_state["admin_authenticated"] = False
            st.rerun()
        st.divider()
        stats: dict[str, Any] = service.retrieval.stats()
        st.metric("Indexed Chunks (SQLite)", stats["sqlite_chunk_count"])
        st.metric("ChromaDB Vectors", stats["chroma_vector_count"])
        st.write(f"Vector Store: `{stats['vector_store_mode']}`")
        st.write(f"Embeddings: `{stats['embedding_mode']}`")
        st.write(f"Gemini API: `{'Configured' if service.gemini.is_configured else 'Missing Key'}`")

    st.title("AI StudyMate — Backend Admin & Testing Dashboard")
    tabs = st.tabs([
        "1. System & Health",
        "2. PDF & Chunk Inspector",
        "3. RAG & Citation Verification",
        "4. Quiz & Unsupported Question Testing",
    ])

    with tabs[0]:
        st.subheader("Backend Health & Vector Statistics")
        col1, col2, col3, col4 = st.columns(4)
        docs = service.db.list_documents()
        col1.metric("Documents", len(docs))
        col2.metric("Total Chunks", stats["sqlite_chunk_count"])
        col3.metric("Chroma Vectors", stats["chroma_vector_count"])
        col4.metric("Gemini Configured", "Yes" if service.gemini.is_configured else "No")
        st.json({
            "sqlite_db_path": service.settings.sqlite_db_path,
            "chroma_persist_dir": service.settings.chroma_persist_dir,
            "gemini_model": service.settings.gemini_model,
            **stats,
        })

    with tabs[1]:
        st.subheader("Upload & Inspect PDF Documents")
        with st.form("admin_pdf_upload"):
            test_user_id = st.text_input("User ID", value="admin_test_user")
            doc_subject = st.selectbox("Subject", STUDY_SUBJECT_PRESETS + ["General"])
            uploaded = st.file_uploader("Choose a PDF file", type=["pdf"])
            upload_btn = st.form_submit_button("Process & Index PDF")

        if upload_btn and uploaded is not None:
            try:
                record = service.ingest_pdf(
                    user_id=test_user_id.strip() or "admin_test_user",
                    filename=uploaded.name,
                    subject=doc_subject,
                    pdf_bytes=uploaded.read(),
                )
                st.success(f"Indexed '{record['title']}' ({record['page_count']} pages, {record['chunk_count']} chunks).")
            except PdfProcessingError as exc:
                st.error(str(exc))

        docs = service.db.list_documents()
        if not docs:
            st.info("No documents indexed in SQLite yet.")
        else:
            doc_options = {f"{d['title']} ({d['subject']} • {d['status']}) [{d['id']}]": d for d in docs}
            chosen_label = st.selectbox("Inspect Document", list(doc_options.keys()))
            chosen = doc_options[chosen_label]
            st.write(chosen)
            chunks = service.db.get_document_chunks(document_id=chosen["id"])
            st.write(f"Showing {len(chunks)} chunks (with preserved page numbers):")
            for c in chunks[:50]:
                with st.expander(f"Page {c['page_number']} • Chunk #{c['chunk_index']} ({c['embedding_status']})"):
                    st.write(c["content"])

    with tabs[2]:
        st.subheader("Vector Similarity Search & Grounded Citation Test")
        test_uid = st.text_input("Target User ID", value="admin_test_user", key="rag_uid")
        active_subj = st.selectbox("Active Chat Subject", STUDY_SUBJECT_PRESETS, key="rag_subj")
        query = st.text_input("Question to Test", placeholder="Ask a subject question or PDF question...")
        if st.button("Run Retrieval + Gemini Check") and query.strip():
            hits = service.retrieval.search_chunks(user_id=test_uid, query=query, subject=active_subj, top_k=5)
            st.markdown("**Top Retrieved Chunks (ChromaDB / Cosine):**")
            for h in hits:
                st.caption(f"{h.get('document_title')} • Page {h.get('page_number')} • Score {h.get('score', 0):.3f}")
                st.write(h.get("content", "")[:350])

            try:
                ans = service.ask_chat(
                    user_id=test_uid,
                    conversation_id=f"admin_{test_uid}",
                    subject=active_subj,
                    question=query,
                )
                st.markdown("**Gemini Response:**")
                st.json(ans)
            except Exception as exc:
                st.error(f"Gemini test failed: {exc}")

    with tabs[3]:
        st.subheader("Quiz Generation & Unsupported/Off-Subject Testing")
        docs = service.db.list_documents()
        if docs:
            q_doc = st.selectbox("Select Document for Quiz Test", docs, format_func=lambda d: f"{d['title']} ({d['subject']})")
            q_topic = st.text_input("Quiz Topic (optional)")
            q_count = st.slider("Question Count", 1, 10, 3)
            if st.button("Generate Test Quiz"):
                try:
                    quiz = service.quiz_service.generate_quiz(
                        user_id=q_doc["user_id"],
                        document_id=q_doc["id"],
                        topic=q_topic,
                        difficulty="Medium",
                        question_type="MIXED",
                        count=q_count,
                    )
                    st.json(quiz)
                except Exception as exc:
                    st.error(f"Quiz generation failed: {exc}")

        st.divider()
        st.markdown("**Off-Subject Guardrail & Unsupported Question Verification**")
        guard_subj = st.selectbox("Active Conversation Subject", STUDY_SUBJECT_PRESETS, key="guard_subj")
        guard_q = st.text_input("Test Question (e.g., ask a Java question while Python is active)", key="guard_q")
        if st.button("Test Guardrail") and guard_q.strip():
            try:
                res = service.gemini.answer_question(
                    question=guard_q,
                    active_subject=guard_subj,
                    retrieved_chunks=[],
                    recent_history=[],
                    strict_pdf_only=False,
                )
                st.json(res)
            except Exception as exc:
                st.error(str(exc))


if __name__ == "__main__":
    main()
