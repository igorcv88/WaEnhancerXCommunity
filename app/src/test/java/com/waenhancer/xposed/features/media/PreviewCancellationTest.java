package com.waenhancer.xposed.features.media;

import org.junit.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class PreviewCancellationTest {
    @Test public void closeBeforeRegistrationPreventsExecution() {
        var session = new PreviewCancellation();
        session.close();
        assertFalse(session.register(() -> { throw new AssertionError(); }));
        assertTrue(session.isClosed());
    }

    @Test public void multipleDismissalsCancelOnlyOnce() {
        var count = new AtomicInteger();
        var session = new PreviewCancellation();
        assertTrue(session.register(count::incrementAndGet));
        session.close();
        session.close();
        assertEquals(1, count.get());
    }

    @Test public void finishedRequestIsReleasedAndOtherSessionIsIndependent() {
        var session = new PreviewCancellation();
        var other = new PreviewCancellation();
        assertTrue(session.register(() -> { throw new AssertionError(); }));
        session.finished();
        session.close();
        assertFalse(other.isClosed());
    }
}
