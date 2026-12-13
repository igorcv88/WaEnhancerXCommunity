package com.waenhancer.xposed.features.media;

/** One HTTP request per preview. Dismissal can happen before the worker registers it. */
final class PreviewCancellation {
    private boolean closed;
    private Runnable cancelRequest;

    synchronized boolean register(Runnable cancel) {
        if (closed) return false;
        cancelRequest = cancel;
        return true;
    }

    synchronized boolean isClosed() {
        return closed;
    }

    synchronized void finished() {
        cancelRequest = null;
    }

    void close() {
        Runnable action;
        synchronized (this) {
            closed = true;
            action = cancelRequest;
            cancelRequest = null;
        }
        if (action != null) action.run();
    }
}
