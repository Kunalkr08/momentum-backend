package com.momentum.backend.feed;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import com.momentum.backend.common.ApiException;

/** Weather and air quality from Open-Meteo (no key needed), cached per rounded location. */
@Service
public class BriefService {
	private static final Logger log = LoggerFactory.getLogger(BriefService.class);
	private static final String FORECAST = "https://api.open-meteo.com/v1/forecast";
	private static final String AIR_QUALITY = "https://air-quality-api.open-meteo.com/v1/air-quality";

	private final JsonFetcher fetcher;
	private final FeedProperties properties;
	private final Clock clock;
	private final TtlCache<String, FeedDtos.BriefResponse> cache;

	@Autowired
	public BriefService(JsonFetcher fetcher, FeedProperties properties) {
		this(fetcher, properties, Clock.systemUTC());
	}

	BriefService(JsonFetcher fetcher, FeedProperties properties, Clock clock) {
		this.fetcher = fetcher;
		this.properties = properties;
		this.clock = clock;
		this.cache = new TtlCache<>(clock, 2_000);
	}

	public FeedDtos.BriefResponse brief(double latitude, double longitude) {
		if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
				|| latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_LOCATION", "lat must be -90..90 and lon -180..180");
		}
		// One decimal place is about 11 km: close enough for weather, and it keeps the exact location out of the cache.
		double lat = Math.round(latitude * 10) / 10.0;
		double lon = Math.round(longitude * 10) / 10.0;
		String key = String.format(Locale.ROOT, "%.1f,%.1f", lat, lon);
		return cache.fresh(key).orElseGet(() -> {
			try {
				FeedDtos.BriefResponse fresh = fetch(lat, lon);
				cache.put(key, fresh, properties.briefTtl());
				return fresh;
			} catch (FeedUnavailableException exception) {
				log.warn("Weather brief unavailable: {}", exception.getMessage());
				return cache.any(key).orElseThrow(() -> new ApiException(
						HttpStatus.SERVICE_UNAVAILABLE, "FEED_UNAVAILABLE", "Weather is unavailable right now"));
			}
		});
	}

	private FeedDtos.BriefResponse fetch(double lat, double lon) {
		JsonNode forecast = fetcher.get(URI.create(String.format(Locale.ROOT,
				"%s?latitude=%.1f&longitude=%.1f&current=temperature_2m,weather_code,is_day"
						+ "&daily=temperature_2m_max&timezone=auto&forecast_days=1",
				FORECAST, lat, lon)));
		JsonNode current = forecast.path("current");
		if (!current.has("temperature_2m")) throw new FeedUnavailableException("Open-Meteo sent no current weather");
		Integer code = current.has("weather_code") ? current.path("weather_code").asInt(0) : null;
		JsonNode highs = forecast.path("daily").path("temperature_2m_max");
		Double high = highs.isArray() && !highs.isEmpty() && !highs.get(0).isNull() ? highs.get(0).asDouble() : null;

		Integer aqi = null;
		try {
			JsonNode air = fetcher.get(URI.create(String.format(Locale.ROOT,
					"%s?latitude=%.1f&longitude=%.1f&current=us_aqi", AIR_QUALITY, lat, lon)));
			JsonNode value = air.path("current").path("us_aqi");
			if (value.isNumber()) aqi = (int) Math.round(value.asDouble());
		} catch (FeedUnavailableException exception) {
			// Weather alone is still worth showing.
			log.info("Air quality unavailable: {}", exception.getMessage());
		}

		return new FeedDtos.BriefResponse(
				lat,
				lon,
				current.path("temperature_2m").asDouble(),
				high,
				code,
				code == null ? null : conditionFor(code),
				current.has("is_day") ? current.path("is_day").asInt(1) == 1 : null,
				aqi,
				aqi == null ? null : airQualityLabel(aqi),
				Instant.now(clock));
	}

	/** Plain words for a WMO weather interpretation code, as Open-Meteo documents them. */
	static String conditionFor(int code) {
		return switch (code) {
			case 0 -> "Clear";
			case 1 -> "Mostly clear";
			case 2 -> "Partly cloudy";
			case 3 -> "Cloudy";
			case 45, 48 -> "Fog";
			case 51, 53, 55, 56, 57 -> "Drizzle";
			case 61, 63, 66 -> "Rain";
			case 65, 67 -> "Heavy rain";
			case 71, 73, 75, 77 -> "Snow";
			case 80, 81 -> "Showers";
			case 82 -> "Heavy showers";
			case 85, 86 -> "Snow showers";
			case 95 -> "Thunderstorm";
			case 96, 99 -> "Thunderstorm with hail";
			default -> "Unknown";
		};
	}

	/** US AQI bands. */
	static String airQualityLabel(int aqi) {
		if (aqi <= 50) return "Good";
		if (aqi <= 100) return "Moderate";
		if (aqi <= 150) return "Unhealthy for sensitive groups";
		if (aqi <= 200) return "Unhealthy";
		if (aqi <= 300) return "Very unhealthy";
		return "Hazardous";
	}
}
