package com.fantasytracker.backend.services;

import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Season spans used by ingest and by the "current season" flag.
 *
 * <p>Split label {@code YYYY/YY} (and {@code YY/YY}) runs from
 * {@value #SPLIT_SEASON_START_DAY} {@link #SPLIT_SEASON_START_MONTH July} of {@code YYYY}
 * through {@value #SPLIT_SEASON_END_DAY} {@link #SPLIT_SEASON_END_MONTH July} of {@code YYYY+1}.
 * Consecutive split seasons overlap in July, so a stale split label is only caught once a
 * round date is on or after 1 August of the next year.
 *
 * <p>Calendar label {@code YYYY} (MLS, Brasileirão) runs from
 * {@value #CALENDAR_SEASON_START_DAY} January {@code YYYY} through
 * {@value #CALENDAR_SEASON_END_DAY} January {@code YYYY+1}. A stale calendar label is caught
 * from 1 February of the next year. The January overlap between consecutive calendar seasons
 * is acceptable because the season label still separates the rows.
 */
public final class SeasonRules {

	public static final int SPLIT_SEASON_START_MONTH = 7;
	public static final int SPLIT_SEASON_START_DAY = 1;
	public static final int SPLIT_SEASON_END_MONTH = 7;
	public static final int SPLIT_SEASON_END_DAY = 31;

	public static final int CALENDAR_SEASON_START_MONTH = 1;
	public static final int CALENDAR_SEASON_START_DAY = 1;
	public static final int CALENDAR_SEASON_END_MONTH = 1;
	public static final int CALENDAR_SEASON_END_DAY = 31;

	private static final int SHORT_LABEL_CENTURY = 2000;

	private static final Pattern SPLIT_SEASON = Pattern.compile("^(\\d{4})/(\\d{2})$");
	private static final Pattern SHORT_SPLIT_SEASON = Pattern.compile("^(\\d{2})/(\\d{2})$");
	private static final Pattern CALENDAR_SEASON = Pattern.compile("^(\\d{4})$");

	private SeasonRules() {
	}

	public record Span(LocalDate startInclusive, LocalDate endInclusive) {
		public boolean contains(LocalDate date) {
			return !date.isBefore(startInclusive) && !date.isAfter(endInclusive);
		}
	}

	public static Optional<Integer> startYear(String label) {
		Parsed parsed = parse(label);
		if (parsed == null) {
			return Optional.empty();
		}
		return Optional.of(parsed.startYear());
	}

	public static Span spanOf(String label) {
		Parsed parsed = parse(label);
		if (parsed == null) {
			throw new SeasonLabelException(
					"Unrecognised season label '" + label + "'; expected YYYY/YY or YYYY.");
		}
		if (parsed.calendarYear()) {
			return new Span(
					LocalDate.of(parsed.startYear(), CALENDAR_SEASON_START_MONTH, CALENDAR_SEASON_START_DAY),
					LocalDate.of(parsed.startYear() + 1, CALENDAR_SEASON_END_MONTH, CALENDAR_SEASON_END_DAY));
		}
		return new Span(
				LocalDate.of(parsed.startYear(), SPLIT_SEASON_START_MONTH, SPLIT_SEASON_START_DAY),
				LocalDate.of(parsed.startYear() + 1, SPLIT_SEASON_END_MONTH, SPLIT_SEASON_END_DAY));
	}

	private static Parsed parse(String label) {
		if (label == null) {
			return null;
		}
		String text = label.trim();
		Matcher split = SPLIT_SEASON.matcher(text);
		if (split.matches()) {
			return new Parsed(Integer.parseInt(split.group(1)), false);
		}
		Matcher shortSplit = SHORT_SPLIT_SEASON.matcher(text);
		if (shortSplit.matches()) {
			return new Parsed(SHORT_LABEL_CENTURY + Integer.parseInt(shortSplit.group(1)), false);
		}
		Matcher calendar = CALENDAR_SEASON.matcher(text);
		if (calendar.matches()) {
			return new Parsed(Integer.parseInt(calendar.group(1)), true);
		}
		return null;
	}

	private record Parsed(int startYear, boolean calendarYear) {
	}
}
