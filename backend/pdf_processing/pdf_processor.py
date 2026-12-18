"""PDF text extraction using PyMuPDF (fitz) with page-number preservation and overlap chunking."""

from __future__ import annotations

import re
from dataclasses import dataclass
from typing import Any

try:
    import fitz  # PyMuPDF
except ImportError:  # pragma: no cover - optional in environments without PyMuPDF installed
    fitz = None  # type: ignore[assignment]


class PdfProcessingError(RuntimeError):
    """Raised when a PDF is invalid, password-protected, or contains no readable text."""


@dataclass(frozen=True)
class ExtractedPage:
    page_number: int
    text: str


def clean_text(raw: str) -> str:
    return re.sub(r"\s+", " ", raw).strip()


def chunk_pages(
    pages: list[ExtractedPage],
    chunk_words: int = 180,
    overlap_words: int = 35,
) -> list[dict[str, Any]]:
    """Split extracted pages into overlapping chunks while preserving exact 1-based page numbers."""
    chunks: list[dict[str, Any]] = []
    step = max(1, chunk_words - overlap_words)

    for page in pages:
        words = clean_text(page.text).split()
        if not words:
            continue
        if len(words) <= chunk_words:
            chunks.append(
                {
                    "page_number": page.page_number,
                    "chunk_index": 0,
                    "content": " ".join(words),
                }
            )
            continue

        chunk_idx = 0
        start = 0
        while start < len(words):
            end = min(len(words), start + chunk_words)
            segment = " ".join(words[start:end])
            if len(segment) >= 20:
                chunks.append(
                    {
                        "page_number": page.page_number,
                        "chunk_index": chunk_idx,
                        "content": segment,
                    }
                )
                chunk_idx += 1
            if end >= len(words):
                break
            start += step

    return chunks


def extract_pdf_pages_from_bytes(pdf_bytes: bytes) -> tuple[int, list[ExtractedPage]]:
    """Extract per-page text from PDF bytes using PyMuPDF (fitz)."""
    if fitz is None:
        raise PdfProcessingError("PyMuPDF (fitz) is not installed. Install backend/requirements.txt first.")
    if not pdf_bytes or not pdf_bytes.lstrip().startswith(b"%PDF"):
        raise PdfProcessingError("Uploaded file is not a valid PDF document.")

    try:
        doc = fitz.open(stream=pdf_bytes, filetype="pdf")
    except Exception as exc:
        raise PdfProcessingError(f"Could not open PDF file: {exc}") from exc

    try:
        if doc.is_encrypted:
            raise PdfProcessingError("This PDF is password-protected. Please upload an unlocked PDF.")
        page_count = len(doc)
        if page_count == 0:
            raise PdfProcessingError("The PDF contains zero pages.")

        pages: list[ExtractedPage] = []
        for idx in range(page_count):
            page = doc.load_page(idx)
            text = clean_text(page.get_text("text") or "")
            if text:
                pages.append(ExtractedPage(page_number=idx + 1, text=text))

        if not pages:
            raise PdfProcessingError(
                "No selectable text was found in this PDF. Upload a text-based PDF or run OCR."
            )
        return page_count, pages
    finally:
        doc.close()


def process_pdf_bytes(
    pdf_bytes: bytes,
    chunk_words: int = 180,
    overlap_words: int = 35,
) -> tuple[int, list[ExtractedPage], list[dict[str, Any]]]:
    page_count, pages = extract_pdf_pages_from_bytes(pdf_bytes)
    chunks = chunk_pages(pages, chunk_words=chunk_words, overlap_words=overlap_words)
    if not chunks:
        raise PdfProcessingError("PDF pages contained insufficient text to build chunks.")
    return page_count, pages, chunks
