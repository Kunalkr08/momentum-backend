package com.momentum.backend.feed;

final class FeedTestSupport {
	private FeedTestSupport() {
	}

	static FeedProperties properties(String gnewsKey, String cricapiKey) {
		return new FeedProperties(gnewsKey, null, 3, cricapiKey, "India", null, null, 3, null);
	}
}
