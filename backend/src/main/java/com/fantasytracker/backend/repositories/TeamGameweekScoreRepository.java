package com.fantasytracker.backend.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.fantasytracker.backend.entities.TeamGameweekScore;

public interface TeamGameweekScoreRepository extends JpaRepository<TeamGameweekScore, Long> {

	Optional<TeamGameweekScore> findByFantasyTeam_IdAndGameweek_Id(Long fantasyTeamId, Long gameweekId);

	List<TeamGameweekScore> findByFantasyTeam_IdOrderByGameweek_NumberAsc(Long fantasyTeamId);

	@Query("select distinct s.fantasyTeam.competition.id from TeamGameweekScore s where s.points > 0")
	List<Long> findCompetitionIdsWithPositivePoints();
}
