package com.mockboard.dispatch;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-27/D-30/D-31 — delay bulkhead scheduling, saturation rejection, and cancel-on-abort.
 */
class DelaySchedulerTest {

    private DelayScheduler scheduler;

    @AfterEach
    void tearDown() {
        if (scheduler != null) {
            scheduler.shutdown();
        }
    }

    @Test
    void scheduleFiresAfterDelay() throws InterruptedException {
        scheduler = DelayScheduler.forTest(4, 4);
        CountDownLatch fired = new CountDownLatch(1);
        long start = System.nanoTime();

        DelayResult result = scheduler.schedule(150, fired::countDown);
        assertThat(result).isInstanceOf(DelayResult.Accepted.class);

        assertThat(fired.await(3, TimeUnit.SECONDS)).isTrue();
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);
        assertThat(elapsedMs).isGreaterThanOrEqualTo(70);
    }

    @Test
    void cancelOnAbortPreventsCallback() throws InterruptedException {
        scheduler = DelayScheduler.forTest(4, 4);
        CountDownLatch fired = new CountDownLatch(1);
        AtomicBoolean ran = new AtomicBoolean(false);

        DelayResult result =
                scheduler.schedule(
                        500,
                        () -> {
                            ran.set(true);
                            fired.countDown();
                        });
        assertThat(result).isInstanceOf(DelayResult.Accepted.class);
        DelayHandle handle = ((DelayResult.Accepted) result).handle();

        handle.cancel();

        assertThat(fired.await(800, MILLISECONDS)).isFalse();
        assertThat(ran).isFalse();
        assertThat(handle.isCancelled()).isTrue();
    }

    @Test
    void saturatedReturnsRejectedWhenPoolAndQueueFull() throws InterruptedException {
        scheduler = DelayScheduler.forTest(1, 0);
        CountDownLatch holdSlot = new CountDownLatch(1);
        scheduler.schedule(5_000, () -> holdSlot.countDown());

        // Allow the first task to acquire the sole slot.
        Thread.sleep(50);

        DelayResult second = scheduler.schedule(50, () -> {});
        assertThat(second).isInstanceOf(DelayResult.Rejected.class);

        holdSlot.countDown();
    }

    @Test
    void enqueueDoesNotBlockCallerThread() {
        scheduler = DelayScheduler.forTest(1, 8);
        long start = System.nanoTime();
        scheduler.schedule(2_000, () -> {});
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);
        assertThat(elapsedMs).isLessThan(200);
    }
}
