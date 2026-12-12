package com.momentum.backend.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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

/** Runs the real vault endpoints against Postgres, through the real security filter chain. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "app.security.jwt.secret-base64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class VaultApiIntegrationTest {
	@Container
	@ServiceConnection
	static final PostgreSQLContainer postgres =
			new PostgreSQLContainer(DockerImageName.parse("postgres:16.4-alpine"));

	@LocalServerPort int port;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;
	private final HttpClient http = HttpClient.newHttpClient();

	@Test
	void vaultEndpointsNeedSignIn() throws Exception {
		assertEquals(401, call("POST", "/api/v1/vault/sync", null, Map.of("cursor", 0, "changes", List.of())).statusCode());
		assertEquals(401, call("GET", "/api/v1/vault/key", null, null).statusCode());
	}

	@Test
	void itemsSyncWithLastWriteWinsAndStayPerUser() throws Exception {
		String alice = register("alice");
		String bob = register("bob");
		UUID id = UUID.randomUUID();

		// First upload is stored; retrying the exact same change is harmless.
		Map<String, Object> first = change(id, "Y2lwaGVydGV4dC0x", "2026-12-12T10:00:00Z", false);
		JsonNode upload = sync(alice, 0, List.of(first));
		assertEquals("APPLIED", upload.at("/results/0/status").asText());
		assertEquals("APPLIED", sync(alice, 0, List.of(first)).at("/results/0/status").asText());

		// An older edit from another phone loses; a newer one wins.
		Map<String, Object> older = change(id, "b2xkZXI=", "2026-12-12T09:00:00Z", false);
		assertEquals("STALE", sync(alice, 0, List.of(older)).at("/results/0/status").asText());
		Map<String, Object> newer = change(id, "bmV3ZXI=", "2026-12-12T11:00:00Z", false);
		JsonNode afterNewer = sync(alice, 0, List.of(newer));
		assertEquals("APPLIED", afterNewer.at("/results/0/status").asText());
		assertEquals("bmV3ZXI=", afterNewer.at("/changes/0/ciphertext").asText());
		long cursor = afterNewer.get("nextCursor").asLong();

		// Nothing new since the cursor.
		assertEquals(0, sync(alice, cursor, List.of()).get("changes").size());

		// Bob sees none of Alice's items and cannot overwrite them.
		assertEquals(0, sync(bob, 0, List.of()).get("changes").size());
		Map<String, Object> hijack = change(id, "aGlqYWNr", "2026-12-12T12:00:00Z", false);
		JsonNode bobUpload = sync(bob, 0, List.of(hijack));
		assertEquals("REJECTED", bobUpload.at("/results/0/status").asText());
		assertEquals("ID_IN_USE", bobUpload.at("/results/0/code").asText());

		// A delete leaves a tombstone with no encrypted data, and Alice's other phone sees it.
		JsonNode deleted = sync(alice, cursor, List.of(change(id, null, "2026-12-12T13:00:00Z", true)));
		assertEquals("APPLIED", deleted.at("/results/0/status").asText());
		assertTrue(deleted.at("/changes/0/deleted").asBoolean());
		Map<String, Object> row = jdbc.queryForMap("select ciphertext, nonce, deleted from vault_item where id = ?", id);
		assertEquals("", row.get("ciphertext"));
		assertEquals("", row.get("nonce"));
		assertEquals(true, row.get("deleted"));
	}

	@Test
	void vaultKeyIsStoredOnlyWhenWrappedWithAStrongKdf() throws Exception {
		String carol = register("carol");
		assertEquals(404, call("GET", "/api/v1/vault/key", carol, null).statusCode());

		Map<String, Object> weak = key(100_000);
		HttpResponse<String> rejected = call("PUT", "/api/v1/vault/key", carol, weak);
		assertEquals(400, rejected.statusCode());

		assertEquals(200, call("PUT", "/api/v1/vault/key", carol, key(600_000)).statusCode());
		JsonNode stored = json.readTree(call("GET", "/api/v1/vault/key", carol, null).body());
		assertEquals("d3JhcHBlZA==", stored.get("wrappedKey").asText());
		assertEquals(600_000, stored.get("iterations").asInt());

		String dave = register("dave");
		assertEquals(404, call("GET", "/api/v1/vault/key", dave, null).statusCode());
	}

	@Test
	void uploadsWithMissingCiphertextOrFutureClockAreRejected() throws Exception {
		String erin = register("erin");
		JsonNode result = sync(erin, 0, List.of(
				change(UUID.randomUUID(), null, "2026-12-12T10:00:00Z", false),
				change(UUID.randomUUID(), "eA==", "2099-01-01T00:00:00Z", false)));
		assertEquals("MISSING_CIPHERTEXT", result.at("/results/0/code").asText());
		assertEquals("CLOCK_IN_FUTURE", result.at("/results/1/code").asText());
		assertFalse(result.get("changes").size() > 0);
	}

	private JsonNode sync(String token, long cursor, List<Map<String, Object>> changes) throws Exception {
		HttpResponse<String> response = call("POST", "/api/v1/vault/sync", token,
				Map.of("cursor", cursor, "changes", changes));
		assertEquals(200, response.statusCode(), response.body());
		return json.readTree(response.body());
	}

	private static Map<String, Object> change(UUID id, String ciphertext, String updatedAt, boolean deleted) {
		var change = new java.util.HashMap<String, Object>();
		change.put("id", id.toString());
		change.put("updatedAt", updatedAt);
		change.put("deleted", deleted);
		if (ciphertext != null) {
			change.put("ciphertext", ciphertext);
			change.put("nonce", "AAAAAAAAAAAAAAAA");
			change.put("keyVersion", 1);
		}
		return change;
	}

	private static Map<String, Object> key(int iterations) {
		return Map.of("wrappedKey", "d3JhcHBlZA==", "nonce", "AAAAAAAAAAAAAAAA", "salt", "c2FsdHNhbHRzYWx0c2FsdA==",
				"kdf", "PBKDF2-HMAC-SHA256", "iterations", iterations, "keyVersion", 1);
	}

	private String register(String name) throws Exception {
		HttpResponse<String> response = call("POST", "/api/v1/auth/register", null, Map.of(
				"email", name + "-" + UUID.randomUUID() + "@example.test",
				"password", "test-password-123",
				"displayName", name));
		assertEquals(201, response.statusCode() == 200 ? 201 : response.statusCode(), response.body());
		return json.readTree(response.body()).get("accessToken").asText();
	}

	private HttpResponse<String> call(String method, String path, String token, Object body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json")
				.method(method, body == null
						? HttpRequest.BodyPublishers.noBody()
						: HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
		if (token != null) request.header("Authorization", "Bearer " + token);
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
