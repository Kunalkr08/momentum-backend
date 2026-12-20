package com.momentum.backend.feed;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * Headlines per topic from GNews, plus Hacker News for tech. Each topic is fetched at most once per
 * {@link FeedProperties#newsTtl()} and only when someone asks for it, under a daily GNews budget.
 * Only the title, source, link, picture link and time are kept: never an article's text.
 */
@Service
public class NewsService {
	private static final Logger log = LoggerFactory.getLogger(NewsService.class);
	private static final String GNEWS = "https://gnews.io/api/v4/";
	private static final String HACKER_NEWS = "https://hacker-news.firebaseio.com/v0/";
	static final int MAX_ARTICLES = 20;
	private static final int MAX_SUMMARY = 400;
	private static final int HACKER_NEWS_STORIES = 8;

	private final JsonFetcher fetcher;
	private final FeedProperties properties;
	private final Clock clock;
	private final DailyBudget gnewsBudget;
	private final TtlCache<NewsTopic, FeedDtos.NewsResponse> cache;
	private final Map<NewsTopic, Object> locks = new EnumMap<>(NewsTopic.class);
	/** GNews allows one request a second on the free plan; quicker ones are refused with 429. */
	private final long gnewsSpacingNanos;
	private final Object gnewsGate = new Object();
	private long lastGnewsCallNanos;

	@Autowired
	public NewsService(JsonFetcher fetcher, FeedProperties properties) {
		this(fetcher, properties, Clock.systemUTC(), Duration.ofMillis(1100));
	}

	NewsService(JsonFetcher fetcher, FeedProperties properties, Clock clock) {
		this(fetcher, properties, clock, Duration.ZERO);
	}

	NewsService(JsonFetcher fetcher, FeedProperties properties, Clock clock, Duration gnewsSpacing) {
		this.gnewsSpacingNanos = gnewsSpacing.toNanos();
		this.fetcher = fetcher;
		this.properties = properties;
		this.clock = clock;
		this.gnewsBudget = new DailyBudget(clock, properties.gnewsDailyLimit());
		this.cache = new TtlCache<>(clock, NewsTopic.values().length);
		for (NewsTopic topic : NewsTopic.values()) locks.put(topic, new Object());
	}

	public FeedDtos.NewsResponse news(NewsTopic topic) {
		if (topic == NewsTopic.FOR_YOU) return forYou();
		return cache.fresh(topic).orElseGet(() -> {
			synchronized (locks.get(topic)) {
				return cache.fresh(topic).orElseGet(() -> refresh(topic));
			}
		});
	}

	/** A mix of every topic, newest first within each, taken in turns so no topic crowds out the rest. */
	private FeedDtos.NewsResponse forYou() {
		List<List<FeedDtos.NewsArticle>> lists = new ArrayList<>();
		Instant fetchedAt = Instant.EPOCH;
		for (NewsTopic topic : List.of(NewsTopic.TECH, NewsTopic.CRICKET, NewsTopic.FOOTBALL, NewsTopic.F1)) {
			FeedDtos.NewsResponse response = news(topic);
			lists.add(response.articles());
			if (response.fetchedAt().isAfter(fetchedAt)) fetchedAt = response.fetchedAt();
		}
		List<FeedDtos.NewsArticle> mixed = new ArrayList<>();
		for (int index = 0; mixed.size() < MAX_ARTICLES * 2; index++) {
			boolean any = false;
			for (List<FeedDtos.NewsArticle> list : lists) {
				if (index < list.size()) {
					mixed.add(list.get(index));
					any = true;
				}
			}
			if (!any) break;
		}
		return new FeedDtos.NewsResponse(NewsTopic.FOR_YOU.key(), dedupe(mixed), fetchedAt);
	}

	private FeedDtos.NewsResponse refresh(NewsTopic topic) {
		List<FeedDtos.NewsArticle> articles = new ArrayList<>();
		boolean anySucceeded = false;
		if (!properties.gnewsApiKey().isEmpty()) {
			if (gnewsBudget.tryAcquire()) {
				try {
					articles.addAll(fromGNews(topic));
					anySucceeded = true;
				} catch (FeedUnavailableException exception) {
					log.warn("GNews {} unavailable: {}", topic.key(), exception.getMessage());
				}
			} else {
				log.warn("GNews daily limit of {} reached; serving cached {} news", properties.gnewsDailyLimit(), topic.key());
			}
		}
		if (topic == NewsTopic.TECH) {
			try {
				articles.addAll(fromHackerNews());
				anySucceeded = true;
			} catch (FeedUnavailableException exception) {
				log.warn("Hacker News unavailable: {}", exception.getMessage());
			}
		}
		if (!anySucceeded) {
			// Keep showing the last headlines we had, and try again on a later request.
			FeedDtos.NewsResponse stale = cache.any(topic)
					.orElse(new FeedDtos.NewsResponse(topic.key(), List.of(), Instant.now(clock)));
			cache.put(topic, stale, properties.newsTtl().dividedBy(6));
			return stale;
		}
		articles.sort(Comparator.comparing(FeedDtos.NewsArticle::publishedAt,
				Comparator.nullsLast(Comparator.reverseOrder())));
		FeedDtos.NewsResponse response = new FeedDtos.NewsResponse(topic.key(), dedupe(articles), Instant.now(clock));
		cache.put(topic, response, properties.newsTtl());
		return response;
	}

	/** Waits until a GNews request is allowed again, so topics loaded together don't trip its rate limit. */
	private void awaitGnewsTurn() {
		if (gnewsSpacingNanos <= 0) return;
		synchronized (gnewsGate) {
			long wait = lastGnewsCallNanos + gnewsSpacingNanos - System.nanoTime();
			if (wait > 0) {
				try {
					Thread.sleep(Duration.ofNanos(wait));
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					throw new FeedUnavailableException("interrupted while waiting for GNews");
				}
			}
			lastGnewsCallNanos = System.nanoTime();
		}
	}

	private List<FeedDtos.NewsArticle> fromGNews(NewsTopic topic) {
		awaitGnewsTurn();
		String key = URLEncoder.encode(properties.gnewsApiKey(), StandardCharsets.UTF_8);
		String url = switch (topic) {
			case TECH -> GNEWS + "top-headlines?category=technology&lang=en&max=10&apikey=" + key;
			case CRICKET -> search("cricket", key);
			case FOOTBALL -> search("football OR soccer OR \"Premier League\"", key);
			case F1 -> search("\"Formula 1\" OR F1 OR \"Grand Prix\"", key);
			case FOR_YOU -> throw new IllegalArgumentException("for_you is a mix of the other topics");
		};
		JsonNode body = fetcher.get(URI.create(url));
		List<FeedDtos.NewsArticle> articles = new ArrayList<>();
		for (JsonNode item : body.path("articles")) {
			String title = item.path("title").asString("").trim();
			String link = item.path("url").asString("").trim();
			if (title.isEmpty() || !isWebLink(link)) continue;
			String image = item.path("image").asString("").trim();
			articles.add(new FeedDtos.NewsArticle(
					idFor(link),
					title,
					item.path("source").path("name").asString("").trim(),
					link,
					isWebLink(image) ? image : null,
					topic.key(),
					parseInstant(item.path("publishedAt").asString("")),
					summaryOf(item.path("description").asString(""))));
		}
		return articles;
	}

	private static String search(String query, String key) {
		return GNEWS + "search?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
				+ "&in=title&lang=en&max=10&sortby=publishedAt&apikey=" + key;
	}

	private List<FeedDtos.NewsArticle> fromHackerNews() {
		JsonNode ids = fetcher.get(URI.create(HACKER_NEWS + "topstories.json"));
		List<Long> top = new ArrayList<>();
		for (JsonNode id : ids) {
			if (top.size() >= HACKER_NEWS_STORIES * 2) break;
			top.add(id.asLong());
		}
		List<FeedDtos.NewsArticle> articles = new ArrayList<>();
		try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
			List<Future<JsonNode>> items = top.stream()
					.map(id -> executor.submit(() -> fetcher.get(URI.create(HACKER_NEWS + "item/" + id + ".json"))))
					.toList();
			for (Future<JsonNode> future : items) {
				if (articles.size() >= HACKER_NEWS_STORIES) break;
				JsonNode item;
				try {
					item = future.get();
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					break;
				} catch (Exception exception) {
					continue;
				}
				String title = item.path("title").asString("").trim();
				String link = item.path("url").asString("").trim();
				// Ask HN and other text posts have no outside link: skip them.
				if (title.isEmpty() || !isWebLink(link) || !"story".equals(item.path("type").asString(""))) continue;
				long time = item.path("time").asLong(0);
				articles.add(new FeedDtos.NewsArticle(
						idFor(link),
						title,
						"Hacker News",
						link,
						null,
						NewsTopic.TECH.key(),
						time > 0 ? Instant.ofEpochSecond(time) : null,
						null));
			}
		}
		if (articles.isEmpty()) throw new FeedUnavailableException("Hacker News sent no stories");
		return articles;
	}

	/** Removes repeats of the same link or the same headline, keeping the first. */
	static List<FeedDtos.NewsArticle> dedupe(List<FeedDtos.NewsArticle> articles) {
		Set<String> seen = new HashSet<>();
		Map<String, FeedDtos.NewsArticle> kept = new LinkedHashMap<>();
		for (FeedDtos.NewsArticle article : articles) {
			String link = normalizeLink(article.url());
			String title = article.title().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
			if (!seen.add("u:" + link) | !seen.add("t:" + title)) continue;
			kept.put(link, article);
			if (kept.size() >= MAX_ARTICLES) break;
		}
		return List.copyOf(kept.values());
	}

	private static String normalizeLink(String url) {
		String value = url.trim().toLowerCase(Locale.ROOT);
		int fragment = value.indexOf('#');
		if (fragment >= 0) value = value.substring(0, fragment);
		value = value.replaceFirst("^https?://(www\\.)?", "");
		while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
		return value;
	}

	static String idFor(String url) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(normalizeLink(url).getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash, 0, 12);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

	/** The provider's own short description, cut at a sentence end if it runs long; null when there is none. */
	static String summaryOf(String description) {
		String text = description.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim()
				// Some sites end it with their section name, as in "… their IPL career. | Cricket".
				.replaceFirst("\\s*\\|\\s*[^|.]{1,30}$", "");
		if (text.isEmpty()) return null;
		if (text.length() <= MAX_SUMMARY) return text;
		String cut = text.substring(0, MAX_SUMMARY);
		int sentence = Math.max(cut.lastIndexOf(". "), cut.lastIndexOf("? "));
		return sentence > MAX_SUMMARY / 2 ? cut.substring(0, sentence + 1) : cut.substring(0, cut.lastIndexOf(' ')) + "…";
	}

	private static boolean isWebLink(String value) {
		return value.startsWith("https://") || value.startsWith("http://");
	}

	private static Instant parseInstant(String value) {
		try {
			return value.isBlank() ? null : Instant.parse(value);
		} catch (DateTimeParseException exception) {
			return null;
		}
	}
}
