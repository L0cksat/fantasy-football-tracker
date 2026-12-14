"""Season labels shared by every collector adapter.

Accepted forms:
- ``YYYY/YY`` split seasons (Premier League, LaLiga, WSL, …)
- ``YY/YY`` which is stored as ``20YY/YY`` (SofaScore often sends ``26/27``)
- ``YYYY`` calendar-year leagues (MLS, Brasileirão)

A missing or unreadable label is an error. Nothing here guesses a season.
"""

from __future__ import annotations

import re
from typing import Any

# SofaScore sends "26/27". Store it as "2026/27".
CENTURY_PREFIX = "20"

SPLIT_SEASON = re.compile(r"^(\d{4})/(\d{2})$")
SHORT_SPLIT_SEASON = re.compile(r"^(\d{2})/(\d{2})$")
CALENDAR_SEASON = re.compile(r"^(\d{4})$")

UNRECOGNISED_SEASON = "Unrecognised season label '{value}' from {source}; expected YYYY/YY or YYYY."


class SeasonLabelError(ValueError):
    """A season label is missing or not one of the accepted forms."""


def normalize_season_label(raw: Any) -> str:
    """Return ``YYYY/YY`` or ``YYYY``. Raises ``SeasonLabelError`` otherwise."""
    text = _label_text(raw)
    if SPLIT_SEASON.fullmatch(text) or CALENDAR_SEASON.fullmatch(text):
        return text
    short = SHORT_SPLIT_SEASON.fullmatch(text)
    if short:
        return f"{CENTURY_PREFIX}{short.group(1)}/{short.group(2)}"
    raise SeasonLabelError(f"Unrecognised season label {text!r}")


def require_season(raw: Any, *, source: str) -> str:
    """Normalise ``raw`` or raise ``SeasonLabelError`` naming ``source`` and the bad value."""
    if _is_blank(raw):
        shown = "missing" if raw is None else raw
        raise SeasonLabelError(
            f"{source}: season missing or unreadable ({shown}). Refusing to guess the season."
        )
    try:
        return normalize_season_label(raw)
    except SeasonLabelError:
        raise SeasonLabelError(UNRECOGNISED_SEASON.format(value=_shown(raw), source=source)) from None


def _is_blank(raw: Any) -> bool:
    if raw is None:
        return True
    if isinstance(raw, str) and not raw.strip():
        return True
    return False


def _shown(raw: Any) -> str:
    text = _label_text(raw) if not isinstance(raw, str) else raw.strip()
    return text


def _label_text(raw: Any) -> str:
    if isinstance(raw, bool) or raw is None:
        raise SeasonLabelError(f"Unrecognised season label {raw!r}")
    if isinstance(raw, int):
        return str(raw)
    if isinstance(raw, float):
        if not raw.is_integer():
            raise SeasonLabelError(f"Unrecognised season label {raw!r}")
        return str(int(raw))
    return str(raw).strip()
