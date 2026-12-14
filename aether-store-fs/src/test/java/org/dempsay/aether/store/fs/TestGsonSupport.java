package org.dempsay.aether.store.fs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.Period;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.google.gson.Gson;

import org.dempsay.aether.api.access.AetherPrincipal;
import org.dempsay.aether.api.store.AetherPersisted;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestGsonSupport {
    @TempDir
    private Path root;

    @Test
    void durationRoundTrip() {
        assertIsoRoundTrip(Duration.class, Duration.parse("PT1H2M3.000000004S"));
    }

    @Test
    void instantRoundTrip() {
        assertIsoRoundTrip(Instant.class, Instant.parse("2026-12-14T19:30:00.123456789Z"));
    }

    @Test
    void localDateRoundTrip() {
        assertIsoRoundTrip(LocalDate.class, LocalDate.of(2026, 12, 14));
    }

    @Test
    void localTimeRoundTrip() {
        assertIsoRoundTrip(LocalTime.class, LocalTime.of(8, 15, 30, 123456789));
    }

    @Test
    void localDateTimeRoundTrip() {
        assertIsoRoundTrip(LocalDateTime.class, LocalDateTime.of(2026, 12, 14, 8, 15, 30, 123456789));
    }

    @Test
    void zonedDateTimeRoundTrip() {
        assertIsoRoundTrip(
                ZonedDateTime.class,
                ZonedDateTime.of(2026, 12, 14, 8, 15, 30, 0, ZoneId.of("America/New_York")));
    }

    @Test
    void offsetDateTimeRoundTrip() {
        assertIsoRoundTrip(OffsetDateTime.class, OffsetDateTime.parse("2026-12-14T08:15:30.123456789+01:00"));
    }

    @Test
    void offsetTimeRoundTrip() {
        assertIsoRoundTrip(OffsetTime.class, OffsetTime.parse("08:15:30.123456789+01:00"));
    }

    @Test
    void zoneIdRoundTripCoversRegionAndOffset() {
        assertIsoRoundTrip(ZoneId.class, ZoneId.of("America/New_York"));
        assertIsoRoundTrip(ZoneId.class, ZoneOffset.ofHours(-5));
        assertIsoRoundTrip(ZoneOffset.class, ZoneOffset.ofHours(1));

        final Gson gson = GsonSupport.createGson();
        final ZoneId region = gson.fromJson("\"Europe/Paris\"", ZoneId.class);
        assertEquals("java.time.ZoneRegion", region.getClass().getName());
        assertInstanceOf(ZoneOffset.class, gson.fromJson("\"Z\"", ZoneId.class));
    }

    @Test
    void periodRoundTrip() {
        assertIsoRoundTrip(Period.class, Period.of(1, 2, 3));
    }

    @Test
    void yearRoundTrip() {
        assertIsoRoundTrip(Year.class, Year.of(2026));
    }

    @Test
    void yearMonthRoundTrip() {
        assertIsoRoundTrip(YearMonth.class, YearMonth.of(2026, 12));
    }

    @Test
    void monthDayRoundTrip() {
        assertIsoRoundTrip(MonthDay.class, MonthDay.of(12, 14));
    }

    @Test
    void persistsJavaTimeDocumentAcrossRestart() throws IOException {
        final TimedNote original = sampleNote();
        final AetherPrincipal alice = AetherPrincipal.user("alice");
        final AtomicReference<Exception> error = new AtomicReference<>();
        final FileSystemAetherResourceStore<TimedNote> store =
                new FileSystemAetherResourceStore<>(root, TimedNote.class);

        final ExceptionalResponse<AetherPersisted<TimedNote>> created =
                store.create(error::set, alice, original, "note-1");
        assertTrue(created.wasNoError(), () -> String.valueOf(error.get()));

        final FileSystemAetherResourceStore<TimedNote> reopened =
                new FileSystemAetherResourceStore<>(root, TimedNote.class);
        final ExceptionalResponse<AetherPersisted<TimedNote>> read =
                reopened.read(error::set, alice, "note-1");
        assertTrue(read.wasNoError(), () -> String.valueOf(error.get()));
        assertEquals(original, read.response().resource());
        assertNull(read.response().resource().absent());

        final ExceptionalResponse<List<AetherPersisted<TimedNote>>> listed = reopened.list(error::set, alice);
        assertTrue(listed.wasNoError(), () -> String.valueOf(error.get()));
        assertEquals(1, listed.response().size());
        assertEquals(original, listed.response().get(0).resource());

        final String json = Files.readString(root.resolve("TimedNote").resolve("note-1.json"));
        assertTrue(json.contains("\"zoneId\":\"America/New_York\""));
        assertTrue(json.contains("\"zoneOffset\":\"-05:00\""));
        assertTrue(json.contains("\"absent\":null"));
        assertFalse(json.contains("ZoneRegion"));
    }

    @Test
    void singletonStoreReloadsJavaTimeDocument() {
        final TimedNote original = sampleNote();
        final AetherPrincipal system = AetherPrincipal.system();
        final AtomicReference<Exception> error = new AtomicReference<>();
        final FileSystemAetherSingletonStore<TimedNote> store =
                new FileSystemAetherSingletonStore<>(root, TimedNote.class);

        assertTrue(store.create(error::set, system, original).wasNoError(), () -> String.valueOf(error.get()));

        final FileSystemAetherSingletonStore<TimedNote> reopened =
                new FileSystemAetherSingletonStore<>(root, TimedNote.class);
        final ExceptionalResponse<AetherPersisted<TimedNote>> read = reopened.read(error::set, system);
        assertTrue(read.wasNoError(), () -> String.valueOf(error.get()));
        assertEquals(original, read.response().resource());
        assertNull(read.response().resource().absent());
    }

    private static <T> void assertIsoRoundTrip(final Class<T> type, final T value) {
        final Gson gson = GsonSupport.createGson();
        final String json = gson.toJson(value, type);
        assertEquals("\"" + value + "\"", json);
        assertEquals(value, gson.fromJson(json, type));
        assertNull(gson.fromJson("null", type));
        assertEquals("null", gson.toJson(null, type));
    }

    private static TimedNote sampleNote() {
        return new TimedNote(
                Duration.parse("PT1H2M3.000000004S"),
                Instant.parse("2026-12-14T19:30:00.123456789Z"),
                LocalDate.of(2026, 12, 14),
                LocalTime.of(8, 15, 30, 123456789),
                LocalDateTime.of(2026, 12, 14, 8, 15, 30, 123456789),
                ZonedDateTime.of(2026, 12, 14, 8, 15, 30, 0, ZoneId.of("America/New_York")),
                OffsetDateTime.parse("2026-12-14T08:15:30.123456789+01:00"),
                OffsetTime.parse("08:15:30.123456789+01:00"),
                ZoneId.of("America/New_York"),
                ZoneOffset.ofHours(-5),
                Period.of(1, 2, 3),
                Year.of(2026),
                YearMonth.of(2026, 12),
                MonthDay.of(12, 14),
                null);
    }

    record TimedNote(
            Duration duration,
            Instant instant,
            LocalDate localDate,
            LocalTime localTime,
            LocalDateTime localDateTime,
            ZonedDateTime zonedDateTime,
            OffsetDateTime offsetDateTime,
            OffsetTime offsetTime,
            ZoneId zoneId,
            ZoneOffset zoneOffset,
            Period period,
            Year year,
            YearMonth yearMonth,
            MonthDay monthDay,
            LocalDate absent) {
    }
}
