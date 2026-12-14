"""Errors raised by the collector itself.

Their text is safe to put in the pull summary after URLs and tokens are stripped.
Third-party exceptions are not subclasses of this type.
"""


class CollectorError(Exception):
    """Base class for collector failures whose message may be logged."""


class BackendIngestError(CollectorError):
    """The tracker API rejected an ingest. The body message is ours."""
