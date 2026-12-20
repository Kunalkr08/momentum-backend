package com.momentum.backend.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VaultServiceTest {
	private final VaultItemRepository items = mock(VaultItemRepository.class);
	private final VaultKeyRepository keys = mock(VaultKeyRepository.class);
	private final Instant now = Instant.parse("2026-12-12T12:00:00Z");
	private final VaultService service = new VaultService(items, keys, Clock.fixed(now, ZoneOffset.UTC));

	@Test
	void sameTimestampWithDifferentContentKeepsTheServerCopy() {
		UUID user = UUID.randomUUID();
		UUID id = UUID.randomUUID();
		VaultItem existing = new VaultItem(id, user, now);
		existing.apply(change(id, "Zmlyc3Q=", now.minusSeconds(60)), 1, now);
		when(items.findForUpdate(id)).thenReturn(Optional.of(existing));

		var response = service.sync(user, new VaultDtos.SyncRequest(0, List.of(change(id, "c2Vjb25k", now.minusSeconds(60))), 50));

		assertEquals(VaultDtos.ResultStatus.STALE, response.results().get(0).status());
		assertEquals("Zmlyc3Q=", existing.getCiphertext());
		verify(items, never()).save(any());
	}

	@Test
	void clientClockMoreThanADayAheadIsRejected() {
		UUID id = UUID.randomUUID();
		var response = service.sync(UUID.randomUUID(),
				new VaultDtos.SyncRequest(0, List.of(change(id, "eA==", now.plusSeconds(2 * 86_400))), 50));
		assertEquals("CLOCK_IN_FUTURE", response.results().get(0).code());
		verify(items, never()).findForUpdate(any());
	}

	private static VaultDtos.ItemChange change(UUID id, String ciphertext, Instant updatedAt) {
		return new VaultDtos.ItemChange(id, ciphertext, "AAAAAAAAAAAAAAAA", 1, updatedAt, false);
	}
}
