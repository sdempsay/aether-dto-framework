package org.dempsay.aether.api.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.dempsay.aether.api.failure.AetherException;
import org.dempsay.aether.api.failure.AetherFailure;
import org.dempsay.aether.api.store.AetherAck;
import org.dempsay.aether.api.store.AetherPersisted;
import org.dempsay.aether.api.store.AetherResourceStore;
import org.dempsay.aether.api.store.DefaultAetherPersisted;
import org.dempsay.aether.api.store.DefaultAetherResourceMetadata;
import org.dempsay.aether.api.store.UpdateOptions;
import org.dempsay.utils.exceptional.api.ExceptionalListener;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TestCheckingAetherResourceStore {
    private RecordingStore inner;
    private AetherPrincipal alice;
    private AtomicReference<Exception> error;

    @BeforeEach
    void setUp() {
        inner = new RecordingStore();
        alice = AetherPrincipal.user("alice");
        error = new AtomicReference<>();
    }

    @Test
    void allowAllDelegatesCreateReadUpdateDeleteList() {
        final AetherResourceStore<String> store = CheckingAetherResourceStore.allowAll(inner);

        assertTrue(store.create(error::set, alice, "body", "id-1").wasNoError());
        assertTrue(store.read(error::set, alice, "id-1").wasNoError());
        assertTrue(store.update(
                error::set,
                alice,
                "id-1",
                "v2",
                "v0",
                UpdateOptions.defaults()).wasNoError());
        assertTrue(store.list(error::set, alice).wasNoError());
        assertTrue(store.delete(error::set, alice, "id-1").wasNoError());

        assertEquals(1, inner.creates.get());
        assertEquals(1, inner.reads.get());
        assertEquals(1, inner.updates.get());
        assertEquals(1, inner.lists.get());
        assertEquals(1, inner.deletes.get());
        assertTrue(Objects.isNull(error.get()));
    }

    @Test
    void deniedCreateIsForbiddenAndDoesNotDelegate() {
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                deny(AetherAccessAction.Create));

        final ExceptionalResponse<AetherPersisted<String>> response =
                store.create(error::set, alice, "body");

        assertTrue(response.wasError());
        assertFailure(AetherFailure.Forbidden);
        assertEquals(0, inner.creates.get());
    }

    @Test
    void deniedPreferredCreateIsForbiddenAndDoesNotDelegate() {
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                deny(AetherAccessAction.Create));

        final ExceptionalResponse<AetherPersisted<String>> response =
                store.create(error::set, alice, "body", "custom");

        assertTrue(response.wasError());
        assertFailure(AetherFailure.Forbidden);
        assertEquals(0, inner.creates.get());
    }

    @Test
    void deniedReadIsNotFoundAndDoesNotDelegate() {
        inner.put("id-1", "secret");
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                deny(AetherAccessAction.Read));

        final ExceptionalResponse<AetherPersisted<String>> response =
                store.read(error::set, alice, "id-1");

        assertTrue(response.wasError());
        assertFailure(AetherFailure.NotFound);
        assertEquals(0, inner.reads.get());
    }

    @Test
    void deniedUpdateIsNotFoundAndDoesNotDelegate() {
        inner.put("id-1", "secret");
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                deny(AetherAccessAction.Update));

        final ExceptionalResponse<AetherPersisted<String>> response = store.update(
                error::set,
                alice,
                "id-1",
                "v2",
                "v0",
                UpdateOptions.defaults());

        assertTrue(response.wasError());
        assertFailure(AetherFailure.NotFound);
        assertEquals(0, inner.updates.get());
    }

    @Test
    void deniedDeleteIsNotFoundAndDoesNotDelegate() {
        inner.put("id-1", "secret");
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                deny(AetherAccessAction.Delete));

        final ExceptionalResponse<AetherAck> response = store.delete(error::set, alice, "id-1");

        assertTrue(response.wasError());
        assertFailure(AetherFailure.NotFound);
        assertEquals(0, inner.deletes.get());
    }

    @Test
    void deniedListReturnsEmptyWithoutDelegating() {
        inner.put("id-1", "secret");
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                deny(AetherAccessAction.List));

        final ExceptionalResponse<List<AetherPersisted<String>>> response =
                store.list(error::set, alice);

        assertTrue(response.wasNoError());
        assertTrue(response.response().isEmpty());
        assertEquals(0, inner.lists.get());
        assertTrue(Objects.isNull(error.get()));
    }

    @Test
    void listFiltersRowsThePrincipalCannotRead() {
        inner.put("visible", "ok");
        inner.put("hidden", "nope");
        final AetherResourceStore<String> store = new CheckingAetherResourceStore<>(
                inner,
                (final AetherPrincipal principal, final AetherAccessAction action, final String resourceId) -> {
                    Objects.requireNonNull(principal);
                    if (action == AetherAccessAction.Read) {
                        return !"hidden".equals(resourceId);
                    }
                    return true;
                });

        final ExceptionalResponse<List<AetherPersisted<String>>> response =
                store.list(error::set, alice);

        assertTrue(response.wasNoError());
        assertEquals(1, response.response().size());
        assertEquals("visible", response.response().get(0).metadata().id());
        assertEquals(1, inner.lists.get());
    }

    private void assertFailure(final AetherFailure expected) {
        assertInstanceOf(AetherException.class, error.get());
        assertEquals(expected, ((AetherException) error.get()).failure());
    }

    private static AetherAccessControl deny(final AetherAccessAction denied) {
        final Set<AetherAccessAction> blocked = EnumSet.of(denied);
        return (final AetherPrincipal principal, final AetherAccessAction action, final String resourceId) -> {
            Objects.requireNonNull(principal, "principal");
            return !blocked.contains(action);
        };
    }

    private static final class RecordingStore implements AetherResourceStore<String> {
        private final List<AetherPersisted<String>> items = new ArrayList<>();
        private final AtomicInteger creates = new AtomicInteger();
        private final AtomicInteger reads = new AtomicInteger();
        private final AtomicInteger updates = new AtomicInteger();
        private final AtomicInteger deletes = new AtomicInteger();
        private final AtomicInteger lists = new AtomicInteger();

        private void put(final String id, final String body) {
            items.removeIf(item -> item.metadata().id().equals(id));
            items.add(envelope(id, body));
        }

        @Override
        public ExceptionalResponse<AetherPersisted<String>> create(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String resource) {
            creates.incrementAndGet();
            return ExceptionalResponse.success(envelope("generated", resource));
        }

        @Override
        public ExceptionalResponse<AetherPersisted<String>> create(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String resource,
                final String preferredId) {
            creates.incrementAndGet();
            final AetherPersisted<String> persisted = envelope(preferredId, resource);
            items.add(persisted);
            return ExceptionalResponse.success(persisted);
        }

        @Override
        public ExceptionalResponse<AetherPersisted<String>> read(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String id) {
            reads.incrementAndGet();
            return ExceptionalResponse.success(envelope(id, "body"));
        }

        @Override
        public ExceptionalResponse<List<AetherPersisted<String>>> list(
                final ExceptionalListener onError,
                final AetherPrincipal principal) {
            lists.incrementAndGet();
            return ExceptionalResponse.success(List.copyOf(items));
        }

        @Override
        public ExceptionalResponse<AetherPersisted<String>> update(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String id,
                final String resource,
                final String expectedVersion,
                final UpdateOptions options) {
            updates.incrementAndGet();
            return ExceptionalResponse.success(envelope(id, resource));
        }

        @Override
        public ExceptionalResponse<AetherAck> delete(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String id) {
            deletes.incrementAndGet();
            return ExceptionalResponse.success(AetherAck.INSTANCE);
        }

        private static AetherPersisted<String> envelope(final String id, final String body) {
            final Instant now = Instant.parse("2026-01-01T00:00:00Z");
            return new DefaultAetherPersisted<>(
                    new DefaultAetherResourceMetadata(id, now, now, "v0", "alice", "alice"),
                    body);
        }
    }
}
