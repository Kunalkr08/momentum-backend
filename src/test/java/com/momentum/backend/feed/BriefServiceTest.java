package com.momentum.backend.feed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import com.momentum.backend.common.ApiException;

class BriefServiceTest {
	private static final String FORECAST = """
			{"current":{"temperature_2m":24.3,"weather_code":1,"is_day":1},
			 "daily":{"temperature_2m_max":[29.1]}}""";
	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-20T06:00:00Z"));
	private final FakeFetcher fetcher = new FakeFetcher()
			.answer("/v1/forecast", FORECAST)
			.answer("air-quality-api", "{\"current\":{\"us_aqi\":72}}");
	private final BriefService service = new BriefService(fetcher, FeedTestSupport.properties("", ""), clock);

	@Test
	void combinesWeatherAndAirQuality() {
		var brief = service.brief(12.9716, 77.5946);

		assertEquals(24.3, brief.temperatureC());
		assertEquals(29.1, brief.highC());
		assertEquals("Mostly clear", brief.condition());
		assertEquals(72, brief.airQualityIndex());
		assertEquals("Moderate", brief.airQualityLabel());
		assertEquals(13.0, brief.latitude());
		assertEquals(77.6, brief.longitude());
	}

	@Test
	void nearbyRequestsShareOneFetchUntilItExpires() {
		service.brief(12.97, 77.59);
		service.brief(12.99, 77.62);
		assertEquals(1, fetcher.count("/v1/forecast"));

		clock.advance(Duration.ofMinutes(31));
		service.brief(12.97, 77.59);
		assertEquals(2, fetcher.count("/v1/forecast"));
	}

	@Test
	void weatherStillShowsWhenAirQualityFails() {
		FakeFetcher weatherOnly = new FakeFetcher().answer("/v1/forecast", FORECAST);
		var brief = new BriefService(weatherOnly, FeedTestSupport.properties("", ""), clock).brief(1, 1);

		assertEquals(24.3, brief.temperatureC());
		assertNull(brief.airQualityIndex());
	}

	@Test
	void servesTheLastBriefWhenTheProviderIsDown() {
		service.brief(1, 1);
		clock.advance(Duration.ofHours(2));
		fetcher.failing = true;

		assertEquals(24.3, service.brief(1, 1).temperatureC());
		assertThrows(ApiException.class, () -> service.brief(40, 40));
	}

	@Test
	void rejectsImpossibleCoordinates() {
		assertThrows(ApiException.class, () -> service.brief(91, 0));
		assertThrows(ApiException.class, () -> service.brief(0, Double.NaN));
	}
}
