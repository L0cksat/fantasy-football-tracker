import pytest

from collector.seasons import SeasonLabelError, normalize_season_label, require_season


@pytest.mark.parametrize(
    ("raw", "expected"),
    [
        ("2026/27", "2026/27"),
        (" 2026/27 ", "2026/27"),
        ("26/27", "2026/27"),
        ("2026", "2026"),
        (2026, "2026"),
        (2026.0, "2026"),
    ],
)
def test_normalize_season_label_accepts_known_forms(raw, expected):
    assert normalize_season_label(raw) == expected


@pytest.mark.parametrize("raw", ["2026-27", "2026/2027", "season", "26/2027", "", None, True, 2026.5])
def test_normalize_season_label_rejects_anything_else(raw):
    with pytest.raises(SeasonLabelError):
        normalize_season_label(raw)


def test_require_season_names_the_source_and_the_bad_value():
    with pytest.raises(SeasonLabelError, match="missing") as missing:
        require_season(None, source="FPL")
    assert "FPL" in str(missing.value)
    assert "2026/27" not in str(missing.value)

    with pytest.raises(SeasonLabelError, match="Unrecognised season label '2026-27' from laliga-fantasy"):
        require_season("2026-27", source="laliga-fantasy")
