"""Per-league isolation for ``python -m collector pull``.

One competition's failure must not stop the others. The summary is safe to log:
HTTP URLs (which can carry SofaScore user ids) are redacted.
"""

from __future__ import annotations

import re
from collections.abc import Callable, Sequence
from dataclasses import dataclass
from typing import Any

_HTTP_URL = re.compile(r"https?://[^\s)>\"]+")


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
    text = str(exc).strip() or exc.__class__.__name__
    return _HTTP_URL.sub("[redacted-url]", text)
