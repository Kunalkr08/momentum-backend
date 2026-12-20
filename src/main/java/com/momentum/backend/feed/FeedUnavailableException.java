package com.momentum.backend.feed;

/** A provider could not be reached, answered with an error, or its daily budget is spent. */
public class FeedUnavailableException extends RuntimeException {
	public FeedUnavailableException(String message) {
		super(message);
	}

	public FeedUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}
}
