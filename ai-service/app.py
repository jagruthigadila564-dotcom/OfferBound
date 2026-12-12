import asyncio

from dotenv import load_dotenv

load_dotenv()

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field
from typing import Optional

from gemini_service import GeminiService


app = FastAPI(
    title="OfferBound AI Service"
)

gemini_service = GeminiService()
ai_request_slots = asyncio.Semaphore(4)
AI_ENDPOINTS = {
    "/analyze",
    "/tailor-resume",
    "/interview/questions",
    "/interview/follow-up",
    "/interview/feedback",
}


@app.middleware("http")
async def limit_ai_concurrency(request: Request, call_next):
    if request.method != "POST" or request.url.path not in AI_ENDPOINTS:
        return await call_next(request)

    try:
        await asyncio.wait_for(ai_request_slots.acquire(), timeout=1.0)
    except TimeoutError:
        return JSONResponse(
            status_code=503,
            content={"detail": "AI service is busy. Please retry shortly."},
            headers={"Retry-After": "5"},
        )

    try:
        return await call_next(request)
    finally:
        ai_request_slots.release()


@app.get("/health")
def health():
    return {"status": "ok"}


# =========================================================
# HOME
# =========================================================

@app.get("/")
def home():

    return {
        "message": "OfferBound AI Service is running"
    }


# =========================================================
# RESUME ANALYSIS
# =========================================================

class AnalysisRequest(BaseModel):

    resume_text: str = Field(
        ...,
        alias="resumeText",
        min_length=1,
        max_length=100000,
    )

    job_description: str = Field(
        ...,
        alias="jobDescription",
        min_length=1,
        max_length=20000,
    )

    resume_id: Optional[int] = Field(
        None,
        alias="resumeId"
    )

    model_config = {
        "populate_by_name": True
    }


@app.post("/analyze")
def analyze_resume(
    request: AnalysisRequest
):

    result = gemini_service.analyze_resume(
        request.resume_text,
        request.job_description
    )

    return result


# =========================================================
# TAILOR RESUME
# =========================================================

class TailorResumeRequest(BaseModel):

    resume_text: str = Field(
        ...,
        alias="resumeText",
        min_length=1,
        max_length=100000,
    )

    job_description: str = Field(
        ...,
        alias="jobDescription",
        min_length=1,
        max_length=20000,
    )

    model_config = {
        "populate_by_name": True
    }


@app.post("/tailor-resume")
def tailor_resume(
    request: TailorResumeRequest
):

    result = gemini_service.tailor_resume(
        request.resume_text,
        request.job_description
    )

    return result


# =========================================================
# MOCK INTERVIEW - QUESTIONS
# =========================================================

class InterviewQuestionsRequest(BaseModel):

    resume_text: str = Field(
        ...,
        alias="resumeText",
        min_length=1,
        max_length=100000,
    )

    job_description: str = Field(
        ...,
        alias="jobDescription",
        min_length=1,
        max_length=20000,
    )

    num_questions: int = Field(
        5,
        alias="numQuestions",
        ge=1,
        le=10,
    )

    model_config = {
        "populate_by_name": True
    }


@app.post("/interview/questions")
def generate_interview_questions(
    request: InterviewQuestionsRequest
):

    return gemini_service.generate_interview_questions(
        request.resume_text,
        request.job_description,
        request.num_questions
    )



class InterviewFollowUpRequest(BaseModel):
    resume_text: str = Field(..., alias="resumeText")
    job_description: str = Field(..., alias="jobDescription")
    question: str = Field(..., min_length=1, max_length=10000)
    answer: str = Field(..., max_length=20000)
    history: list = Field(default_factory=list, max_length=20)

    model_config = {"populate_by_name": True}


@app.post("/interview/follow-up")
def interview_follow_up(request: InterviewFollowUpRequest):
    return gemini_service.generate_interview_follow_up(
        request.resume_text,
        request.job_description,
        request.question,
        request.answer,
        request.history
    )


# =========================================================
# MOCK INTERVIEW - FEEDBACK
# =========================================================

class InterviewFeedbackRequest(BaseModel):

    resume_text: str = Field(
        ...,
        alias="resumeText",
        min_length=1,
        max_length=100000,
    )

    job_description: str = Field(
        ...,
        alias="jobDescription",
        min_length=1,
        max_length=20000,
    )

    transcript: list = Field(
        ...,
        max_length=20,
    )

    model_config = {
        "populate_by_name": True
    }


@app.post("/interview/feedback")
def interview_feedback(
    request: InterviewFeedbackRequest
):

    if not request.transcript:
        return {
            "overall_score": 0,
            "communication_score": 0,
            "technical_score": 0,
            "strengths": [],
            "improvements": [
                "No interview answers were provided."
            ],
            "question_feedback": [],
            "summary": "No interview was completed."
        }

    return gemini_service.generate_interview_feedback(
        request.resume_text,
        request.job_description,
        request.transcript
    )