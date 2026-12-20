package com.momentum.backend.feed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The feed routes through the real security chain, with providers faked. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "app.security.jwt.secret-base64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class FeedApiIntegrationTest {
	@Container
	@ServiceConnection
	static final PostgreSQLContainer postgres =
			new PostgreSQLContainer(DockerImageName.parse("postgres:16.4-alpine"));

	@TestConfiguration
	static class Providers {
		@Bean
		@Primary
		JsonFetcher fakeFetcher() {
			return new FakeFetcher()
					.answer("/v1/forecast", "{\"current\":{\"temperature_2m\":21,\"weather_code\":0,\"is_day\":1},\"daily\":{\"temperature_2m_max\":[27]}}")
					.answer("air-quality", "{\"current\":{\"us_aqi\":40}}")
					.answer("topstories.json", "[7]")
					.answer("item/7.json", "{\"type\":\"story\",\"title\":\"A story\",\"url\":\"https://story.example\",\"time\":1797000000}");
		}
	}

	@LocalServerPort int port;
	@Autowired ObjectMapper json;
	private final HttpClient http = HttpClient.newHttpClient();

	@Test
	void feedIsOpenWithoutSignIn() throws Exception {
		HttpResponse<String> brief = get("/api/v1/brief?lat=12.97&lon=77.59");
		assertEquals(200, brief.statusCode());
		JsonNode body = json.readTree(brief.body());
		assertEquals("Clear", body.get("condition").asString());
		assertEquals("Good", body.get("airQualityLabel").asString());

		HttpResponse<String> news = get("/api/v1/news?topic=tech");
		assertEquals(200, news.statusCode());
		assertEquals("A story", json.readTree(news.body()).at("/articles/0/title").asString());

		HttpResponse<String> scores = get("/api/v1/scores/live");
		assertEquals(200, scores.statusCode());
		assertEquals(0, json.readTree(scores.body()).get("matches").size());

		HttpResponse<String> board = get("/api/v1/scores");
		assertEquals(200, board.statusCode());
		assertEquals(0, json.readTree(board.body()).get("recent").size());
	}

	@Test
	void badInputIsRejected() throws Exception {
		assertEquals(400, get("/api/v1/news?topic=gossip").statusCode());
		assertEquals(400, get("/api/v1/brief?lat=100&lon=0").statusCode());
	}

	private HttpResponse<String> get(String path) throws Exception {
		return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
	}
}
