"""Season labels shared by every collector adapter.

Accepted forms:
- ``YYYY/YY`` split seasons (Premier League, LaLiga, WSL, …). The second year must be the next year.
- ``YY/YY`` which is stored as ``20YY/YY`` (SofaScore often sends ``26/27``)
- ``YYYY`` calendar-year leagues (MLS, Brasileirão)

Years must fall in 2000–2100. A missing or unreadable label is an error.
Nothing here guesses a season.
"""

from __future__ import annotations

import re
from datetime import date, datetime
from typing import Any

from collector.errors import CollectorError

# SofaScore sends "26/27". Store it as "2026/27".
CENTURY_PREFIX = "20"
MIN_SEASON_YEAR = 2000
MAX_SEASON_YEAR = 2100
# Split seasons open in July, matching the backend span. A date in Jan–Jun belongs to the season that started the previous July.
SPLIT_SEASON_START_MONTH = 7

SPLIT_SEASON = re.compile(r"^(\d{4})/(\d{2})$")
SHORT_SPLIT_SEASON = re.compile(r"^(\d{2})/(\d{2})$")
CALENDAR_SEASON = re.compile(r"^(\d{4})$")


class SeasonLabelError(CollectorError, ValueError):
    """A season label is missing or not one of the accepted forms."""


def normalize_season_label(raw: Any) -> str:
    """Return ``YYYY/YY`` or ``YYYY``. Raises ``SeasonLabelError`` otherwise."""
    text = _label_text(raw)
    split = SPLIT_SEASON.fullmatch(text)
    if split:
        return _validated_split(int(split.group(1)), int(split.group(2)))
    short = SHORT_SPLIT_SEASON.fullmatch(text)
    if short:
        return _validated_split(int(f"{CENTURY_PREFIX}{short.group(1)}"), int(short.group(2)))
    if CALENDAR_SEASON.fullmatch(text):
        year = int(text)
        if year < MIN_SEASON_YEAR or year > MAX_SEASON_YEAR:
            raise SeasonLabelError(f"Unrecognised season label {text!r}")
        return text
    raise SeasonLabelError(f"Unrecognised season label {text!r}")


def require_season(raw: Any, *, source: str) -> str:
    """Normalise ``raw`` or raise ``SeasonLabelError`` naming ``source`` and the bad value.

    Every adapter uses this for a missing or unreadable label so the wording stays in one place.
    """
    if _is_blank(raw):
        shown = "missing" if raw is None or (isinstance(raw, str) and not raw.strip()) else raw
        raise SeasonLabelError(
            f"{source}: season missing or unreadable ({shown}). Refusing to guess the season."
        )
    try:
        return normalize_season_label(raw)
    except SeasonLabelError:
        raise SeasonLabelError(
            f"Unrecognised season label '{_shown(raw)}' from {source}; expected YYYY/YY or YYYY."
        ) from None


def split_season_for(value: Any, *, source: str) -> str:
    """Split-season label for a match date.

    ``start = year if month >= 7 else year - 1``. July opens the new season, so a WSL
    deadline in January or May still belongs to the season that started the previous July.
    FPL and WSL both use this so a mid-season deadline cannot jump the label forward.
    """
    parsed = _parse_datetime(value)
    if parsed is None:
        return require_season(value, source=source)
    start = parsed.year if parsed.month >= SPLIT_SEASON_START_MONTH else parsed.year - 1
    end_yy = (start + 1) % 100
    return require_season(f"{start}/{end_yy:02d}", source=source)


def _validated_split(start: int, end_yy: int) -> str:
    label = f"{start}/{end_yy:02d}"
    if start < MIN_SEASON_YEAR or start > MAX_SEASON_YEAR or end_yy != (start + 1) % 100:
        raise SeasonLabelError(f"Unrecognised season label {label!r}")
    return label


def _parse_datetime(value: Any) -> datetime | None:
    if isinstance(value, datetime):
        return value
    if isinstance(value, date):
        return datetime(value.year, value.month, value.day)
    if not isinstance(value, str):
        return None
    text = value.strip()
    if text.endswith("Z"):
        text = text[:-1] + "+00:00"
    try:
        return datetime.fromisoformat(text)
    except ValueError:
        return None


def _is_blank(raw: Any) -> bool:
    if raw is None:
        return True
    if isinstance(raw, str) and not raw.strip():
        return True
    return False


def _shown(raw: Any) -> str:
    if isinstance(raw, str):
        return raw.strip()
    try:
        return _label_text(raw)
    except SeasonLabelError:
        return str(raw).strip()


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
