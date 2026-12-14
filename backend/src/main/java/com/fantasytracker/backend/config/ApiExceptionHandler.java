package com.fantasytracker.backend.config;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * Writes the status reason into the JSON body. Ingest 409/422 messages have to be visible
 * to the collector; the servlet error page is not what MockMvc or every client reads.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Map<String, Object>> handle(ResponseStatusException exception) {
		String message = exception.getReason();
		if (message == null || message.isBlank()) {
			message = exception.getStatusCode().toString();
		}
		return ResponseEntity.status(exception.getStatusCode()).body(Map.of(
				"status", exception.getStatusCode().value(),
				"message", message));
	}
}
