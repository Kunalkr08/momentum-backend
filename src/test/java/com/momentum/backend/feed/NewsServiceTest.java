package com.momentum.backend.feed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NewsServiceTest {
	private static final String CRICKET = """
			{"articles":[
			 {"title":"India win the series","description":"long text","content":"full body",
			  "url":"https://example.com/a","image":"https://example.com/a.jpg",
			  "publishedAt":"2026-12-20T05:00:00Z","source":{"name":"Example"}},
			 {"title":"India win the series!","url":"https://other.example/b","image":null,
			  "publishedAt":"2026-12-20T04:00:00Z","source":{"name":"Other"}},
			 {"title":"Same link again","url":"https://www.example.com/a/","publishedAt":"2026-12-20T03:00:00Z","source":{"name":"X"}},
			 {"title":"Not a web link","url":"javascript:alert(1)","source":{"name":"X"}}
			]}""";
	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-20T06:00:00Z"));

	@Test
	void keepsOnlyHeadlineFieldsAndDropsRepeats() {
		FakeFetcher fetcher = new FakeFetcher().answer("gnews.io", CRICKET);
		NewsService service = new NewsService(fetcher, FeedTestSupport.properties("key", ""), clock);

		var articles = service.news(NewsTopic.CRICKET).articles();

		assertEquals(1, articles.size());
		var first = articles.get(0);
		assertEquals("India win the series", first.title());
		assertEquals("Example", first.source());
		assertEquals("https://example.com/a.jpg", first.imageUrl());
		assertEquals("cricket", first.topic());
		// The provider's short description becomes the summary; the "content" body is never kept.
		assertEquals("long text", first.summary());
		assertTrue(fetcher.requests.get(0).toString().contains("search?q=cricket"));
	}

	@Test
	void eachTopicIsFetchedOncePerTtlAndWithinTheDailyLimit() {
		FakeFetcher fetcher = new FakeFetcher().answer("gnews.io", CRICKET);
		NewsService service = new NewsService(fetcher, FeedTestSupport.properties("key", ""), clock);

		service.news(NewsTopic.CRICKET);
		service.news(NewsTopic.CRICKET);
		assertEquals(1, fetcher.count("gnews.io"));

		// The test limit is 3 a day: two more refreshes, then the cache is served.
		for (int i = 0; i < 4; i++) {
			clock.advance(Duration.ofMinutes(91));
			assertFalse(service.news(NewsTopic.CRICKET).articles().isEmpty());
		}
		assertEquals(3, fetcher.count("gnews.io"));
	}

	@Test
	void longSummariesStopAtASentence() {
		String text = "First sentence here. " + "word ".repeat(100);
		String summary = NewsService.summaryOf("<p>" + text + "</p>");
		assertEquals("First sentence here.", NewsService.summaryOf("First sentence here."));
		assertEquals("They called time on their IPL career.", NewsService.summaryOf("They called time on their IPL career. | Cricket"));
		assertTrue(summary.length() <= 401);
		assertTrue(summary.endsWith("…"));
		assertEquals(null, NewsService.summaryOf("  "));
	}

	@Test
	void techFallsBackToHackerNewsWithoutAKey() {
		FakeFetcher fetcher = new FakeFetcher()
				.answer("topstories.json", "[1,2]")
				.answer("item/1.json", "{\"type\":\"story\",\"title\":\"Show HN: a thing\",\"url\":\"https://thing.example\",\"time\":1797000000}")
				.answer("item/2.json", "{\"type\":\"story\",\"title\":\"Ask HN: no link\"}");
		NewsService service = new NewsService(fetcher, FeedTestSupport.properties("", ""), clock);

		var articles = service.news(NewsTopic.TECH).articles();

		assertEquals(1, articles.size());
		assertEquals("Hacker News", articles.get(0).source());
		assertEquals(0, fetcher.count("gnews.io"));
		assertTrue(service.news(NewsTopic.CRICKET).articles().isEmpty());
	}

	@Test
	void forYouMixesTopics() {
		FakeFetcher fetcher = new FakeFetcher()
				.answer("q=cricket", CRICKET)
				.answer("category=technology", "{\"articles\":[{\"title\":\"Chips\",\"url\":\"https://t.example/1\",\"source\":{\"name\":\"T\"}}]}")
				.answer("gnews.io", "{\"articles\":[]}")
				.answer("topstories.json", "[]");
		NewsService service = new NewsService(fetcher, new FeedProperties("key", null, 50, "", "", null, null, 1, null), clock);

		var response = service.news(NewsTopic.FOR_YOU);

		assertEquals("for_you", response.topic());
		assertEquals(2, response.articles().size());
	}
}
