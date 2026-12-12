import json
import logging
import os
import random
import time

import httpx
from google import genai
from google.genai import errors, types

from prompt import (
    create_resume_analysis_prompt,
    create_tailored_resume_prompt,
    create_interview_questions_prompt,
    create_interview_feedback_prompt,
    create_interview_follow_up_prompt,
)

logger = logging.getLogger(__name__)

TRANSIENT_STATUS_CODES = {408, 429, 500, 502, 503, 504}


class GeminiService:

    def __init__(self):
        api_key = os.getenv("GEMINI_API_KEY")
        if not api_key:
            raise ValueError("GEMINI_API_KEY is not set")

        try:
            timeout_ms = int(os.getenv("GEMINI_TIMEOUT_MS", "30000"))
        except ValueError:
            timeout_ms = 30000

        # Keep network waits bounded even if an environment value is misconfigured.
        timeout_ms = min(max(timeout_ms, 5000), 30000)
        self.client = genai.Client(
            api_key=api_key,
            http_options=types.HttpOptions(timeout=timeout_ms),
        )

        self.primary_model = "gemini-3.6-flash"
        self.fallback_model = "gemini-3.5-flash"

    @staticmethod
    def _is_transient_error(error: Exception) -> bool:
        if isinstance(error, (TimeoutError, ConnectionError, httpx.TimeoutException, httpx.NetworkError)):
            return True

        if isinstance(error, errors.APIError):
            try:
                return int(error.code) in TRANSIENT_STATUS_CODES
            except (TypeError, ValueError):
                return False

        return False

    @staticmethod
    def _parse_response(response):
        if not response.text:
            raise RuntimeError("Gemini returned an empty response")

        result = response.text.strip()
        if result.startswith("```"):
            result = result.removeprefix("```json").removeprefix("```")
            if result.endswith("```"):
                result = result[:-3]
            result = result.strip()

        # Invalid model output is not retried: repeating the same paid request
        # is unlikely to fix malformed JSON and can increase usage costs.
        return json.loads(result)

    def _generate(self, prompt: str):
        last_error = None
        models = (self.primary_model, self.fallback_model)

        for model_index, model in enumerate(models):
            try:
                logger.info("Requesting Gemini generation (model=%s)", model)
                response = self.client.models.generate_content(
                    model=model,
                    contents=prompt,
                )
                return self._parse_response(response)

            except errors.APIError as error:
                last_error = error
                status_code = getattr(error, "code", None)
                logger.warning(
                    "Gemini API request failed (model=%s, status=%s)",
                    model,
                    status_code,
                )

                # Retry at most once, and only for errors likely to be temporary.
                # The fallback model is then attempted once; total calls are capped
                # at three so a single user action cannot trigger an unbounded loop.
                if model_index == 0 and self._is_transient_error(error):
                    time.sleep(0.5 + random.uniform(0, 0.5))
                    try:
                        logger.info("Retrying transient Gemini failure once")
                        response = self.client.models.generate_content(
                            model=model,
                            contents=prompt,
                        )
                        return self._parse_response(response)
                    except (errors.APIError, TimeoutError, ConnectionError, httpx.TimeoutException, httpx.NetworkError) as retry_error:
                        last_error = retry_error
                        logger.warning(
                            "Gemini retry failed (error_type=%s, status=%s)",
                            type(retry_error).__name__,
                            getattr(retry_error, "code", None),
                        )

            except (TimeoutError, ConnectionError, httpx.TimeoutException, httpx.NetworkError) as error:
                last_error = error
                logger.warning(
                    "Gemini network request failed (model=%s, error_type=%s)",
                    model,
                    type(error).__name__,
                )
                if model_index == 0:
                    time.sleep(0.5 + random.uniform(0, 0.5))
                    try:
                        response = self.client.models.generate_content(
                            model=model,
                            contents=prompt,
                        )
                        return self._parse_response(response)
                    except (errors.APIError, TimeoutError, ConnectionError) as retry_error:
                        last_error = retry_error
                        logger.warning(
                            "Gemini network retry failed (error_type=%s)",
                            type(retry_error).__name__,
                        )

            except (json.JSONDecodeError, RuntimeError):
                # Do not issue another billable generation for malformed output.
                raise

        raise RuntimeError(
            f"Gemini service unavailable after bounded attempts "
            f"({type(last_error).__name__ if last_error else 'unknown error'})"
        ) from last_error

    def analyze_resume(self, resume_text: str, job_description: str):
        prompt = create_resume_analysis_prompt(resume_text, job_description)
        return self._generate(prompt)

    def tailor_resume(self, resume_text: str, job_description: str):
        prompt = create_tailored_resume_prompt(resume_text, job_description)
        return self._generate(prompt)

    def generate_interview_questions(
        self,
        resume_text: str,
        job_description: str,
        num_questions: int = 5,
    ):
        prompt = create_interview_questions_prompt(
            resume_text, job_description, num_questions
        )
        return self._generate(prompt)

    def generate_interview_feedback(
        self,
        resume_text: str,
        job_description: str,
        transcript: list,
    ):
        prompt = create_interview_feedback_prompt(
            resume_text, job_description, transcript
        )
        return self._generate(prompt)

    def generate_interview_follow_up(
        self,
        resume_text: str,
        job_description: str,
        question: str,
        answer: str,
        history: list,
    ):
        prompt = create_interview_follow_up_prompt(
            resume_text, job_description, question, answer, history
        )
        result = self._generate(prompt)
        return {"question": str(result.get("question", "")).strip()}
