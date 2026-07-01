package com.mockboard.logging;

import com.mockboard.repository.RequestLogRepository;

/**
 * Async bounded call-log writer (LOG-03). RED stub — replaced in Task 2.
 */
public class RequestLogWriter {

    private final RequestLogRepository repository;

    public RequestLogWriter(
            RequestLogRepository repository,
            int queueCapacity,
            int batchSize,
            long flushIntervalMs,
            int retentionLimit) {
        this.repository = repository;
    }

    static RequestLogWriter forTest(
            RequestLogRepository repository,
            int queueCapacity,
            int batchSize,
            long flushIntervalMs,
            int retentionLimit) {
        return new RequestLogWriter(repository, queueCapacity, batchSize, flushIntervalMs, retentionLimit);
    }

    public boolean enqueue(CallLogEvent event) {
        return false;
    }

    public long droppedCount() {
        return 0;
    }

    public void shutdown() {}
}
