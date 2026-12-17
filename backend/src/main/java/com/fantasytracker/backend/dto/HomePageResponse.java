package com.fantasytracker.backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record HomePageResponse(
		Long defaultCompetitionId,
		String defaultCompetitionSlug,
		List<LeagueBrand> leagueBrands,
		List<PlayerOfTheWeek> playersOfTheWeek,
		List<AllTimeHighestScorer> allTimeHighestScorers,
		List<LeagueStanding> latestWeekStandings,
		List<LeagueStanding> europeTotalStandings,
		List<LeagueStanding> americasTotalStandings) {

	public record LeagueBrand(
			String brandKey,
			String name,
			String logoUrl,
			String logoDarkUrl,
			String primaryColor,
			String secondaryColor) {
	}

	public record PlayerOfTheWeek(
			Long competitionId,
			String competitionName,
			String competitionSlug,
			String logoUrl,
			String primaryColor,
			String secondaryColor,
			int gameweek,
			String gameweekName,
			Long playerId,
			String externalId,
			String name,
			Integer shirtNumber,
			String position,
			String club,
			String playerPortraitUrl,
			String clubCrestUrl,
			BigDecimal points) {
	}

	/** Season leader by captain-effective points for one competition’s tracked team. */
	public record AllTimeHighestScorer(
			Long competitionId,
			String competitionName,
			String competitionSlug,
			String logoUrl,
			String primaryColor,
			String secondaryColor,
			Long playerId,
			String externalId,
			String name,
			Integer shirtNumber,
			String position,
			String club,
			String playerPortraitUrl,
			String clubCrestUrl,
			int gameweeksPlayed,
			BigDecimal totalPoints) {
	}

	public record LeagueStanding(
			int rank,
			Long competitionId,
			String competitionName,
			String competitionSlug,
			String logoUrl,
			String primaryColor,
			String secondaryColor,
			Integer gameweek,
			String gameweekName,
			BigDecimal points,
			boolean finished) {
	}
}
