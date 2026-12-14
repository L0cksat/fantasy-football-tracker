"""Per-league isolation for ``python -m collector pull``.

One competition's failure must not stop the others. Anything that is not our own
season error or backend 409/422 is reported as exception class and HTTP status.
The league slug is on the summary line. The exception message is not printed.
"""

from __future__ import annotations

from collections.abc import Callable, Sequence
from dataclasses import dataclass
from typing import Any

from collector.seasons import SeasonLabelError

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
    """Keep our season text and backend 409/422 reason. Every other exception is class and status only."""
    if _is_our_error(exc):
        return str(exc).strip()
    status = _http_status(exc)
    if status is None:
        return exc.__class__.__name__
    return f"{exc.__class__.__name__} HTTP {status}"


def _is_our_error(exc: BaseException) -> bool:
    if isinstance(exc, SeasonLabelError):
        return True
    return isinstance(exc, ValueError) and str(exc).startswith(_BACKEND_REJECTION)


def _http_status(exc: BaseException) -> int | None:
    response = getattr(exc, "response", None)
    status = getattr(response, "status_code", None)
    if isinstance(status, int):
        return status
    return None
