"""Sentence Transformer embedding service with deterministic fallback for lightweight testing."""

from __future__ import annotations

import hashlib
import math
import re
from typing import Sequence

try:
    from sentence_transformers import SentenceTransformer
except ImportError:  # pragma: no cover - optional when sentence-transformers is not installed
    SentenceTransformer = None  # type: ignore[assignment]


class EmbeddingService:
    def __init__(self, model_name: str = "all-MiniLM-L6-v2") -> None:
        self.model_name = model_name
        self._model = None
        self._load_error: str | None = None

    def _ensure_model(self) -> None:
        if self._model is not None or self._load_error is not None:
            return
        if SentenceTransformer is None:
            self._load_error = "sentence-transformers package not installed"
            return
        try:
            self._model = SentenceTransformer(self.model_name)
        except Exception as exc:  # pragma: no cover
            self._load_error = str(exc)

    @property
    def backend_mode(self) -> str:
        self._ensure_model()
        return "sentence-transformers" if self._model is not None else f"hash-fallback ({self._load_error})"

    def embed_texts(self, texts: Sequence[str]) -> list[list[float]]:
        if not texts:
            return []
        self._ensure_model()
        if self._model is not None:
            vectors = self._model.encode(list(texts), normalize_embeddings=True)
            return [vec.tolist() for vec in vectors]
        return [self._fallback_embed(text) for text in texts]

    def embed_query(self, query: str) -> list[float]:
        return self.embed_texts([query])[0]

    @staticmethod
    def _fallback_embed(text: str, dims: int = 128) -> list[float]:
        vec = [0.0] * dims
        tokens = re.findall(r"[a-z0-9]+", text.lower())
        if not tokens:
            return vec
        for tok in tokens:
            digest = hashlib.sha256(tok.encode("utf-8")).digest()
            idx = int.from_bytes(digest[:4], "big") % dims
            sign = 1.0 if (digest[4] % 2 == 0) else -1.0
            vec[idx] += sign
        norm = math.sqrt(sum(v * v for v in vec)) or 1.0
        return [v / norm for v in vec]


def cosine_similarity(a: Sequence[float], b: Sequence[float]) -> float:
    if not a or not b or len(a) != len(b):
        return 0.0
    dot = sum(x * y for x, y in zip(a, b))
    na = math.sqrt(sum(x * x for x in a))
    nb = math.sqrt(sum(y * y for y in b))
    if na == 0.0 or nb == 0.0:
        return 0.0
    return dot / (na * nb)
