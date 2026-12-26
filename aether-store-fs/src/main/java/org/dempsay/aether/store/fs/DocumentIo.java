package org.dempsay.aether.store.fs;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import com.google.gson.Gson;

import org.dempsay.aether.api.failure.AetherException;
import org.dempsay.aether.api.failure.AetherFailure;
import org.dempsay.aether.api.store.AetherAck;
import org.dempsay.aether.api.store.AetherResourceMetadata;
import org.dempsay.aether.store.fs.StoredDocument.StoredMetadata;
import org.dempsay.utils.exceptional.api.ExceptionalListener;
import org.dempsay.utils.exceptional.api.ExceptionalResource;
import org.dempsay.utils.exceptional.api.ExceptionalResourceAction;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;
import org.dempsay.utils.exceptional.api.ExceptionalSupplier;

/**
 * Atomic JSON document read/write helpers using exceptional resource patterns.
 *
 * <p>Writes go to a uniquely named {@code <name>.<uuid>.tmp} sibling, are
 * forced to stable storage, and are then moved into place with an atomic move.
 * A platform that cannot perform an atomic move is reported as an
 * {@link AetherFailure#Internal} failure rather than silently degrading to a
 * non-atomic move. Stale {@code *.tmp} siblings left by a crashed writer are
 * removed when a store opens its type directory.
 *
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
final class DocumentIo {
    static final String TEMP_SUFFIX = ".tmp";

    private final Gson gson;

    DocumentIo(final Gson gson) {
        this.gson = gson;
    }

    /**
     * Reads a stored document, reporting the underlying failure to {@code onError}.
     *
     * @param path document path
     * @param onError listener receiving the read failure cause
     * @return document or exceptional failure
     */
    ExceptionalResponse<StoredDocument> read(final Path path, final ExceptionalListener onError) {
        return ExceptionalResource.of(
                () -> Files.newBufferedReader(path, StandardCharsets.UTF_8),
                reader -> {
                    final StoredDocument document = gson.fromJson(reader, StoredDocument.class);
                    if (Objects.isNull(document)) {
                        throw new AetherException(
                                AetherFailure.Internal,
                                "Empty or malformed document: " + path);
                    }
                    return document;
                }).with(onError).execute();
    }

    /**
     * Writes a document durably: unique temp file, fsync, atomic move, parent
     * directory fsync where supported.
     *
     * @param path target document path
     * @param document document to persist
     * @return ack or exceptional failure
     */
    ExceptionalResponse<AetherAck> writeAtomic(final Path path, final StoredDocument document) {
        return ExceptionalSupplier.of(() -> {
            Files.createDirectories(path.getParent());
            final Path temp = path.resolveSibling(
                    path.getFileName().toString() + "." + UUID.randomUUID() + TEMP_SUFFIX);
            final byte[] payload = gson.toJson(document).getBytes(StandardCharsets.UTF_8);
            final boolean wrote = ExceptionalResourceAction.of(
                    () -> FileChannel.open(
                            temp,
                            StandardOpenOption.CREATE_NEW,
                            StandardOpenOption.WRITE),
                    channel -> {
                        final ByteBuffer buffer = ByteBuffer.wrap(payload);
                        while (buffer.hasRemaining()) {
                            channel.write(buffer);
                        }
                        channel.force(true);
                    }).execute();
            if (!wrote) {
                deleteQuietly(temp);
                throw new AetherException(
                        AetherFailure.Internal,
                        "Failed to write temp document: " + temp);
            }
            final AtomicReference<Exception> moveError = new AtomicReference<>();
            final ExceptionalResponse<Path> moved = ExceptionalSupplier.of(
                    () -> Files.move(
                            temp,
                            path,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE))
                    .with(moveError::set)
                    .execute();
            if (moved.wasError()) {
                deleteQuietly(temp);
                final Exception error = moveError.get();
                if (error instanceof AtomicMoveNotSupportedException) {
                    throw new AetherException(
                            AetherFailure.Internal,
                            "Atomic move not supported for: " + path,
                            error);
                }
                throw new AetherException(
                        AetherFailure.Internal,
                        "Failed to move temp document into place: " + path,
                        error);
            }
            syncDirectory(path.getParent());
            return AetherAck.INSTANCE;
        }).execute();
    }

    ExceptionalResponse<AetherAck> deleteIfExists(final Path path) {
        return ExceptionalSupplier.of(() -> {
            Files.deleteIfExists(path);
            return AetherAck.INSTANCE;
        }).execute();
    }

    boolean exists(final Path path) {
        return Files.isRegularFile(path);
    }

    /**
     * Removes stale {@code *.tmp} siblings left behind by a crashed writer.
     * Best-effort: a missing directory or an undeletable temp is ignored.
     *
     * @param directory type directory to clean
     */
    void cleanupStaleTemps(final Path directory) {
        if (!Files.isDirectory(directory)) {
            return;
        }
        ExceptionalResource.<DirectoryStream<Path>, Boolean>of(
                () -> Files.newDirectoryStream(directory, "*" + TEMP_SUFFIX),
                stream -> {
                    for (final Path stale : stream) {
                        Files.deleteIfExists(stale);
                    }
                    return Boolean.TRUE;
                }).execute();
    }

    private void deleteQuietly(final Path path) {
        ExceptionalSupplier.of(() -> Files.deleteIfExists(path)).execute();
    }

    private void syncDirectory(final Path directory) {
        ExceptionalResourceAction.of(
                () -> FileChannel.open(directory, StandardOpenOption.READ),
                channel -> channel.force(true)).execute();
    }

    static StoredMetadata toWire(final AetherResourceMetadata metadata) {
        return new StoredMetadata(
                metadata.id(),
                metadata.createdAt(),
                metadata.updatedAt(),
                metadata.version(),
                metadata.createdBy(),
                metadata.updatedBy());
    }
}
