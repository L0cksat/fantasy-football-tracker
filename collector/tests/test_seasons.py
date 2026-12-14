import pytest

from collector.seasons import SeasonLabelError, normalize_season_label, require_season, split_season_for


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


@pytest.mark.parametrize(
    "raw",
    ["2026-27", "2026/2027", "season", "26/2027", "2026/28", "9999/00", "0000", "", None, True, 2026.5],
)
def test_normalize_season_label_rejects_anything_else(raw):
    with pytest.raises(SeasonLabelError):
        normalize_season_label(raw)


@pytest.mark.parametrize(
    ("raw", "expected"),
    [
        ("2027-01-01T00:00:00", "2026/27"),
        ("2027-01-10T18:00:00", "2026/27"),
        ("2027-05-16T18:00:00", "2026/27"),
        ("2027-06-30T23:00:00", "2026/27"),
        ("2027-07-01T00:00:00", "2027/28"),
        ("2027-08-20T18:00:00", "2027/28"),
        ("2027-12-31T23:00:00", "2027/28"),
        ("2026-08-21T17:30:00Z", "2026/27"),
    ],
)
def test_split_season_for_july_through_december_is_that_year_and_january_through_june_is_the_previous_year(
    raw, expected
):
    assert split_season_for(raw, source="test") == expected


def test_calendar_year_labels_stay_calendar_year_for_mls_and_brasileirao():
    """MLS and Brasileirão store YYYY. They do not go through the July split."""
    assert normalize_season_label("2026") == "2026"
    assert require_season("2026", source="SofaScore mls") == "2026"
    assert require_season(2026, source="SofaScore brasileirao-serie-a") == "2026"


def test_require_season_names_the_source_and_the_bad_value():
    with pytest.raises(SeasonLabelError, match="missing") as missing:
        require_season(None, source="FPL")
    assert "FPL" in str(missing.value)
    assert "2026/27" not in str(missing.value)

    with pytest.raises(SeasonLabelError, match="Unrecognised season label '2026-27' from laliga-fantasy"):
        require_season("2026-27", source="laliga-fantasy")
