package org.dempsay.aether.store.fs;

import java.io.IOException;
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
import java.util.Objects;
import java.util.function.Function;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

/**
 * Shared Gson configuration for filesystem documents.
 *
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
final class GsonSupport {
    private GsonSupport() {
    }

    /**
     * Returns a Gson instance that encodes {@code java.time} values as ISO-8601 strings.
     *
     * <p>Adapters write {@code toString()} and read with {@code parse}. {@link ZoneId} reads
     * with {@link ZoneId#of(String)} and is registered for the type hierarchy so
     * {@code ZoneRegion} and {@link ZoneOffset} are covered. Nulls stay null.
     *
     * @return configured Gson
     */
    static Gson createGson() {
        return new GsonBuilder()
                .registerTypeAdapter(Duration.class, iso(Duration::parse))
                .registerTypeAdapter(Instant.class, iso(Instant::parse))
                .registerTypeAdapter(LocalDate.class, iso(LocalDate::parse))
                .registerTypeAdapter(LocalTime.class, iso(LocalTime::parse))
                .registerTypeAdapter(LocalDateTime.class, iso(LocalDateTime::parse))
                .registerTypeAdapter(ZonedDateTime.class, iso(ZonedDateTime::parse))
                .registerTypeAdapter(OffsetDateTime.class, iso(OffsetDateTime::parse))
                .registerTypeAdapter(OffsetTime.class, iso(OffsetTime::parse))
                .registerTypeHierarchyAdapter(ZoneId.class, iso(ZoneId::of))
                .registerTypeAdapter(Period.class, iso(Period::parse))
                .registerTypeAdapter(Year.class, iso(Year::parse))
                .registerTypeAdapter(YearMonth.class, iso(YearMonth::parse))
                .registerTypeAdapter(MonthDay.class, iso(MonthDay::parse))
                .serializeNulls()
                .create();
    }

    private static <T> TypeAdapter<T> iso(final Function<String, T> parse) {
        return new Iso8601Adapter<>(parse).nullSafe();
    }

    private static final class Iso8601Adapter<T> extends TypeAdapter<T> {
        private final Function<String, T> parse;

        private Iso8601Adapter(final Function<String, T> parse) {
            this.parse = parse;
        }

        @Override
        public void write(final JsonWriter out, final T value) throws IOException {
            if (Objects.isNull(value)) {
                out.nullValue();
            } else {
                out.value(value.toString());
            }
        }

        @Override
        public T read(final JsonReader in) throws IOException {
            if (in.peek() == JsonToken.NULL) {
                in.nextNull();
                return null;
            }
            return parse.apply(in.nextString());
        }
    }
}
