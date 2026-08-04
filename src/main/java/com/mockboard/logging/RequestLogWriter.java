package com.mockboard.logging;

import com.mockboard.domain.RequestLog;
import com.mockboard.repository.RequestLogRepository;
import jakarta.annotation.PreDestroy;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Async bounded call-log writer (LOG-03, D-16–D-18). Dispatch threads only {@link #enqueue}; DB I/O
 * runs on a platform daemon worker.
 */
public class RequestLogWriter {

    private final RequestLogRepository repository;
    private final TransactionTemplate transactionTemplate;
    private final boolean directPersist;
    private final ArrayBlockingQueue<CallLogEvent> queue;
    private final int batchSize;
    private final long flushIntervalMs;
    private final int retentionLimit;
    private final AtomicLong droppedCount = new AtomicLong();
    private final Thread worker;
    private volatile boolean running = true;

    private RequestLogWriter(
            RequestLogRepository repository,
            PlatformTransactionManager transactionManager,
            int queueCapacity,
            int batchSize,
            long flushIntervalMs,
            int retentionLimit,
            boolean directPersist) {
        this.repository = repository;
        this.directPersist = directPersist;
        this.transactionTemplate =
                transactionManager != null ? new TransactionTemplate(transactionManager) : null;
        this.batchSize = Math.max(1, batchSize);
        this.flushIntervalMs = Math.max(50, flushIntervalMs);
        this.retentionLimit = Math.max(1, retentionLimit);
        int capacity = Math.max(1, queueCapacity);
        this.queue = new ArrayBlockingQueue<>(capacity);
        this.worker = daemonThread("mock-log-", this::runWorker);
        this.worker.start();
    }

    public RequestLogWriter(
            RequestLogRepository repository,
            PlatformTransactionManager transactionManager,
            int queueCapacity,
            int batchSize,
            long flushIntervalMs,
            int retentionLimit) {
        this(repository, transactionManager, queueCapacity, batchSize, flushIntervalMs, retentionLimit, false);
    }

    static RequestLogWriter forTest(
            RequestLogRepository repository,
            int queueCapacity,
            int batchSize,
            long flushIntervalMs,
            int retentionLimit) {
        return new RequestLogWriter(
                repository, null, queueCapacity, batchSize, flushIntervalMs, retentionLimit, true);
    }

    public boolean enqueue(CallLogEvent event) {
        if (queue.offer(event)) {
            return true;
        }
        droppedCount.incrementAndGet();
        return false;
    }

    public long droppedCount() {
        return droppedCount.get();
    }

    @PreDestroy
    public void shutdown() {
        running = false;
        worker.interrupt();
        try {
            worker.join(2_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void runWorker() {
        List<CallLogEvent> batch = new ArrayList<>(batchSize);
        while (running) {
            try {
                CallLogEvent first = queue.poll(flushIntervalMs, TimeUnit.MILLISECONDS);
                if (first != null) {
                    batch.add(first);
                    queue.drainTo(batch, batchSize - 1);
                }
                if (!batch.isEmpty()) {
                    flushBatch(batch);
                    batch.clear();
                }
            } catch (InterruptedException e) {
                if (!running) {
                    break;
                }
            }
        }
        queue.drainTo(batch);
        if (!batch.isEmpty()) {
            flushBatch(batch);
        }
    }

    private void flushBatch(List<CallLogEvent> events) {
        if (directPersist) {
            persistBatch(events);
            return;
        }
        transactionTemplate.executeWithoutResult(status -> persistBatch(events));
    }

    private void persistBatch(List<CallLogEvent> events) {
        List<RequestLog> entities = events.stream().map(this::toEntity).toList();
        repository.saveAll(entities);
        long count = repository.count();
        if (count > retentionLimit) {
            repository.deleteOldest((int) (count - retentionLimit));
        }
    }

    private RequestLog toEntity(CallLogEvent event) {
        RequestLog log = new RequestLog();
        log.setTimestamp(event.timestamp());
        log.setMethod(event.method());
        log.setNormalizedPath(event.normalizedPath());
        log.setStatusCode(event.statusCode());
        log.setOutcome(event.outcome());
        log.setDurationMs(event.durationMs());
        log.setClientIp(event.clientIp());
        log.setEndpointId(event.endpointId());
        log.setBranchId(event.branchId());
        log.setEndpointVersion(event.endpointVersion());
        log.setRequestBodySizeBytes(event.requestBodySizeBytes());
        log.setRequestBodyTruncated(event.requestBodyTruncated());
        log.setResponseContentType(event.responseContentType());
        log.setResponseBodySizeBytes(event.responseBodySizeBytes());
        log.setDelayMs(event.delayMs());
        log.setDelaySaturated(event.delaySaturated());
        log.setDynamicRenderFailed(event.dynamicRenderFailed());
        log.setRenderFailureKind(event.failureKind());
        log.setRenderFailureMessage(truncateMessage(event.failureMessage()));
        log.setAttributionSummary(event.attributionSummary());
        log.setAttribution(event.attribution());
        RequestSnapshotPayload snapshot = event.snapshot();
        if (snapshot != null) {
            log.setRequestQuery(snapshot.query().isEmpty() ? null : snapshot.query());
            log.setRequestHeaders(snapshot.headers().isEmpty() ? null : snapshot.headers());
            log.setRequestBodyText(snapshot.bodyText());
            log.setRequestSnapshotPresent(snapshot.present());
            log.setRequestSnapshotTruncated(snapshot.truncated());
        }
        // When snapshot is null (capture disabled), leave present/truncated false and
        // query/headers/body null — Phase 7 storage contract (D-01, D-17).
        return log;
    }

    private static String truncateMessage(String message) {
        if (message == null || message.length() <= 1024) {
            return message;
        }
        return message.substring(0, 1024);
    }

    private static Thread daemonThread(String prefix, Runnable runnable) {
        Thread thread = new Thread(runnable);
        thread.setName(prefix + thread.threadId());
        thread.setDaemon(true);
        return thread;
    }
}
