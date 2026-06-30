package com.mockboard.dispatch;

import jakarta.annotation.PreDestroy;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bulkhead for per-branch response delays (FAULT-03, D-27–D-31).
 *
 * <p>Uses a {@link ScheduledThreadPoolExecutor} on platform daemon threads with bounded in-flight
 * slots and a bounded wait queue. Returns immediately from {@link #schedule(long, Runnable)} —
 * never blocks the servlet request thread.
 */
public class DelayScheduler {

    private final ScheduledThreadPoolExecutor executor;
    private final Semaphore slots;
    private final int queueCapacity;
    private final ArrayBlockingQueue<PendingDelay> waitQueue;

    public DelayScheduler(int poolSize, int queueCapacity) {
        int effectivePool = Math.max(1, poolSize);
        this.queueCapacity = Math.max(0, queueCapacity);
        this.slots = new Semaphore(effectivePool);
        this.waitQueue =
                this.queueCapacity > 0 ? new ArrayBlockingQueue<>(this.queueCapacity) : null;
        this.executor =
                new ScheduledThreadPoolExecutor(effectivePool, daemonFactory("mock-delay-"));
        this.executor.setRemoveOnCancelPolicy(true);
    }

    static DelayScheduler forTest(int poolSize, int queueCapacity) {
        return new DelayScheduler(poolSize, queueCapacity);
    }

    public DelayResult schedule(long delayMs, Runnable onFire) {
        DelayHandleImpl handle = new DelayHandleImpl();
        PendingDelay pending = new PendingDelay(handle, delayMs, onFire);
        handle.pending = pending;

        if (slots.tryAcquire()) {
            dispatchNow(pending);
            return new DelayResult.Accepted(handle);
        }

        if (queueCapacity > 0 && waitQueue.offer(pending)) {
            return new DelayResult.Accepted(handle);
        }

        return new DelayResult.Rejected();
    }

    private void dispatchNow(PendingDelay pending) {
        if (pending.handle.isCancelled()) {
            slots.release();
            drainQueue();
            return;
        }
        pending.handle.scheduledFuture =
                executor.schedule(() -> runAndRelease(pending), pending.delayMs, TimeUnit.MILLISECONDS);
    }

    private void runAndRelease(PendingDelay pending) {
        try {
            if (!pending.handle.isCancelled()) {
                pending.onFire.run();
            }
        } finally {
            slots.release();
            drainQueue();
        }
    }

    private void drainQueue() {
        if (queueCapacity <= 0 || waitQueue == null) {
            return;
        }
        PendingDelay next;
        while ((next = waitQueue.poll()) != null) {
            if (next.handle.isCancelled()) {
                continue;
            }
            if (slots.tryAcquire()) {
                dispatchNow(next);
                return;
            }
            waitQueue.offer(next);
            return;
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    private static ThreadFactory daemonFactory(String prefix) {
        return runnable -> {
            Thread thread = new Thread(runnable);
            thread.setName(prefix + thread.threadId());
            thread.setDaemon(true);
            return thread;
        };
    }

    private static final class PendingDelay {
        private final DelayHandleImpl handle;
        private final long delayMs;
        private final Runnable onFire;

        private PendingDelay(DelayHandleImpl handle, long delayMs, Runnable onFire) {
            this.handle = handle;
            this.delayMs = delayMs;
            this.onFire = onFire;
        }
    }

    private final class DelayHandleImpl implements DelayHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile PendingDelay pending;
        private volatile ScheduledFuture<?> scheduledFuture;

        @Override
        public void cancel() {
            if (!cancelled.compareAndSet(false, true)) {
                return;
            }
            PendingDelay p = pending;
            if (p != null && waitQueue != null && waitQueue.remove(p)) {
                return;
            }
            ScheduledFuture<?> future = scheduledFuture;
            if (future != null && future.cancel(false)) {
                slots.release();
                drainQueue();
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}
