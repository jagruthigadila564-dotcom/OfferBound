import os

import pytest
from fastapi.testclient import TestClient
from pydantic import ValidationError

os.environ.setdefault("GEMINI_API_KEY", "test-key")

from app import AnalysisRequest, InterviewQuestionsRequest, app


client = TestClient(app)


def test_health_endpoint_returns_only_minimal_status():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_analysis_payload_rejects_oversized_resume_text():
    with pytest.raises(ValidationError):
        AnalysisRequest(
            resumeText="x" * 100001,
            jobDescription="Backend engineer",
        )


def test_interview_question_count_is_bounded():
    with pytest.raises(ValidationError):
        InterviewQuestionsRequest(
            resumeText="Resume text",
            jobDescription="Backend engineer",
            numQuestions=1000,
        )
