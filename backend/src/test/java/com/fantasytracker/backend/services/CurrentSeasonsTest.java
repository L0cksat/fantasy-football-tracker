package com.fantasytracker.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.fantasytracker.backend.entities.Competition;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

class CurrentSeasonsTest {

	@BeforeEach
	void resetWarnings() {
		CurrentSeasons.resetTieWarnings();
	}

	@Test
	void latestStartYearIsCurrentAndPastSeasonsAreNot() {
		Competition older = competition(1L, "sofascore", "17", "2026/27");
		Competition newer = competition(4L, "sofascore", "17", "2027/28");
		Competition mls = competition(2L, "sofascore", "242", "2026");

		Set<Long> current = CurrentSeasons.currentIds(List.of(older, mls, newer));

		assertEquals(Set.of(4L, 2L), current);
	}

	@Test
	void tieOnStartYearUsesHighestIdAndLogsAWarning() {
		Competition split = competition(8L, "sofascore", "17", "2026/27");
		Competition calendar = competition(14L, "sofascore", "17", "2026");
		Logger logger = (Logger) LoggerFactory.getLogger(CurrentSeasons.class);
		Level previous = logger.getLevel();
		logger.setLevel(Level.WARN);
		ListAppender<ILoggingEvent> appender = new ListAppender<>();
		appender.start();
		logger.addAppender(appender);
		try {
			Set<Long> current = CurrentSeasons.currentIds(List.of(split, calendar));
			assertEquals(Set.of(14L), current);
			CurrentSeasons.currentIds(List.of(split, calendar));
			long warnings = appender.list.stream()
					.filter(event -> event.getLevel() == Level.WARN
							&& event.getFormattedMessage().contains("2026")
							&& event.getFormattedMessage().contains("sofascore/17"))
					.count();
			assertEquals(1, warnings);
		} finally {
			logger.detachAppender(appender);
			logger.setLevel(previous);
		}
	}

	@Test
	void distinctLeaguesDoNotWarn() {
		Logger logger = (Logger) LoggerFactory.getLogger(CurrentSeasons.class);
		Level previous = logger.getLevel();
		logger.setLevel(Level.WARN);
		ListAppender<ILoggingEvent> appender = new ListAppender<>();
		appender.start();
		logger.addAppender(appender);
		try {
			CurrentSeasons.currentIds(List.of(
					competition(1L, "sofascore", "17", "2026/27"),
					competition(2L, "sofascore", "8", "2026/27")));
			assertTrue(appender.list.isEmpty());
		} finally {
			logger.detachAppender(appender);
			logger.setLevel(previous);
		}
	}

	private static Competition competition(long id, String source, String externalId, String season) {
		Competition competition = new Competition();
		competition.setId(id);
		competition.setSource(source);
		competition.setExternalId(externalId);
		competition.setSeason(season);
		competition.setName(externalId);
		competition.setSlug(externalId);
		return competition;
	}
}
