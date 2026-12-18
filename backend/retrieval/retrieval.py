"""ChromaDB vector retrieval service with SQLite/in-memory cosine fallback."""

from __future__ import annotations

from pathlib import Path
from typing import Any

from backend.database.database import StudyDatabase
from backend.embeddings.embeddings import EmbeddingService, cosine_similarity

try:
    import chromadb
except ImportError:  # pragma: no cover - optional when chromadb is not installed
    chromadb = None  # type: ignore[assignment]


class RetrievalService:
    def __init__(
        self,
        db: StudyDatabase,
        embeddings: EmbeddingService,
        chroma_persist_dir: str,
        collection_name: str = "studymate_chunks",
    ) -> None:
        self.db = db
        self.embeddings = embeddings
        self.chroma_persist_dir = chroma_persist_dir
        self.collection_name = collection_name
        self._client = None
        self._collection = None
        self._init_chroma()

    def _init_chroma(self) -> None:
        if chromadb is None:
            return
        Path(self.chroma_persist_dir).mkdir(parents=True, exist_ok=True)
        self._client = chromadb.PersistentClient(path=self.chroma_persist_dir)
        self._collection = self._client.get_or_create_collection(
            name=self.collection_name,
            metadata={"hnsw:space": "cosine"},
        )

    @property
    def vector_store_mode(self) -> str:
        return "chromadb" if self._collection is not None else "sqlite-cosine-fallback"

    def index_document_chunks(
        self,
        user_id: str,
        document_id: str,
        document_title: str,
        subject: str,
        chunks: list[dict[str, Any]],
    ) -> int:
        if not chunks:
            return 0
        texts = [str(c["content"]) for c in chunks]
        vectors = self.embeddings.embed_texts(texts)

        if self._collection is not None:
            ids = [f"{document_id}_p{c['page_number']}_c{c['chunk_index']}" for c in chunks]
            metadatas = [
                {
                    "user_id": user_id,
                    "document_id": document_id,
                    "document_title": document_title,
                    "subject": subject,
                    "page_number": int(c["page_number"]),
                    "chunk_index": int(c["chunk_index"]),
                }
                for c in chunks
            ]
            self._collection.upsert(
                ids=ids,
                embeddings=vectors,
                documents=texts,
                metadatas=metadatas,
            )
        return len(chunks)

    def delete_document_vectors(self, document_id: str) -> None:
        if self._collection is not None:
            self._collection.delete(where={"document_id": document_id})

    def search_chunks(
        self,
        user_id: str,
        query: str,
        document_id: str | None = None,
        subject: str | None = None,
        top_k: int = 6,
    ) -> list[dict[str, Any]]:
        if self._collection is not None:
            where_clauses: list[dict[str, Any]] = [{"user_id": user_id}]
            if document_id:
                where_clauses.append({"document_id": document_id})
            if subject and not document_id:
                # Prefer subject-matching documents first; fall back across user docs if none match
                subject_docs = [
                    d for d in self.db.list_documents(user_id)
                    if d["subject"].lower() == subject.lower()
                ]
                if subject_docs:
                    where_clauses.append({"subject": subject_docs[0]["subject"]})

            where_filter: dict[str, Any] = where_clauses[0] if len(where_clauses) == 1 else {"$and": where_clauses}
            q_vec = self.embeddings.embed_query(query)
            res = self._collection.query(
                query_embeddings=[q_vec],
                n_results=max(1, top_k),
                where=where_filter,
            )
            docs = (res.get("documents") or [[]])[0]
            metas = (res.get("metadatas") or [[]])[0]
            dists = (res.get("distances") or [[]])[0]
            results: list[dict[str, Any]] = []
            for idx, text in enumerate(docs):
                meta = metas[idx] if idx < len(metas) else {}
                dist = float(dists[idx]) if idx < len(dists) else 1.0
                results.append(
                    {
                        "document_id": meta.get("document_id", ""),
                        "document_title": meta.get("document_title", ""),
                        "subject": meta.get("subject", ""),
                        "page_number": int(meta.get("page_number", 1)),
                        "chunk_index": int(meta.get("chunk_index", 0)),
                        "content": text,
                        "score": max(0.0, 1.0 - dist),
                    }
                )
            if results:
                return results

        # Fallback: compute cosine similarity directly over SQLite chunks
        candidates = self.db.get_document_chunks(document_id=document_id, user_id=user_id)
        if subject and not document_id:
            subj_matches = [c for c in candidates if c.get("subject", "").lower() == subject.lower()]
            if subj_matches:
                candidates = subj_matches

        if not candidates:
            return []

        q_vec = self.embeddings.embed_query(query)
        doc_vecs = self.embeddings.embed_texts([c["content"] for c in candidates])
        scored: list[tuple[float, dict[str, Any]]] = []
        for chunk, vec in zip(candidates, doc_vecs):
            sim = cosine_similarity(q_vec, vec)
            scored.append((sim, {**chunk, "score": sim}))

        scored.sort(key=lambda item: item[0], reverse=True)
        return [item[1] for item in scored[:top_k]]

    def stats(self) -> dict[str, Any]:
        chroma_count = self._collection.count() if self._collection is not None else 0
        sqlite_chunks = len(self.db.get_document_chunks())
        return {
            "vector_store_mode": self.vector_store_mode,
            "embedding_mode": self.embeddings.backend_mode,
            "embedding_model": self.embeddings.model_name,
            "chroma_vector_count": chroma_count,
            "sqlite_chunk_count": sqlite_chunks,
        }
