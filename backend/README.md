# AI StudyMate — Python FastAPI + RAG Backend & Streamlit Admin Console

## Setup
1. Create and activate a Python 3.11+ virtual environment:
   ```bash
   python -m venv .venv
   source .venv/bin/activate
   pip install -r backend/requirements.txt
   ```
2. Copy `backend/.env.example` to `backend/.env` and set:
   - `GEMINI_API_KEY`
   - `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_API_TOKEN`
3. Start the FastAPI server from the repository root:
   ```bash
   uvicorn backend.main:app --host 0.0.0.0 --port 8000 --reload
   ```
4. Start the Streamlit Admin & Testing Dashboard in another terminal:
   ```bash
   streamlit run backend/streamlit_app.py --server.port 8501
   ```
5. Run the Python test suite:
   ```bash
   python3 -m unittest discover -s backend/tests -v
   ```
