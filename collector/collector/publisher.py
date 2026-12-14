from __future__ import annotations

import os
from typing import Any

import requests

from collector.errors import BackendIngestError
from collector.models import Snapshot, TransfersBatch


class BackendPublisher:
    def __init__(self, base_url: str | None = None, token: str | None = None, timeout: int = 20) -> None:
        self.base_url = (base_url or os.getenv("BACKEND_URL") or "http://localhost:8080").rstrip("/")
        self.token = token if token is not None else os.getenv("INGEST_TOKEN", "")
        self.timeout = timeout

    def publish(self, snapshot: Snapshot) -> dict[str, Any]:
        return self._post("/api/v1/ingest/snapshots", snapshot.to_dict())

    def publish_transfers(self, batch: TransfersBatch) -> dict[str, Any]:
        return self._post("/api/v1/ingest/transfers", batch.to_dict())

    def _post(self, path: str, body: dict[str, Any]) -> dict[str, Any]:
        headers = {"Content-Type": "application/json"}
        if self.token:
            headers["X-Ingest-Token"] = self.token
        response = requests.post(
            f"{self.base_url}{path}",
            json=body,
            headers=headers,
            timeout=self.timeout,
        )
        if not response.ok:
            raise BackendIngestError(
                f"Backend rejected ingest with HTTP {response.status_code}: {_response_detail(response)}"
            )
        return response.json()


def _response_detail(response: requests.Response) -> str:
    """Backend reason without the request URL (URLs can contain user ids)."""
    try:
        body = response.json()
    except ValueError:
        body = None
    if isinstance(body, dict):
        for key in ("message", "detail", "error"):
            value = body.get(key)
            if value:
                return str(value)
    text = (response.text or "").strip()
    if text:
        return text[:500]
    return response.reason or "no details"
