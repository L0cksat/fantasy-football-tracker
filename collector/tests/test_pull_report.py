from requests.exceptions import ConnectionError as RequestsConnectionError
from requests.exceptions import HTTPError

from collector.adapters.sofascore import SofaScoreSessionError
from collector.errors import BackendIngestError
from collector.pull_report import execute_pulls, format_pull_summary, isolate_league_pull, pull_exit_code
from collector.seasons import SeasonLabelError


def test_pull_isolation_continues_after_one_league_fails():
    called: list[str] = []

    def ok_premier():
        called.append("premier-league")
        return {"snapshot": {"competition": {"slug": "premier-league"}}}

    def bad_laliga():
        called.append("laliga")
        raise SeasonLabelError(
            "SofaScore laliga: season missing or unreadable in fantasyCompetition.season (missing)."
        )

    def ok_fpl():
        called.append("premier-league-fantasy")
        raise RuntimeError("404 Client Error for url: https://fantasy.premierleague.com/api/entry/4795659/event/1/")

    results = execute_pulls(
        [
            ("premier-league", ok_premier),
            ("laliga", bad_laliga),
            ("premier-league-fantasy", ok_fpl),
        ]
    )

    assert called == ["premier-league", "laliga", "premier-league-fantasy"]
    assert results[0].ok is True
    assert results[1].ok is False
    assert "SofaScore laliga" in (results[1].error or "")
    assert results[2].ok is False
    assert results[2].error == "RuntimeError"
    assert "4795659" not in (results[2].error or "")
    assert pull_exit_code(results) == 1

    summary = format_pull_summary(results)
    assert "Pull summary: 1 ok, 2 failed" in summary
    assert "premier-league: ok" in summary
    assert "laliga: failed -" in summary
    assert "premier-league-fantasy: failed -" in summary
    assert "https://" not in summary


def test_pull_isolation_exits_zero_when_every_league_succeeds():
    results = execute_pulls(
        [
            ("premier-league", lambda: {"snapshot": {}}),
            ("wsl-fantasy", lambda: {"snapshots": []}),
        ]
    )
    assert pull_exit_code(results) == 0
    assert "Pull summary: 2 ok, 0 failed" in format_pull_summary(results)


def test_isolate_league_pull_catches_any_exception():
    def missing_key():
        raise KeyError("season")

    result = isolate_league_pull("bundesliga", missing_key)
    assert result.ok is False
    assert result.competition == "bundesliga"
    assert result.error == "KeyError"
    assert "season" not in (result.error or "")


def test_requests_connection_error_does_not_leak_the_token():
    secret = "abc-secret-token"
    message = (
        "HTTPSConnectionPool(host='www.sofascore.com', port=443): Max retries exceeded "
        f"with url: /api/v1/fantasy/user-competition/12345678?token={secret} (Caused by SSLError)"
    )

    def boom():
        raise RequestsConnectionError(message)

    result = isolate_league_pull("premier-league", boom)
    summary = format_pull_summary([result])
    assert result.error == "ConnectionError"
    assert secret not in (result.error or "")
    assert "12345678" not in (result.error or "")
    assert "with url:" not in (result.error or "")
    assert "premier-league" in summary
    assert secret not in summary
    assert "12345678" not in summary


def test_requests_http_error_reports_status_only():
    response = type("Response", (), {"status_code": 403})()

    def boom():
        raise HTTPError("403 Client Error for url: https://example.test/squad?token=abc-secret-token", response=response)

    result = isolate_league_pull("laliga", boom)
    assert result.error == "HTTPError HTTP 403"
    assert "token" not in (result.error or "")
    assert "laliga" in format_pull_summary([result])


def test_season_error_keeps_hint_and_strips_url_and_token():
    secret = "abc-secret-token"

    def boom():
        raise SeasonLabelError(
            "SofaScore premier-league: season missing or unreadable (missing). "
            f"See https://example.test/user/12345678?token={secret}"
        )

    result = isolate_league_pull("premier-league", boom)
    summary = format_pull_summary([result])
    assert "season missing or unreadable" in (result.error or "")
    assert "SofaScore premier-league" in (result.error or "")
    assert secret not in (result.error or "")
    assert "https://" not in (result.error or "")
    assert "[redacted-url]" in (result.error or "")
    assert "premier-league: failed" in summary
    assert secret not in summary


def test_sofascore_session_error_keeps_refresh_hint():
    def boom():
        raise SofaScoreSessionError(401)

    result = isolate_league_pull("laliga", boom)
    summary = format_pull_summary([result])
    assert "SOFASCORE_SESSION" in (result.error or "")
    assert "HTTP 401" in (result.error or "")
    assert "laliga: failed" in summary


def test_generic_exception_drops_token_and_url():
    secret = "abc-secret-token"

    def boom():
        raise RuntimeError(
            f"failed calling https://example.test/user/12345678?token={secret} with url: /api/secret"
        )

    result = isolate_league_pull("serie-a", boom)
    summary = format_pull_summary([result])
    assert result.error == "RuntimeError"
    assert secret not in (result.error or "")
    assert "12345678" not in (result.error or "")
    assert "https://" not in summary
    assert "with url:" not in summary
    assert "serie-a: failed - RuntimeError" in summary


def test_backend_rejection_message_is_kept():
    def boom():
        raise BackendIngestError(
            "Backend rejected ingest with HTTP 409: Round 1 dates fall outside season 2026/27. "
            "See https://example.test/ingest?token=abc-secret-token"
        )

    result = isolate_league_pull("wsl-fantasy", boom)
    assert "fall outside season 2026/27" in (result.error or "")
    assert "409" in (result.error or "")
    assert "abc-secret-token" not in (result.error or "")
    assert "https://" not in (result.error or "")


def test_isolate_league_pull_does_not_swallow_success_payload():
    result = isolate_league_pull("mls", lambda: {"snapshot": {"season": "2026"}})
    assert result.ok is True
    assert result.payload == {"snapshot": {"season": "2026"}}
    assert result.error is None
