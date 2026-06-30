package com.mockboard.dispatch;

/** Outcome of attempting to schedule a branch delay on the bulkhead pool (D-29/D-30). */
public sealed interface DelayResult {

    record Accepted(DelayHandle handle) implements DelayResult {}

    record Rejected() implements DelayResult {}
}
