package com.pranit.praya.sse.internal.source;

import io.spring.streamsource.AbstractSource;
import io.spring.streamsource.Source;

import java.util.Iterator;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Adapters turning Java {@link Stream} instances into {@link Source} instances.
 */
public final class Sources {

    private Sources() {
    }

    /**
     * Wraps a {@link Stream} and closes it when the session ends.
     * Elements must be non-null (null is rejected rather than silently truncating the stream).
     */
    public static <T> Source<T> of(Stream<T> stream) {
        Objects.requireNonNull(stream, "Stream must not be null");
        Iterator<T> it = stream.iterator();
        return new AbstractSource<>() {

            @Override
            protected T receiveItem() {
                if (!it.hasNext()) return null;
                return Objects.requireNonNull(it.next(), "Stream element must not be null");
            }

            @Override
            protected void handleClose(Throwable failure) {
                stream.close();
            }
        };
    }
}
