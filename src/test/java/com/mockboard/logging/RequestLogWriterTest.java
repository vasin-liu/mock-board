package com.mockboard.logging;

import com.mockboard.domain.RenderFailureKind;
import com.mockboard.domain.RequestLog;
import com.mockboard.dispatch.RequestSnapshotCapture;
import com.mockboard.repository.RequestLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * LOG-03 — bounded queue enqueue, batch flush, and drop-new semantics (D-18).
 */
@ExtendWith(MockitoExtension.class)
class RequestLogWriterTest {

    @Mock
    RequestLogRepository repository;

    @Captor
    ArgumentCaptor<List<RequestLog>> batchCaptor;

    private RequestLogWriter writer;

    @AfterEach
    void tearDown() {
        if (writer != null) {
            writer.shutdown();
        }
    }

    @Test
    void enqueueNeverBlocks() throws InterruptedException {
        writer = RequestLogWriter.forTest(repository, 2, 50, 60_000, 10_000);
        CountDownLatch holdFlush = new CountDownLatch(1);
        when(repository.saveAll(anyList())).thenAnswer(inv -> {
            holdFlush.await(5, TimeUnit.SECONDS);
            return inv.getArgument(0);
        });
        lenient().when(repository.count()).thenReturn(0L);

        assertThat(writer.enqueue(sampleEvent("/blocked-1"))).isTrue();
        Thread.sleep(50);

        for (int i = 2; i <= 10; i++) {
            long start = System.nanoTime();
            writer.enqueue(sampleEvent("/blocked-" + i));
            long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);
            assertThat(elapsedMs).isLessThan(200);
        }
        holdFlush.countDown();
    }

    @Test
    void batchFlushPersistsRows() throws InterruptedException {
        writer = RequestLogWriter.forTest(repository, 8, 2, 200, 10_000);
        when(repository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.count()).thenReturn(0L);

        writer.enqueue(sampleEvent("/batch-a"));
        writer.enqueue(sampleEvent("/batch-b"));

        assertThat(pollUntilSaved(3_000)).isTrue();
        verify(repository, atLeastOnce()).saveAll(batchCaptor.capture());

        List<RequestLog> saved = batchCaptor.getAllValues().stream()
                .flatMap(List::stream)
                .toList();
        assertThat(saved).hasSizeGreaterThanOrEqualTo(2);
        assertThat(saved.stream().map(RequestLog::getNormalizedPath))
                .contains("/batch-a", "/batch-b");
    }

    @Test
    void queueFullDropsIncrementCounterWithoutBlocking() throws InterruptedException {
        writer = RequestLogWriter.forTest(repository, 1, 50, 60_000, 10_000);
        CountDownLatch holdFlush = new CountDownLatch(1);
        when(repository.saveAll(anyList())).thenAnswer(inv -> {
            holdFlush.await(5, TimeUnit.SECONDS);
            return inv.getArgument(0);
        });
        when(repository.count()).thenReturn(0L);

        assertThat(writer.enqueue(sampleEvent("/drop-1"))).isTrue();
        Thread.sleep(50);

        assertThat(writer.enqueue(sampleEvent("/drop-2"))).isTrue();

        long start = System.nanoTime();
        assertThat(writer.enqueue(sampleEvent("/drop-3"))).isFalse();
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isLessThan(200);
        assertThat(writer.droppedCount()).isGreaterThanOrEqualTo(1);
        holdFlush.countDown();
    }

    @Test
    void toEntityMapsSnapshotPayloadWhenPresent() throws InterruptedException {
        writer = RequestLogWriter.forTest(repository, 8, 1, 100, 10_000);
        when(repository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.count()).thenReturn(0L);

        RequestSnapshotPayload snapshot =
                new RequestSnapshotPayload(
                        Map.of("q", List.of("1")),
                        Map.of("authorization", RequestSnapshotCapture.REDACT_SENTINEL),
                        "{\"id\":1}",
                        true,
                        false);
        CallLogEvent event =
                new CallLogEvent(
                        Instant.now(),
                        "POST",
                        "/snap-map",
                        200,
                        LogOutcome.MATCHED,
                        5L,
                        "127.0.0.1",
                        UUID.randomUUID(),
                        "b1",
                        1L,
                        8,
                        false,
                        "application/json",
                        12,
                        null,
                        false,
                        false,
                        null,
                        null,
                        "summary",
                        null,
                        snapshot);

        writer.enqueue(event);
        assertThat(pollUntilSaved(3_000)).isTrue();
        verify(repository, atLeastOnce()).saveAll(batchCaptor.capture());

        RequestLog saved =
                batchCaptor.getAllValues().stream()
                        .flatMap(List::stream)
                        .filter(r -> "/snap-map".equals(r.getNormalizedPath()))
                        .findFirst()
                        .orElseThrow();
        assertThat(saved.isRequestSnapshotPresent()).isTrue();
        assertThat(saved.isRequestSnapshotTruncated()).isFalse();
        assertThat(saved.getRequestQuery()).containsEntry("q", List.of("1"));
        assertThat(saved.getRequestHeaders())
                .containsEntry("authorization", RequestSnapshotCapture.REDACT_SENTINEL);
        assertThat(saved.getRequestBodyText()).isEqualTo("{\"id\":1}");
    }

    @Test
    void toEntityLeavesSnapshotColumnsEmptyWhenPayloadNull() throws InterruptedException {
        writer = RequestLogWriter.forTest(repository, 8, 1, 100, 10_000);
        when(repository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.count()).thenReturn(0L);

        writer.enqueue(sampleEvent("/no-snap"));
        assertThat(pollUntilSaved(3_000)).isTrue();
        verify(repository, atLeastOnce()).saveAll(batchCaptor.capture());

        RequestLog saved =
                batchCaptor.getAllValues().stream()
                        .flatMap(List::stream)
                        .filter(r -> "/no-snap".equals(r.getNormalizedPath()))
                        .findFirst()
                        .orElseThrow();
        assertThat(saved.isRequestSnapshotPresent()).isFalse();
        assertThat(saved.isRequestSnapshotTruncated()).isFalse();
        assertThat(saved.getRequestQuery()).isNull();
        assertThat(saved.getRequestHeaders()).isNull();
        assertThat(saved.getRequestBodyText()).isNull();
    }

    private boolean pollUntilSaved(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                verify(repository, atLeastOnce()).saveAll(anyList());
                return true;
            } catch (AssertionError ignored) {
                Thread.sleep(50);
            }
        }
        return false;
    }

    /**
     * Wave 2 (20-03) CallLogEvent fixture inventory (D-06) — every ctor site that must gain
     * a nested {@code RequestSnapshotPayload snapshot} (null when capture disabled):
     * <ul>
     *   <li>{@code MockDispatchFilter.finalizeLog} — production enqueue path</li>
     *   <li>{@link #sampleEvent} — this writer unit fixture</li>
     *   <li>{@code com.mockboard.logging.RequestLogIT} — four {@code new CallLogEvent(...)} ctors</li>
     * </ul>
     */
    private static CallLogEvent sampleEvent(String path) {
        return new CallLogEvent(
                Instant.now(),
                "GET",
                path,
                200,
                LogOutcome.MATCHED,
                5L,
                "127.0.0.1",
                UUID.randomUUID(),
                "branch-1",
                1L,
                0,
                false,
                "application/json",
                12,
                null,
                false,
                false,
                null,
                null,
                        "matched summary",
                new AttributionPayload(
                        null,
                        "scoring",
                        "精确",
                        List.of(),
                        List.of(),
                        null,
                        false,
                        1L),
                null);
    }
}
