package com.fantasytracker.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class SeasonRulesTest {

	@Test
	void splitSeasonRunsFromJulyThroughJulyOfTheNextYear() {
		SeasonRules.Span span = SeasonRules.spanOf("2026/27");
		assertEquals(LocalDate.of(2026, 7, 1), span.startInclusive());
		assertEquals(LocalDate.of(2027, 7, 31), span.endInclusive());
		assertTrue(span.contains(LocalDate.of(2026, 7, 1)));
		assertTrue(span.contains(LocalDate.of(2026, 8, 3)));
		assertTrue(span.contains(LocalDate.of(2027, 7, 31)));
		assertFalse(span.contains(LocalDate.of(2026, 6, 30)));
		// July overlaps the next split season, so a stale label is only caught from 1 August.
		assertFalse(span.contains(LocalDate.of(2027, 8, 1)));
	}

	@Test
	void shortSplitLabelUsesTheSameSpanAsTheExpandedYear() {
		assertEquals(SeasonRules.spanOf("2026/27"), SeasonRules.spanOf("26/27"));
		assertEquals(2026, SeasonRules.startYear("26/27").orElseThrow());
	}

	@Test
	void calendarSeasonRunsFromJanuaryThroughJanuaryOfTheNextYear() {
		SeasonRules.Span span = SeasonRules.spanOf("2026");
		assertEquals(LocalDate.of(2026, 1, 1), span.startInclusive());
		assertEquals(LocalDate.of(2027, 1, 31), span.endInclusive());
		assertTrue(span.contains(LocalDate.of(2026, 4, 6)));
		assertTrue(span.contains(LocalDate.of(2026, 12, 20)));
		assertTrue(span.contains(LocalDate.of(2027, 1, 31)));
		assertFalse(span.contains(LocalDate.of(2025, 12, 31)));
		assertFalse(span.contains(LocalDate.of(2027, 2, 1)));
	}

	@Test
	void unparseableLabelHasNoStartYearAndNoSpan() {
		assertTrue(SeasonRules.startYear("2026-27").isEmpty());
		assertTrue(SeasonRules.startYear("season").isEmpty());
		assertTrue(SeasonRules.startYear(null).isEmpty());
		SeasonLabelException ex = assertThrows(SeasonLabelException.class, () -> SeasonRules.spanOf("2026-27"));
		assertTrue(ex.getMessage().contains("2026-27"));
	}

	@Test
	void splitLabelMustBeConsecutiveAndInsideTheYearRange() {
		assertTrue(SeasonRules.startYear("2026/28").isEmpty());
		assertTrue(SeasonRules.startYear("9999/00").isEmpty());
		assertTrue(SeasonRules.startYear("0000").isEmpty());
		assertThrows(SeasonLabelException.class, () -> SeasonRules.spanOf("2026/28"));
		assertThrows(SeasonLabelException.class, () -> SeasonRules.spanOf("9999/00"));
		assertThrows(SeasonLabelException.class, () -> SeasonRules.spanOf("0000"));
	}
}
