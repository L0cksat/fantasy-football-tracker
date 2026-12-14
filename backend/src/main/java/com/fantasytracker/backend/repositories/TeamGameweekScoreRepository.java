package com.fantasytracker.backend.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.fantasytracker.backend.entities.TeamGameweekScore;

public interface TeamGameweekScoreRepository extends JpaRepository<TeamGameweekScore, Long> {

	Optional<TeamGameweekScore> findByFantasyTeam_IdAndGameweek_Id(Long fantasyTeamId, Long gameweekId);

	List<TeamGameweekScore> findByFantasyTeam_IdOrderByGameweek_NumberAsc(Long fantasyTeamId);

	/**
	 * A scored round is {@code live} or {@code finished} and has points above zero.
	 * An {@code upcoming} week does not count, even when it already has points.
	 */
	@Query("""
			select distinct s.fantasyTeam.competition.id from TeamGameweekScore s
			where s.points > 0 and lower(s.gameweek.status) in ('live', 'finished')
			""")
	List<Long> findCompetitionIdsWithScoredRound();
}
