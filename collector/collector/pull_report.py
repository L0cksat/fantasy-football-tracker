"""Per-league isolation for ``python -m collector pull``.

One competition's failure must not stop the others. Third-party HTTP errors are
reported as exception class, status code, and league slug. The raw message is
dropped because ``requests`` puts paths, user ids and query tokens in it.
Our own ``ValueError`` text (season labels, backend 409/422 JSON ``message``) is kept.
"""

from __future__ import annotations

import re
from collections.abc import Callable, Sequence
from dataclasses import dataclass
from typing import Any

import requests

_HTTP_URL = re.compile(r"https?://[^\s)>\"]+")
_WITH_URL = re.compile(r"with url: \S+")
_BACKEND_REJECTION = "Backend rejected ingest with HTTP "


@dataclass(frozen=True)
class LeaguePullResult:
    competition: str
    ok: bool
    error: str | None = None
    payload: dict[str, Any] | None = None


def isolate_league_pull(competition: str, action: Callable[[], dict[str, Any]]) -> LeaguePullResult:
    """Run ``action`` for one league. Any exception becomes a failed result."""
    try:
        return LeaguePullResult(competition=competition, ok=True, payload=action())
    except Exception as exc:
        return LeaguePullResult(competition=competition, ok=False, error=public_failure(exc))


def execute_pulls(
    jobs: Sequence[tuple[str, Callable[[], dict[str, Any]]]],
) -> list[LeaguePullResult]:
    """Run every league job. A failure in one does not skip the rest."""
    return [isolate_league_pull(name, action) for name, action in jobs]


def format_pull_summary(results: Sequence[LeaguePullResult]) -> str:
    ok = sum(1 for item in results if item.ok)
    failed = len(results) - ok
    lines = [f"Pull summary: {ok} ok, {failed} failed"]
    for item in results:
        if item.ok:
            lines.append(f"  {item.competition}: ok")
        else:
            lines.append(f"  {item.competition}: failed - {item.error}")
    return "\n".join(lines)


def pull_exit_code(results: Sequence[LeaguePullResult]) -> int:
    """Non-zero when any league failed, so the scheduled task is visible as failed."""
    return 1 if any(not item.ok for item in results) else 0


def public_failure(exc: BaseException) -> str:
    if isinstance(exc, ValueError) and str(exc).startswith(_BACKEND_REJECTION):
        return str(exc).strip()
    if _is_third_party_http(exc):
        status = _http_status(exc)
        if status is None:
            return exc.__class__.__name__
        return f"{exc.__class__.__name__} HTTP {status}"
    text = str(exc).strip() or exc.__class__.__name__
    text = _HTTP_URL.sub("[redacted-url]", text)
    return _WITH_URL.sub("with url: [redacted-url]", text)


def _is_third_party_http(exc: BaseException) -> bool:
    if isinstance(exc, requests.RequestException):
        return True
    module = exc.__class__.__module__ or ""
    return module.startswith("curl_cffi") or module.startswith("urllib3")


def _http_status(exc: BaseException) -> int | None:
    response = getattr(exc, "response", None)
    status = getattr(response, "status_code", None)
    if isinstance(status, int):
        return status
    return None
