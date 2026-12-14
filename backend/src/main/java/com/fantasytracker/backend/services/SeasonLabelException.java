package com.fantasytracker.backend.services;

/**
 * A stored or incoming season label is not {@code YYYY/YY}, {@code YY/YY}, or {@code YYYY}.
 * Ingest maps this to HTTP 422. The collector is expected to fail before it sends one.
 */
public class SeasonLabelException extends IllegalArgumentException {

	public SeasonLabelException(String message) {
		super(message);
	}
}
