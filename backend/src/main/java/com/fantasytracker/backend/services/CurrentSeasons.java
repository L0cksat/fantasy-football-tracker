package com.fantasytracker.backend.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fantasytracker.backend.entities.Competition;

/**
 * One current row per league ({@code source} + {@code externalId}): the season whose label
 * starts in the latest year. {@code 2026} and {@code 2026/27} both start in 2026. A tie uses
 * the highest id and is logged, because two labels for the same start year usually mean a
 * variant that should not have been stored.
 */
public final class CurrentSeasons {

	private static final Logger log = LoggerFactory.getLogger(CurrentSeasons.class);
	private static final int UNPARSEABLE_START_YEAR = Integer.MIN_VALUE;
	/** One warning per league, not one per /competitions or /home request. */
	private static final Set<String> warnedLeagueKeys = ConcurrentHashMap.newKeySet();

	private CurrentSeasons() {
	}

	public static Set<Long> currentIds(List<Competition> competitions) {
		Map<String, List<Competition>> byLeague = new LinkedHashMap<>();
		for (Competition competition : competitions) {
			byLeague.computeIfAbsent(leagueKey(competition), ignored -> new ArrayList<>()).add(competition);
		}
		Set<Long> current = new HashSet<>();
		for (List<Competition> group : byLeague.values()) {
			current.add(selectCurrent(group).getId());
		}
		return current;
	}

	static Competition selectCurrent(List<Competition> group) {
		int bestYear = UNPARSEABLE_START_YEAR;
		List<Competition> tied = new ArrayList<>();
		for (Competition competition : group) {
			int year = SeasonRules.startYear(competition.getSeason()).orElse(UNPARSEABLE_START_YEAR);
			if (tied.isEmpty() || year > bestYear) {
				bestYear = year;
				tied.clear();
				tied.add(competition);
			} else if (year == bestYear) {
				tied.add(competition);
			}
		}
		if (tied.size() > 1) {
			Competition sample = tied.get(0);
			if (warnedLeagueKeys.add(leagueKey(sample))) {
				if (bestYear == UNPARSEABLE_START_YEAR) {
					log.warn(
							"Season labels for {}/{} could not be parsed; using the highest id",
							sample.getSource(),
							sample.getExternalId());
				} else {
					log.warn(
							"Season start year {} is tied for {}/{}; using the highest id",
							bestYear,
							sample.getSource(),
							sample.getExternalId());
				}
			}
		}
		return tied.stream().max(Comparator.comparing(Competition::getId)).orElseThrow();
	}

	static void resetTieWarnings() {
		warnedLeagueKeys.clear();
	}

	private static String leagueKey(Competition competition) {
		return competition.getSource() + "\n" + competition.getExternalId();
	}
}
