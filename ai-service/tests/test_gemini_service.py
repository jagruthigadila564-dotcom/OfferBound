import importlib
import sys
import types
from unittest.mock import Mock

import pytest

# gemini_service imports prompt builders at module load. These tests exercise
# provider/retry behavior only, so keep prompt construction isolated.
prompt_stub = types.ModuleType("prompt")
for name in (
    "create_resume_analysis_prompt",
    "create_tailored_resume_prompt",
    "create_interview_questions_prompt",
    "create_interview_feedback_prompt",
    "create_interview_follow_up_prompt",
):
    setattr(prompt_stub, name, lambda *args, **kwargs: "test prompt")
sys.modules.setdefault("prompt", prompt_stub)

import gemini_service


class FakeResponse:
    def __init__(self, text):
        self.text = text


def make_service(generate_content):
    service = gemini_service.GeminiService.__new__(gemini_service.GeminiService)
    service.primary_model = "primary-model"
    service.fallback_model = "fallback-model"
    service.client = types.SimpleNamespace(
        models=types.SimpleNamespace(generate_content=generate_content)
    )
    return service


def test_primary_model_success_does_not_retry():
    generate = Mock(return_value=FakeResponse('{"ok": true}'))
    service = make_service(generate)

    assert service._generate("prompt") == {"ok": True}
    assert generate.call_count == 1
    assert generate.call_args.kwargs["model"] == "primary-model"


def test_timeout_retries_primary_once_then_returns_success(monkeypatch):
    generate = Mock(side_effect=[TimeoutError("slow"), FakeResponse('{"ok": true}')])
    monkeypatch.setattr(gemini_service.time, "sleep", lambda _: None)
    service = make_service(generate)

    assert service._generate("prompt") == {"ok": True}
    assert generate.call_count == 2
    assert all(call.kwargs["model"] == "primary-model" for call in generate.call_args_list)


def test_httpx_timeout_is_retried(monkeypatch):
    generate = Mock(
        side_effect=[
            gemini_service.httpx.ReadTimeout("provider timeout"),
            FakeResponse('{"ok": true}'),
        ]
    )
    monkeypatch.setattr(gemini_service.time, "sleep", lambda _: None)
    service = make_service(generate)

    assert service._generate("prompt") == {"ok": True}
    assert generate.call_count == 2


def test_transient_failures_use_fallback_with_three_call_cap(monkeypatch):
    generate = Mock(
        side_effect=[
            TimeoutError("primary timeout"),
            ConnectionError("primary retry timeout"),
            FakeResponse('{"model": "fallback"}'),
        ]
    )
    monkeypatch.setattr(gemini_service.time, "sleep", lambda _: None)
    service = make_service(generate)

    assert service._generate("prompt") == {"model": "fallback"}
    assert generate.call_count == 3
    assert [call.kwargs["model"] for call in generate.call_args_list] == [
        "primary-model",
        "primary-model",
        "fallback-model",
    ]


def test_malformed_json_is_not_retried():
    generate = Mock(return_value=FakeResponse("not-json"))
    service = make_service(generate)

    with pytest.raises(ValueError):
        service._generate("prompt")

    assert generate.call_count == 1


def test_empty_response_is_not_retried():
    generate = Mock(return_value=FakeResponse(""))
    service = make_service(generate)

    with pytest.raises(RuntimeError, match="empty response"):
        service._generate("prompt")

    assert generate.call_count == 1


def test_timeout_configuration_is_bounded(monkeypatch):
    captured = {}
    monkeypatch.setenv("GEMINI_API_KEY", "test-key")
    monkeypatch.setenv("GEMINI_TIMEOUT_MS", "1")

    def fake_client(**kwargs):
        captured.update(kwargs)
        return object()

    monkeypatch.setattr(gemini_service.genai, "Client", fake_client)
    gemini_service.GeminiService()

    assert captured["api_key"] == "test-key"
    assert captured["http_options"].timeout == 5000



def test_timeout_configuration_has_a_30_second_upper_bound(monkeypatch):
    captured = {}
    monkeypatch.setenv("GEMINI_API_KEY", "test-key")
    monkeypatch.setenv("GEMINI_TIMEOUT_MS", "999999")

    def fake_client(**kwargs):
        captured.update(kwargs)
        return object()

    monkeypatch.setattr(gemini_service.genai, "Client", fake_client)
    gemini_service.GeminiService()

    assert captured["http_options"].timeout == 30000
