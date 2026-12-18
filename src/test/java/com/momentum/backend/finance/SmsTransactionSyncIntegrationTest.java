package com.momentum.backend.finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Payments the app reads from bank SMS, through the real /api/v1/sync endpoint and Postgres. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "app.security.jwt.secret-base64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class SmsTransactionSyncIntegrationTest {
	@Container
	@ServiceConnection
	static final PostgreSQLContainer postgres =
			new PostgreSQLContainer(DockerImageName.parse("postgres:16.4-alpine"));

	@LocalServerPort int port;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;
	private final HttpClient http = HttpClient.newHttpClient();

	@Test
	void smsPaymentSyncsItsDetailsAndEditsToTheUsersOtherPhones() throws Exception {
		String token = register("kavya");
		UUID id = UUID.randomUUID();

		JsonNode created = sync(token, 0, List.of(upsert(id, null, smsPayload("ref:EXPENSE:434987612060", null, false))));
		assertEquals("ACCEPTED", created.at("/uploads/0/status").asText(), created.toString());
		long version = created.at("/uploads/0/serverVersion").asLong();

		JsonNode change = created.at("/changes/0/payload");
		assertEquals("SMS", change.get("source").asText());
		assertEquals("ref:EXPENSE:434987612060", change.get("smsDedupeKey").asText());
		assertEquals("Bank of India", change.get("bankName").asText());
		assertEquals("1234", change.get("accountLast4").asText());
		assertEquals("zomato@okicici", change.get("counterparty").asText());
		assertEquals("434987612060", change.get("referenceNumber").asText());
		assertEquals("VM-BOIUPI-S", change.get("smsSender").asText());
		assertFalse(change.get("hiddenFromTotals").asBoolean());
		assertFalse(change.has("rawSms"), "The SMS text must never be stored");

		// Renaming and hiding it on one phone reaches the server.
		JsonNode edited = sync(token, 0, List.of(upsert(id, version,
				smsPayload("ref:EXPENSE:434987612060", "Dinner with Riya", true))));
		assertEquals("ACCEPTED", edited.at("/uploads/0/status").asText(), edited.toString());
		Map<String, Object> row = jdbc.queryForMap(
				"select custom_title, hidden_from_totals, source, amount_inr from finance_transaction where id = ?", id);
		assertEquals("Dinner with Riya", row.get("custom_title"));
		assertEquals(true, row.get("hidden_from_totals"));
		assertEquals("SMS", row.get("source"));
		assertEquals(0, new BigDecimal("250.00").compareTo((BigDecimal) row.get("amount_inr")));
	}

	@Test
	void theSameBankSmsIsStoredOncePerUser() throws Exception {
		String alice = register("alice");
		String bob = register("bob");
		String key = "ref:EXPENSE:434987612099";
		UUID aliceId = UUID.randomUUID();

		assertEquals("ACCEPTED", sync(alice, 0, List.of(upsert(aliceId, null, smsPayload(key, null, false))))
				.at("/uploads/0/status").asText());

		// Her second phone derives the same id from the key: its create meets the stored record.
		JsonNode sameId = sync(alice, 0, List.of(upsert(aliceId, null, smsPayload(key, null, false))));
		assertEquals("CONFLICT", sameId.at("/uploads/0/status").asText(), sameId.toString());

		// A copy under another id (for instance from an older app build) is refused too.
		JsonNode duplicate = sync(alice, 0, List.of(upsert(UUID.randomUUID(), null, smsPayload(key, null, false))));
		assertEquals("CONFLICT", duplicate.at("/uploads/0/status").asText(), duplicate.toString());
		assertEquals("DUPLICATE_SMS_TRANSACTION", duplicate.at("/uploads/0/code").asText());

		// The same key in Bob's own SMS is fine for him.
		assertEquals("ACCEPTED", sync(bob, 0, List.of(upsert(UUID.randomUUID(), null, smsPayload(key, null, false))))
				.at("/uploads/0/status").asText());
		assertEquals(2, jdbc.queryForObject(
				"select count(*) from finance_transaction where sms_dedupe_key = ?", Integer.class, key));
	}

	@Test
	void smsPaymentNeedsItsDedupeKeyAndManualOnesKeepWorking() throws Exception {
		String token = register("manoj");
		JsonNode missingKey = sync(token, 0, List.of(upsert(UUID.randomUUID(), null, smsPayload(null, null, false))));
		assertEquals("REJECTED", missingKey.at("/uploads/0/status").asText(), missingKey.toString());
		assertEquals("SMS_DEDUPE_KEY_REQUIRED", missingKey.at("/uploads/0/code").asText());

		// An older app sends no SMS fields at all.
		Map<String, Object> manual = new HashMap<>(Map.of(
				"amountMinor", 4_200, "type", "EXPENSE", "merchant", "Chai", "dateTimeEpochMillis", 1_765_000_000_000L,
				"paymentMethod", "Cash", "isRecurring", false, "note", ""));
		JsonNode stored = sync(token, 0, List.of(upsert(UUID.randomUUID(), null, manual)));
		assertEquals("ACCEPTED", stored.at("/uploads/0/status").asText(), stored.toString());
		JsonNode payload = stored.at("/changes/0/payload");
		assertEquals("MANUAL", payload.get("source").asText());
		assertTrue(payload.get("smsDedupeKey") == null || payload.get("smsDedupeKey").isNull());
	}

	private static Map<String, Object> smsPayload(String dedupeKey, String customTitle, boolean hidden) {
		Map<String, Object> payload = new HashMap<>();
		payload.put("amountMinor", 25_000);
		payload.put("type", "EXPENSE");
		payload.put("merchant", "ZOMATO");
		payload.put("dateTimeEpochMillis", 1_765_960_920_000L);
		payload.put("paymentMethod", "UPI");
		payload.put("isRecurring", false);
		payload.put("note", "");
		payload.put("source", "SMS");
		payload.put("hiddenFromTotals", hidden);
		if (customTitle != null) payload.put("customTitle", customTitle);
		if (dedupeKey != null) payload.put("smsDedupeKey", dedupeKey);
		payload.put("bankName", "Bank of India");
		payload.put("accountLast4", "1234");
		payload.put("counterparty", "zomato@okicici");
		payload.put("referenceNumber", "434987612060");
		payload.put("smsSender", "VM-BOIUPI-S");
		return payload;
	}

	private static Map<String, Object> upsert(UUID id, Long baseVersion, Map<String, Object> payload) {
		Map<String, Object> mutation = new HashMap<>();
		mutation.put("mutationId", UUID.randomUUID().toString());
		mutation.put("entityType", "TRANSACTION");
		mutation.put("entityId", id.toString());
		mutation.put("operation", "UPSERT");
		mutation.put("baseVersion", baseVersion);
		mutation.put("payload", payload);
		return mutation;
	}

	private JsonNode sync(String token, long cursor, List<Map<String, Object>> changes) throws Exception {
		HttpResponse<String> response = call("POST", "/api/v1/sync", token, Map.of("cursor", cursor, "changes", changes));
		assertEquals(200, response.statusCode(), response.body());
		return json.readTree(response.body());
	}

	private String register(String name) throws Exception {
		HttpResponse<String> response = call("POST", "/api/v1/auth/register", null, Map.of(
				"email", name + "-" + UUID.randomUUID() + "@example.test",
				"password", "test-password-123",
				"displayName", name));
		assertTrue(response.statusCode() == 200 || response.statusCode() == 201, response.body());
		return json.readTree(response.body()).get("accessToken").asText();
	}

	private HttpResponse<String> call(String method, String path, String token, Object body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json")
				.method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
		if (token != null) request.header("Authorization", "Bearer " + token);
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
