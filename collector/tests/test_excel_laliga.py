from pathlib import Path

import pytest
from openpyxl import Workbook

from collector.adapters.excel_laliga import (
    _SQUADS_HEADERS,
    _TRANSFERS_HEADERS,
    load_workbook_payloads,
)


def _competition(book: Workbook, team_name: str = "Los Oficiales") -> None:
    sheet = book.create_sheet("Competition")
    sheet["A2"] = "teamName"
    sheet["B2"] = team_name
    sheet["A3"] = "managerName"
    sheet["B3"] = "Locksat"
    sheet["A4"] = "season"
    sheet["B4"] = "2026/27"


def test_example_rows_are_skipped(tmp_path: Path):
    path = tmp_path / "examples.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    squads = book.create_sheet("Squads")
    squads.append(list(_SQUADS_HEADERS))
    squads.append(
        [1, "GW1", "finished", 10, "EXAMPLE — delete this row", "FWD", "Sevilla", "starter", 4, None, None, "", ""]
    )
    book.save(path)
    try:
        load_workbook_payloads(path)
        raise AssertionError("example-only workbook should not import")
    except ValueError as exc:
        assert "No squad rows" in str(exc)


def test_import_excel_maps_squad_and_transfers(tmp_path: Path):
    path = tmp_path / "week.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    squads = book.create_sheet("Squads")
    squads.append(list(_SQUADS_HEADERS))
    squads.append(
        [1, "GW1", "finished", 71, "EXAMPLE — skip", "FWD", "Real Madrid", "starter", 9, 7, 12, "", ""]
    )
    squads.append(
        [1, "GW1", "finished", 71, "Kylian Mbappé", "FWD", "Real Madrid", "starter", 14, 8.1, 20, 823944, 2829]
    )
    squads.append(
        [1, "GW1", "finished", 71, "Pedri", "MID", "Barcelona", "squad", "", "", 12, "", ""]
    )
    transfers = book.create_sheet("Transfers")
    transfers.append(list(_TRANSFERS_HEADERS))
    transfers.append(
        [2, "GW2", "Bought", "Lamine Yamal", "Barcelona", "FWD", 18, "Market", 1399376, 2817]
    )
    transfers.append(
        [2, "GW2", "Sold", "Joselu", "Real Madrid", "FWD", 9, "Otro Manager FC", "", 2829]
    )
    book.save(path)

    snapshots, batch = load_workbook_payloads(path)
    assert len(snapshots) == 1
    snapshot = snapshots[0]
    assert snapshot.competition["source"] == "laliga-fantasy"
    assert snapshot.competition["slug"] == "laliga-fantasy-oficial"
    assert snapshot.team["name"] == "Los Oficiales"
    assert snapshot.gameweek["number"] == 1
    assert snapshot.teamPoints == 71
    assert snapshot.tripleCaptain is False
    assert [pick.player.name for pick in snapshot.picks] == ["Kylian Mbappé", "Pedri"]
    assert snapshot.picks[0].captain is False
    assert snapshot.picks[0].role == "starter"
    assert snapshot.picks[0].player.externalId == "823944"
    assert snapshot.picks[0].player.clubExternalId == "2829"
    assert snapshot.picks[1].role == "squad"
    assert snapshot.picks[1].player.externalId == "pedri-barcelona"
    assert snapshot.picks[1].injured is False
    assert batch is not None
    assert batch.rounds[0].number == 2
    bought, sold = batch.rounds[0].transfers
    assert bought.playerIn is not None
    assert bought.playerOut is None
    assert bought.playerIn.name == "Lamine Yamal"
    assert bought.playerIn.price == 18
    assert bought.counterpart == "Market"
    assert sold.playerOut is not None
    assert sold.playerIn is None
    assert sold.playerOut.name == "Joselu"
    assert sold.playerOut.price == 9
    assert sold.counterpart == "Otro Manager FC"


def test_squads_forward_fill_blank_gameweek_cells(tmp_path: Path):
    """Excel often fills gameweek / teamPoints only on the first player of a block."""
    path = tmp_path / "forward-fill.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    squads = book.create_sheet("Squads")
    squads.append(list(_SQUADS_HEADERS))
    squads.append([8, "GW8", "finished", 35, "Starters First", "GK", "Sevilla", "starter", 2, 6, 10, "", ""])
    squads.append([None, None, None, None, "Carried Player", "DEF", "Sevilla", "squad", 1, None, 8, "", ""])
    # New week with blank number cell but GW9 label — must not stay stuck on 8.
    squads.append([None, "GW9", "finished", 40, "Week Nine", "FWD", "Sevilla", "starter", 5, 7, 9, "", ""])
    transfers = book.create_sheet("Transfers")
    transfers.append(list(_TRANSFERS_HEADERS))
    transfers.append([8, "GW8", "Bought", "New Buy", "Sevilla", "MID", 5, "Market", "", ""])
    transfers.append([None, None, "Sold", "Old Sell", "Sevilla", "MID", 4, "Market", "", ""])
    book.save(path)

    snapshots, batch = load_workbook_payloads(path)
    assert [item.gameweek["number"] for item in snapshots] == [8, 9]
    assert snapshots[0].teamPoints == 35
    assert [pick.player.name for pick in snapshots[0].picks] == ["Starters First", "Carried Player"]
    assert snapshots[1].picks[0].player.name == "Week Nine"
    assert batch is not None
    assert batch.rounds[0].number == 8
    assert len(batch.rounds[0].transfers) == 2


def test_import_excel_can_filter_gameweek(tmp_path: Path):
    path = tmp_path / "weeks.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    squads = book.create_sheet("Squads")
    squads.append(list(_SQUADS_HEADERS))
    squads.append([1, "GW1", "finished", 10, "A", "FWD", "Sevilla", "starter", 4, None, None, "", ""])
    squads.append([2, "GW2", "finished", 20, "B", "MID", "Sevilla", "starter", 6, None, None, "", ""])
    book.save(path)

    snapshots, batch = load_workbook_payloads(path, gameweek=2)
    assert [item.gameweek["number"] for item in snapshots] == [2]
    assert snapshots[0].teamPoints == 20
    assert batch is None


def test_blank_team_name_falls_back_to_manager(tmp_path: Path):
    path = tmp_path / "manager-only.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book, team_name="")
    squads = book.create_sheet("Squads")
    squads.append(list(_SQUADS_HEADERS))
    squads.append([1, "GW1", "finished", 10, "A", "FWD", "Sevilla", "starter", 4, None, None, "", ""])
    book.save(path)

    snapshots, _batch = load_workbook_payloads(path)
    assert snapshots[0].team["name"] == "Locksat"
    assert snapshots[0].team["managerName"] == "Locksat"


def test_injured_column_maps_on_picks(tmp_path: Path):
    path = tmp_path / "injured.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    squads = book.create_sheet("Squads")
    headers = list(_SQUADS_HEADERS) + ["injured"]
    squads.append(headers)
    squads.append([1, "GW1", "finished", 10, "Andrés Martín", "FWD", "Racing Santander", "squad", 0, None, 36, "", "", "injured"])
    squads.append([1, "GW1", "finished", 10, "Iago Aspas", "FWD", "Celta Vigo", "starter", 2, 6.4, 8.5, "", "", "injured"])
    squads.append([1, "GW1", "finished", 10, "Pedri", "MID", "Barcelona", "starter", 8, 7.1, 12, "", "", ""])
    squads.append([1, "GW1", "finished", 10, "Federico Redondo", "MID", "Elche", "starter", 3, None, 4, "", "", "suspended"])
    book.save(path)

    snapshots, _batch = load_workbook_payloads(path)
    by_name = {pick.player.name: pick for pick in snapshots[0].picks}
    assert by_name["Andrés Martín"].injured is True
    assert by_name["Andrés Martín"].suspended is False
    assert by_name["Iago Aspas"].injured is True
    assert by_name["Pedri"].injured is False
    assert by_name["Pedri"].suspended is False
    assert by_name["Federico Redondo"].injured is False
    assert by_name["Federico Redondo"].suspended is True


def _one_squad_row(book: Workbook) -> None:
    squads = book.create_sheet("Squads")
    squads.append(list(_SQUADS_HEADERS))
    squads.append([1, "GW1", "finished", 10, "Pedri", "MID", "Barcelona", "squad", 4, None, 12, "", ""])


def test_blank_season_cell_raises(tmp_path: Path):
    path = tmp_path / "blank-season.xlsx"
    book = Workbook()
    sheet = book.active
    sheet.title = "Competition"
    sheet["A2"] = "teamName"
    sheet["B2"] = "Los Oficiales"
    _one_squad_row(book)
    book.save(path)
    with pytest.raises(ValueError, match="laliga-fantasy: season missing"):
        load_workbook_payloads(path)


def test_short_and_numeric_seasons_are_normalised(tmp_path: Path):
    path = tmp_path / "short-season.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    book["Competition"]["B4"] = "26/27"
    _one_squad_row(book)
    book.save(path)
    snapshots, _batch = load_workbook_payloads(path)
    assert snapshots[0].competition["season"] == "2026/27"

    path = tmp_path / "numeric-season.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    book["Competition"]["B4"] = 2026
    _one_squad_row(book)
    book.save(path)
    snapshots, _batch = load_workbook_payloads(path)
    assert snapshots[0].competition["season"] == "2026"


def test_unrecognised_excel_season_raises(tmp_path: Path):
    path = tmp_path / "bad-season.xlsx"
    book = Workbook()
    book.active.title = "Read me"
    _competition(book)
    book["Competition"]["B4"] = "2026-27"
    _one_squad_row(book)
    book.save(path)
    with pytest.raises(ValueError, match="Unrecognised season label '2026-27' from laliga-fantasy"):
        load_workbook_payloads(path)
