package com.mockboard.dispatch;

/** Cancellation handle for a queued or in-flight delayed mock response (D-06/D-31). */
public interface DelayHandle {

    void cancel();

    boolean isCancelled();
}
