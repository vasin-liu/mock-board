package com.mockboard.dispatch;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Stub placeholder for RED tests — replaced in plan 06-01 Task 2.
 */
@Component
public class DelayScheduler {

  @SuppressWarnings("unused")
  public DelayScheduler(
      @Value("${mock.delay.pool-size:64}") int poolSize,
      @Value("${mock.delay.queue-capacity:256}") int queueCapacity) {}

  public DelayResult schedule(long delayMs, Runnable onFire) {
    return new DelayResult.Rejected();
  }

  public void shutdown() {}
}
