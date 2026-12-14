package com.fantasytracker.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:testdb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
class ApiSliceTest {

	@Autowired
	private MockMvc mockMvc;

	@BeforeEach
	void ingestSeedWeeks() throws Exception {
		ingest("seed/pl-gw1.json");
		ingest("seed/pl-gw2.json");
	}

	@Test
	void competitionsTeamCompareAndTotals() throws Exception {
		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("Premier League"))
				.andExpect(jsonPath("$[0].teamName").value("Sofa Saints"))
				.andExpect(jsonPath("$[0].primaryColor").value("#3c1c5a"))
				.andExpect(jsonPath("$[0].secondaryColor").value("#f80158"))
				.andExpect(jsonPath("$[0].logoDarkUrl")
						.value("https://img.sofascore.com/api/v1/unique-tournament/17/image/dark"))
				.andExpect(jsonPath("$[0].gameweeks[0]").value(1))
				.andExpect(jsonPath("$[0].gameweeks[1]").value(2));

		mockMvc.perform(get("/api/v1/competitions/1/team").param("gameweek", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.competition.logoUrl")
						.value("https://img.sofascore.com/api/v1/unique-tournament/17/image"))
				.andExpect(jsonPath("$.competition.logoDarkUrl")
						.value("https://img.sofascore.com/api/v1/unique-tournament/17/image/dark"))
				.andExpect(jsonPath("$.competition.flagUrl")
						.value("https://img.sofascore.com/api/v1/category/1/image"))
				.andExpect(jsonPath("$.competition.countryName").value("England"))
				.andExpect(jsonPath("$.competition.primaryColor").value("#3c1c5a"))
				.andExpect(jsonPath("$.competition.secondaryColor").value("#f80158"))
				.andExpect(jsonPath("$.teamPoints").value(71.0))
				.andExpect(jsonPath("$.picks.length()").value(15))
				.andExpect(jsonPath("$.tripleCaptain").value(false))
				.andExpect(jsonPath("$.picks[?(@.captain==true)].name").value(org.hamcrest.Matchers.hasItem("Mohamed Salah")))
				.andExpect(jsonPath("$.picks[?(@.captain==true)].points").value(org.hamcrest.Matchers.hasItem(28.0)))
				.andExpect(jsonPath("$.picks[?(@.captain==true)].basePoints").value(org.hamcrest.Matchers.hasItem(14.0)))
				.andExpect(jsonPath("$.picks[?(@.name=='Mohamed Salah')].clubCrestUrl")
						.value(org.hamcrest.Matchers.hasItem("https://img.sofascore.com/api/v1/team/44/image")));

		mockMvc.perform(get("/api/v1/competitions/1/gameweeks/2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.gameweek.number").value(2))
				.andExpect(jsonPath("$.teamPoints").value(83.0))
				.andExpect(jsonPath("$.transfers.length()").value(0));

		mockMvc.perform(get("/api/v1/competitions/1/compare").param("from", "1").param("to", "2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.teamFromPoints").value(71.0))
				.andExpect(jsonPath("$.teamToPoints").value(83.0))
				.andExpect(jsonPath("$.teamDelta").value(12.0))
				.andExpect(jsonPath("$.players[?(@.name=='Erling Haaland')].delta").value(org.hamcrest.Matchers.hasItem(11.0)));

		mockMvc.perform(get("/api/v1/competitions/1/totals"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalPoints").value(154.0))
				.andExpect(jsonPath("$.gameweeks.length()").value(2));
	}

	@Test
	void ingestReplacesPreviousSquadForTheSameGameweek() throws Exception {
		String replacement = """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "17",
				    "name": "Premier League",
				    "season": "2026/27",
				    "slug": "premier-league"
				  },
				  "gameweek": { "number": 1, "name": "GW1", "status": "finished" },
				  "team": { "name": "The Inbetweeners FC", "managerName": "Locksat" },
				  "teamPoints": 12,
				  "picks": [
				    {
				      "player": { "externalId": "975079", "name": "Joao Pedro", "position": "FWD", "club": "Chelsea" },
				      "role": "starter",
				      "captain": true,
				      "viceCaptain": false,
				      "points": 12,
				      "rating": 7.5,
				      "breakdown": {}
				    }
				  ]
				}
				""";
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(replacement))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/competitions/1/team").param("gameweek", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.team.name").value("The Inbetweeners FC"))
				.andExpect(jsonPath("$.picks.length()").value(1))
				.andExpect(jsonPath("$.picks[0].name").value("Joao Pedro"))
				.andExpect(jsonPath("$.picks[0].externalId").value("975079"))
				.andExpect(jsonPath("$.picks[0].points").value(24.0))
				.andExpect(jsonPath("$.picks[0].captainMultiplier").value(2))
				.andExpect(jsonPath("$.picks[0].playerPortraitUrl")
						.value("https://img.sofascore.com/api/v1/player/975079/image"));
	}

	@Test
	void tripleCaptainTriplesDisplayedCaptainPoints() throws Exception {
		String triple = """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "17",
				    "name": "Premier League",
				    "season": "2026/27",
				    "slug": "premier-league"
				  },
				  "gameweek": { "number": 1, "name": "GW1", "status": "finished" },
				  "team": { "name": "The Inbetweeners FC", "managerName": "Locksat" },
				  "teamPoints": 15,
				  "tripleCaptain": true,
				  "picks": [
				    {
				      "player": { "externalId": "975079", "name": "Joao Pedro", "position": "FWD", "club": "Chelsea" },
				      "role": "starter",
				      "captain": true,
				      "viceCaptain": false,
				      "points": 5,
				      "rating": 7.5,
				      "breakdown": {}
				    }
				  ]
				}
				""";
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(triple))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/competitions/1/team").param("gameweek", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tripleCaptain").value(true))
				.andExpect(jsonPath("$.teamPoints").value(15.0))
				.andExpect(jsonPath("$.picks[0].basePoints").value(5.0))
				.andExpect(jsonPath("$.picks[0].points").value(15.0))
				.andExpect(jsonPath("$.picks[0].captainMultiplier").value(3));
	}

	@Test
	void teamViewShowsTransfersWhenSquadChanges() throws Exception {
		String week1 = """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "17-transfers",
				    "name": "Premier League Transfers",
				    "season": "2026/27",
				    "slug": "premier-league-transfers"
				  },
				  "gameweek": { "number": 1, "name": "GW1", "status": "finished" },
				  "team": { "name": "Transfer FC", "managerName": "Locksat" },
				  "teamPoints": 10,
				  "picks": [
				    {
				      "player": { "externalId": "100", "name": "Kaoru Mitoma", "position": "MID", "club": "Brighton" },
				      "role": "starter",
				      "captain": false,
				      "viceCaptain": false,
				      "points": 5,
				      "price": 5.0,
				      "rating": 7.0,
				      "breakdown": {}
				    },
				    {
				      "player": { "externalId": "101", "name": "Cole Palmer", "position": "MID", "club": "Chelsea" },
				      "role": "starter",
				      "captain": true,
				      "viceCaptain": false,
				      "points": 8,
				      "price": 8.0,
				      "rating": 7.5,
				      "breakdown": {}
				    }
				  ]
				}
				""";
		String week2 = """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "17-transfers",
				    "name": "Premier League Transfers",
				    "season": "2026/27",
				    "slug": "premier-league-transfers"
				  },
				  "gameweek": { "number": 2, "name": "GW2", "status": "finished" },
				  "team": { "name": "Transfer FC", "managerName": "Locksat" },
				  "teamPoints": 12,
				  "transferPenalty": 5,
				  "picks": [
				    {
				      "player": { "externalId": "102", "name": "Marcelino Nunez", "position": "MID", "club": "Ipswich Town" },
				      "role": "starter",
				      "captain": false,
				      "viceCaptain": false,
				      "points": 4,
				      "price": 4.0,
				      "rating": 6.8,
				      "breakdown": {}
				    },
				    {
				      "player": { "externalId": "101", "name": "Cole Palmer", "position": "MID", "club": "Chelsea" },
				      "role": "starter",
				      "captain": true,
				      "viceCaptain": false,
				      "points": 8,
				      "price": 8.1,
				      "rating": 7.6,
				      "breakdown": {}
				    }
				  ]
				}
				""";
		String created = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(week1))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(week2))
				.andExpect(status().isCreated());

		int competitionId = new com.fasterxml.jackson.databind.ObjectMapper().readTree(created).get("competitionId").asInt();
		mockMvc.perform(get("/api/v1/competitions/" + competitionId + "/team").param("gameweek", "2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.transferPenalty").value(5.0))
				.andExpect(jsonPath("$.transfers.length()").value(2))
				.andExpect(jsonPath("$.transfers[?(@.direction=='in')].name").value(org.hamcrest.Matchers.hasItem("Marcelino Nunez")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='in')].price").value(org.hamcrest.Matchers.hasItem(4.0)))
				.andExpect(jsonPath("$.transfers[?(@.direction=='out')].name").value(org.hamcrest.Matchers.hasItem("Kaoru Mitoma")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='out')].price").value(org.hamcrest.Matchers.hasItem(5.0)));

		String official = """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "17-transfers",
				    "name": "Premier League Transfers",
				    "season": "2026/27",
				    "slug": "premier-league-transfers"
				  },
				  "team": { "name": "Transfer FC", "managerName": "Locksat" },
				  "rounds": [
				    {
				      "number": 1,
				      "name": "Round 1",
				      "transferPenalty": 0,
				      "transfers": [
				        {
				          "playerIn": { "externalId": "979128", "name": "Rayan Cherki", "position": "MID", "club": "Manchester City", "clubExternalId": "17" },
				          "playerOut": { "externalId": "827606", "name": "Rodri", "position": "MID", "club": "Manchester City", "clubExternalId": "17" },
				          "priceIn": 8.5,
				          "priceOut": 6.5
				        }
				      ]
				    }
				  ]
				}
				""";
		mockMvc.perform(post("/api/v1/ingest/transfers")
						.contentType(MediaType.APPLICATION_JSON)
						.content(official))
				.andExpect(status().isCreated());
		mockMvc.perform(get("/api/v1/competitions/" + competitionId + "/team").param("gameweek", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.transfers.length()").value(2))
				.andExpect(jsonPath("$.transfers[0].direction").value("in"))
				.andExpect(jsonPath("$.transfers[0].name").value("Rayan Cherki"))
				.andExpect(jsonPath("$.transfers[0].price").value(8.5))
				.andExpect(jsonPath("$.transfers[1].direction").value("out"))
				.andExpect(jsonPath("$.transfers[1].name").value("Rodri"))
				.andExpect(jsonPath("$.transfers[1].price").value(6.5));
	}

	@Test
	void officialLaLigaTransfersCanBeUnpairedBuysAndSells() throws Exception {
		String snapshot = """
				{
				  "competition": {
				    "source": "laliga-fantasy",
				    "externalId": "oficial",
				    "name": "LaLiga Fantasy",
				    "season": "2026/27",
				    "slug": "laliga-fantasy-oficial"
				  },
				  "gameweek": { "number": 2, "name": "GW2", "status": "finished" },
				  "team": { "name": "Los Oficiales", "managerName": "Locksat" },
				  "picks": [
				    {
				      "player": { "externalId": "823944", "name": "Kylian Mbappé", "position": "FWD", "club": "Real Madrid", "clubExternalId": "2829" },
				      "role": "starter",
				      "captain": false,
				      "viceCaptain": false,
				      "points": 10,
				      "price": 20
				    },
				    {
				      "player": { "externalId": "pedri-barcelona", "name": "Pedri", "position": "MID", "club": "Barcelona" },
				      "role": "squad",
				      "captain": false,
				      "viceCaptain": false,
				      "points": 0,
				      "price": 12,
				      "injured": true,
				      "suspended": false
				    }
				  ],
				  "teamPoints": 64
				}
				""";
		String created = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(snapshot))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		int competitionId = new com.fasterxml.jackson.databind.ObjectMapper().readTree(created).get("competitionId").asInt();

		String deals = """
				{
				  "competition": {
				    "source": "laliga-fantasy",
				    "externalId": "oficial",
				    "name": "LaLiga Fantasy",
				    "season": "2026/27",
				    "slug": "laliga-fantasy-oficial"
				  },
				  "team": { "name": "Los Oficiales", "managerName": "Locksat" },
				  "rounds": [
				    {
				      "number": 2,
				      "name": "GW2",
				      "transfers": [
				        {
				          "playerIn": { "externalId": "1399376", "name": "Lamine Yamal", "position": "FWD", "club": "Barcelona", "clubExternalId": "2817" },
				          "priceIn": 18.0,
				          "counterpart": "Market"
				        },
				        {
				          "playerOut": { "externalId": "joselu-real-madrid", "name": "Joselu", "position": "FWD", "club": "Real Madrid", "clubExternalId": "2829" },
				          "priceOut": 9.0,
				          "counterpart": "Otro Manager FC"
				        }
				      ]
				    }
				  ]
				}
				""";
		mockMvc.perform(post("/api/v1/ingest/transfers")
						.contentType(MediaType.APPLICATION_JSON)
						.content(deals))
				.andExpect(status().isCreated());
		mockMvc.perform(get("/api/v1/competitions/" + competitionId + "/team").param("gameweek", "2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.picks[?(@.role=='squad')].name").value(org.hamcrest.Matchers.hasItem("Pedri")))
				.andExpect(jsonPath("$.picks[?(@.name=='Pedri')].injured").value(org.hamcrest.Matchers.hasItem(true)))
				.andExpect(jsonPath("$.picks[?(@.name=='Pedri')].suspended").value(org.hamcrest.Matchers.hasItem(false)))
				.andExpect(jsonPath("$.transfers.length()").value(2))
				.andExpect(jsonPath("$.transfers[?(@.direction=='in')].name").value(org.hamcrest.Matchers.hasItem("Lamine Yamal")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='in')].counterpart").value(org.hamcrest.Matchers.hasItem("Market")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='in')].channel").value(org.hamcrest.Matchers.hasItem("market")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='out')].name").value(org.hamcrest.Matchers.hasItem("Joselu")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='out')].counterpart").value(org.hamcrest.Matchers.hasItem("Otro Manager FC")))
				.andExpect(jsonPath("$.transfers[?(@.direction=='out')].channel").value(org.hamcrest.Matchers.hasItem("release-clause")))
				.andExpect(jsonPath("$.transferMarket.week.soldToMarket.count").value(0))
				.andExpect(jsonPath("$.transferMarket.week.soldReleaseClause.count").value(1))
				.andExpect(jsonPath("$.transferMarket.week.soldReleaseClause.total").value(9.0))
				.andExpect(jsonPath("$.transferMarket.week.boughtFromMarket.count").value(1))
				.andExpect(jsonPath("$.transferMarket.week.boughtFromMarket.total").value(18.0))
				.andExpect(jsonPath("$.transferMarket.week.boughtReleaseClause.count").value(0))
				.andExpect(jsonPath("$.transferMarket.week.soldTo[0].name").value("Otro Manager FC"))
				.andExpect(jsonPath("$.transferMarket.week.soldTo[0].total").value(9.0))
				.andExpect(jsonPath("$.transferMarket.mostExpensivePurchase.name").value("Lamine Yamal"))
				.andExpect(jsonPath("$.transferMarket.mostExpensivePurchase.price").value(18.0))
				.andExpect(jsonPath("$.transferMarket.highestSale.name").value("Joselu"))
				.andExpect(jsonPath("$.transferMarket.highestSale.price").value(9.0))
				.andExpect(jsonPath("$.longestServingPlayer.name").value("Kylian Mbappé"))
				.andExpect(jsonPath("$.longestServingPlayer.gameweeksStarted").value(1))
				.andExpect(jsonPath("$.longestServingPlayer.totalPoints").value(10.0))
				.andExpect(jsonPath("$.allTimeHighestScorer.name").value("Kylian Mbappé"))
				.andExpect(jsonPath("$.allTimeHighestScorer.totalPoints").value(10.0))
				.andExpect(jsonPath("$.seasonPlayerTotals[0].name").value("Kylian Mbappé"));
	}

	@Test
	void officialFplUsesPremierLeagueBrandingAndClubBadges() throws Exception {
		String snapshot = """
				{
				  "competition": {
				    "source": "fpl",
				    "externalId": "4795659",
				    "name": "Premier League Fantasy",
				    "season": "2026/27",
				    "slug": "premier-league-fantasy"
				  },
				  "gameweek": { "number": 1, "name": "Gameweek 1", "status": "finished" },
				  "team": { "name": "The Inbetweeners FC", "managerName": "Nicky Jones" },
				  "picks": [
				    {
				      "player": { "externalId": "975079", "name": "João Pedro", "position": "FWD", "club": "Chelsea", "clubExternalId": "8" },
				      "role": "starter",
				      "captain": true,
				      "viceCaptain": false,
				      "points": 11
				    }
				  ],
				  "teamPoints": 65,
				  "tripleCaptain": false
				}
				""";
		String created = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(snapshot))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		int competitionId = new com.fasterxml.jackson.databind.ObjectMapper().readTree(created).get("competitionId").asInt();
		mockMvc.perform(get("/api/v1/competitions/" + competitionId + "/gameweeks/1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.competition.name").value("Premier League Fantasy"))
				.andExpect(jsonPath("$.competition.primaryColor").value("#3c1c5a"))
				.andExpect(jsonPath("$.competition.logoUrl")
						.value("https://img.sofascore.com/api/v1/unique-tournament/17/image"))
				.andExpect(jsonPath("$.teamPoints").value(65.0))
				.andExpect(jsonPath("$.picks[0].points").value(22.0))
				.andExpect(jsonPath("$.picks[0].playerPortraitUrl")
						.value("https://img.sofascore.com/api/v1/player/975079/image"))
				.andExpect(jsonPath("$.picks[0].clubCrestUrl")
						.value("https://resources.premierleague.com/premierleague/badges/70/t8.png"));
	}

	@Test
	void officialWslUsesSofaScoreBrandingAndCrests() throws Exception {
		String snapshot = """
				{
				  "competition": {
				    "source": "wsl",
				    "externalId": "5b182499-9aa0-4e9b-8557-b4d37a4fd1eb",
				    "name": "WSL Fantasy",
				    "season": "2026/27",
				    "slug": "wsl-fantasy"
				  },
				  "gameweek": { "number": 1, "name": "Gameweek 1", "status": "finished" },
				  "team": { "name": "The Inbetweeners FC", "managerName": "Jack Sparrownx" },
				  "picks": [
				    {
				      "player": { "externalId": "222", "name": "Alexia Putellas", "position": "MID", "club": "London City Lionesses", "clubExternalId": "9002" },
				      "role": "starter",
				      "captain": true,
				      "viceCaptain": false,
				      "points": 2
				    }
				  ],
				  "teamPoints": 4,
				  "tripleCaptain": false
				}
				""";
		String created = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(snapshot))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		int competitionId = new com.fasterxml.jackson.databind.ObjectMapper().readTree(created).get("competitionId").asInt();
		mockMvc.perform(get("/api/v1/competitions/" + competitionId + "/gameweeks/1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.competition.name").value("WSL Fantasy"))
				.andExpect(jsonPath("$.competition.primaryColor").value("#06121e"))
				.andExpect(jsonPath("$.competition.secondaryColor").value("#00c2cb"))
				.andExpect(jsonPath("$.competition.logoUrl")
						.value("https://img.sofascore.com/api/v1/unique-tournament/1044/image"))
				.andExpect(jsonPath("$.teamPoints").value(4.0))
				.andExpect(jsonPath("$.picks[0].points").value(4.0))
				.andExpect(jsonPath("$.picks[0].playerPortraitUrl")
						.value("https://img.sofascore.com/api/v1/player/222/image"))
				.andExpect(jsonPath("$.picks[0].clubCrestUrl")
						.value("https://img.sofascore.com/api/v1/team/9002/image"));
	}

	@Test
	void roundInsideSeasonSpanIsAccepted() throws Exception {
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-split", "2026/27", "span-split", 1,
								"2026-08-14", "2026-08-17", "Split Span FC")))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-calendar", "2026", "span-calendar", 1,
								"2026-04-06", "2026-12-20", "Calendar Span FC")))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-calendar", "2026", "span-calendar", 2,
								"2027-01-15", "2027-01-31", "Calendar Span FC")))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-null-dates", "2026/27", "span-null-dates", 1,
								null, null, "No Dates FC")))
				.andExpect(status().isCreated());
	}

	@Test
	void roundOutsideSeasonSpanIsConflict() throws Exception {
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-stale", "2026/27", "span-stale", 1,
								"2026-08-10", "2026-08-12", "Stale Label FC")))
				.andExpect(status().isCreated());

		MvcResult rejected = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-stale", "2026/27", "span-stale", 2,
								"2027-08-14", "2027-08-17", "Stale Label FC")))
				.andExpect(status().isConflict())
				.andReturn();
		String body = rejected.getResponse().getContentAsString();
		assertTrue(body.contains("fall outside season 2026/27"));
		assertTrue(body.contains("2026-07-01..2027-07-31"));
		assertTrue(body.contains("Season label may be stale."));

		JsonNode rows = new ObjectMapper().readTree(mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString());
		boolean found = false;
		for (JsonNode row : rows) {
			if ("span-stale".equals(row.path("externalId").asText())) {
				found = true;
				assertEquals(1, row.path("gameweeks").size());
			}
		}
		assertTrue(found);
	}

	@Test
	void unparseableSeasonLabelIsUnprocessable() throws Exception {
		int before = competitionCount();
		MvcResult rejected = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"bad-label", "2026-27", "bad-label", 1,
								"2026-08-14", "2026-08-17", "Bad Label FC")))
				.andExpect(status().isUnprocessableEntity())
				.andReturn();
		assertTrue(rejected.getResponse().getContentAsString().contains("Unrecognised season label '2026-27'"));
		assertEquals(before, competitionCount());
		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(jsonPath("$[?(@.externalId=='bad-label')]").isEmpty());
	}

	@Test
	void transfersWithoutCompetitionRowAreConflict() throws Exception {
		int before = competitionCount();
		String transfers = """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "ghost-season",
				    "name": "Ghost",
				    "season": "2027/28",
				    "slug": "ghost-season"
				  },
				  "team": { "name": "Ghost FC", "managerName": "Locksat" },
				  "rounds": [
				    {
				      "number": 1,
				      "name": "GW1",
				      "transfers": [
				        {
				          "playerIn": { "externalId": "1", "name": "New Player", "position": "MID", "club": "Test" }
				        }
				      ]
				    }
				  ]
				}
				""";
		MvcResult rejected = mockMvc.perform(post("/api/v1/ingest/transfers")
						.contentType(MediaType.APPLICATION_JSON)
						.content(transfers))
				.andExpect(status().isConflict())
				.andReturn();
		assertTrue(rejected.getResponse().getContentAsString().contains("Ingest the squad snapshot first"));
		assertEquals(before, competitionCount());
		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(jsonPath("$[?(@.externalId=='ghost-season')]").isEmpty());
	}

	@Test
	void rejectedSnapshotRollsBackExistingRows() throws Exception {
		JsonNode competitionBefore = competitionRow(1L);
		String teamBefore = mockMvc.perform(get("/api/v1/competitions/1/team").param("gameweek", "1"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String totalsBefore = mockMvc.perform(get("/api/v1/competitions/1/totals"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		int countBefore = competitionCount();

		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"17", "2026/27", "premier-league", 1,
								"2027-08-14", "2027-08-17", "Should Not Stick")))
				.andExpect(status().isConflict());

		String teamAfter = mockMvc.perform(get("/api/v1/competitions/1/team").param("gameweek", "1"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String totalsAfter = mockMvc.perform(get("/api/v1/competitions/1/totals"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertEquals(teamBefore, teamAfter);
		assertEquals(totalsBefore, totalsAfter);
		assertEquals(countBefore, competitionCount());
		JsonNode competitionAfter = competitionRow(1L);
		assertEquals(competitionBefore.path("name").asText(), competitionAfter.path("name").asText());
		assertEquals(competitionBefore.path("slug").asText(), competitionAfter.path("slug").asText());
		assertEquals("Premier League", competitionAfter.path("name").asText());
		assertEquals("premier-league", competitionAfter.path("slug").asText());
	}

	@Test
	void julyThirtyFirstIsAcceptedAndAugustFirstIsConflict() throws Exception {
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-boundary", "2026/27", "span-boundary", 1,
								"2027-07-31", "2027-07-31", "Boundary FC")))
				.andExpect(status().isCreated());

		MvcResult rejected = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"span-boundary", "2026/27", "span-boundary", 2,
								"2027-08-01", "2027-08-01", "Boundary FC")))
				.andExpect(status().isConflict())
				.andReturn();
		String body = rejected.getResponse().getContentAsString();
		assertTrue(body.contains("2027-08-01"));
		assertTrue(body.contains("fall outside season 2026/27"));
		assertTrue(body.contains("2027-07-31"));
	}

	@Test
	void badLabelWithNullDatesIsUnprocessable() throws Exception {
		int before = competitionCount();
		MvcResult rejected = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"bad-null-dates", "2026-27", "bad-null-dates", 1,
								null, null, "Bad Null FC")))
				.andExpect(status().isUnprocessableEntity())
				.andReturn();
		assertTrue(rejected.getResponse().getContentAsString().contains("Unrecognised season label '2026-27'"));
		assertEquals(before, competitionCount());
		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(jsonPath("$[?(@.externalId=='bad-null-dates')]").isEmpty());
	}

	@Test
	void missingCompetitionErrorBodyIsStatusAndMessage() throws Exception {
		MvcResult result = mockMvc.perform(get("/api/v1/competitions/999999/team"))
				.andExpect(status().isNotFound())
				.andReturn();
		JsonNode body = new ObjectMapper().readTree(result.getResponse().getContentAsString());
		assertEquals(404, body.path("status").asInt());
		assertTrue(body.path("message").asText().contains("Competition not found"));
	}

	@Test
	void currentSeasonFlagDrivesHomeListsAndDefault() throws Exception {
		long previousId = competitionId("sofascore", "17", "2026/27");
		String created = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"17", "2027/28", "premier-league", 1,
								"2027-08-14", "2027-08-17", "Next Season FC")))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long currentId = new ObjectMapper().readTree(created).get("competitionId").asLong();

		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(jsonPath("$[?(@.id==" + previousId + ")].current")
						.value(org.hamcrest.Matchers.hasItem(false)))
				.andExpect(jsonPath("$[?(@.id==" + currentId + ")].current")
						.value(org.hamcrest.Matchers.hasItem(true)))
				.andExpect(jsonPath("$[?(@.id==" + previousId + ")]").isNotEmpty());

		mockMvc.perform(get("/api/v1/home"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.defaultCompetitionId").value(currentId))
				.andExpect(jsonPath("$.defaultCompetitionSlug").value("premier-league"))
				.andExpect(jsonPath("$.latestWeekStandings[?(@.competitionId==" + currentId + ")]").isNotEmpty())
				.andExpect(jsonPath("$.latestWeekStandings[?(@.competitionId==" + previousId + ")]").isEmpty())
				.andExpect(jsonPath("$.playersOfTheWeek[?(@.competitionId==" + previousId + ")]").isEmpty())
				.andExpect(jsonPath("$.allTimeHighestScorers[?(@.competitionId==" + previousId + ")]").isEmpty())
				.andExpect(jsonPath("$.europeTotalStandings[?(@.competitionId==" + previousId + ")]").isEmpty())
				.andExpect(jsonPath("$.europeTotalStandings[?(@.competitionId==" + currentId + ")]").isNotEmpty());
	}

	private void ingest(String classpath) throws Exception {
		String body = new String(new ClassPathResource(classpath).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());
	}

	@Test
	void upcomingPointsDoNotMakeNewSeasonCurrentUntilTheRoundIsLive() throws Exception {
		String created = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"rollover", "2026/27", "rollover", 1,
								"2026-08-14", "2026-08-17", "Rollover FC", "finished", "12")))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long previousId = new ObjectMapper().readTree(created).get("competitionId").asLong();

		String shell = mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"rollover", "2027/28", "rollover", 1,
								"2027-08-14", "2027-08-17", "Rollover FC", "upcoming", "8")))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long nextId = new ObjectMapper().readTree(shell).get("competitionId").asLong();

		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(jsonPath("$[?(@.id==" + previousId + ")].current")
						.value(org.hamcrest.Matchers.hasItem(true)))
				.andExpect(jsonPath("$[?(@.id==" + nextId + ")].current")
						.value(org.hamcrest.Matchers.hasItem(false)));
		mockMvc.perform(get("/api/v1/home"))
				.andExpect(jsonPath("$.europeTotalStandings[?(@.competitionId==" + previousId + ")]").isNotEmpty())
				.andExpect(jsonPath("$.europeTotalStandings[?(@.competitionId==" + nextId + ")]").isEmpty())
				.andExpect(jsonPath("$.latestWeekStandings[?(@.competitionId==" + previousId + ")]").isNotEmpty())
				.andExpect(jsonPath("$.latestWeekStandings[?(@.competitionId==" + nextId + ")]").isEmpty());

		mockMvc.perform(post("/api/v1/ingest/snapshots")
						.contentType(MediaType.APPLICATION_JSON)
						.content(datedSnapshot(
								"rollover", "2027/28", "rollover", 1,
								"2027-08-14", "2027-08-17", "Rollover FC", "live", "6")))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(jsonPath("$[?(@.id==" + nextId + ")].current")
						.value(org.hamcrest.Matchers.hasItem(true)))
				.andExpect(jsonPath("$[?(@.id==" + previousId + ")].current")
						.value(org.hamcrest.Matchers.hasItem(false)));
		mockMvc.perform(get("/api/v1/home"))
				.andExpect(jsonPath("$.europeTotalStandings[?(@.competitionId==" + nextId + ")]").isNotEmpty())
				.andExpect(jsonPath("$.europeTotalStandings[?(@.competitionId==" + previousId + ")]").isEmpty());
	}

	private static String datedSnapshot(
			String externalId,
			String season,
			String slug,
			int gameweek,
			String startsAt,
			String endsAt,
			String teamName) {
		return datedSnapshot(externalId, season, slug, gameweek, startsAt, endsAt, teamName, "finished", "10");
	}

	private static String datedSnapshot(
			String externalId,
			String season,
			String slug,
			int gameweek,
			String startsAt,
			String endsAt,
			String teamName,
			String status,
			String teamPoints) {
		StringBuilder dates = new StringBuilder();
		if (startsAt != null) {
			dates.append(", \"startsAt\": \"").append(startsAt).append('"');
		}
		if (endsAt != null) {
			dates.append(", \"endsAt\": \"").append(endsAt).append('"');
		}
		return """
				{
				  "competition": {
				    "source": "sofascore",
				    "externalId": "%s",
				    "name": "Season Guard",
				    "season": "%s",
				    "slug": "%s"
				  },
				  "gameweek": { "number": %d, "name": "GW%d", "status": "%s"%s },
				  "team": { "name": "%s", "managerName": "Locksat" },
				  "teamPoints": %s,
				  "picks": [
				    {
				      "player": { "externalId": "span-player", "name": "Span Player", "position": "MID", "club": "Test" },
				      "role": "starter",
				      "captain": false,
				      "viceCaptain": false,
				      "points": 10
				    }
				  ]
				}
				""".formatted(externalId, season, slug, gameweek, gameweek, status, dates, teamName, teamPoints);
	}

	private int competitionCount() throws Exception {
		String body = mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return new ObjectMapper().readTree(body).size();
	}

	private JsonNode competitionRow(long id) throws Exception {
		String body = mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		for (JsonNode row : new ObjectMapper().readTree(body)) {
			if (row.path("id").asLong() == id) {
				return row;
			}
		}
		throw new AssertionError("No competition id " + id);
	}

	private long competitionId(String source, String externalId, String season) throws Exception {
		String body = mockMvc.perform(get("/api/v1/competitions"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		for (JsonNode row : new ObjectMapper().readTree(body)) {
			if (source.equals(row.path("source").asText())
					&& externalId.equals(row.path("externalId").asText())
					&& season.equals(row.path("season").asText())) {
				return row.path("id").asLong();
			}
		}
		throw new AssertionError("No competition " + source + "/" + externalId + " " + season);
	}
}
