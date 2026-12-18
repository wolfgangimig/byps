package byps.test;
/* USE THIS FILE ACCORDING TO THE COPYRIGHT RULES IN LICENSE.TXT WHICH IS PART OF THE SOURCE CODE PACKAGE */
import static org.junit.Assert.assertSame;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;

import byps.BMessage;
import byps.BMessageHeader;
import byps.BWire;
import byps.http.HWireClientR;

/**
 * Tests for class HWireClientR.
 */
public class TestHWireClientR {

  /**
   * Verifies that a reverse callback reaches the first HTTP long poll when the two arrive
   * concurrently, without relying on a subsequent request to trigger delivery.
   *
   * <p>Without an atomic handoff, the sender and receiver can both find the other queue empty
   * and then enqueue their own work. The callback remains undelivered even though a long poll
   * is available, and it can time out if no further long poll arrives.
   *
   * <p>Each iteration uses a fresh wire with empty queues. A barrier starts the send and receive
   * operations together on separate threads. Once both operations return, the test checks that
   * the long poll received the exact callback sent in that iteration. Repeating the scenario
   * exercises different thread interleavings.
   *
   * @throws Exception if synchronization fails or the sender thread reports a failure
   * 
   * BYPS-99
   */
  @Test // 0.7s
  public void testConcurrentSendAndLongPoll() throws Exception {
    // Prepare distinct message IDs so the long poll is not treated as a reply to the callback.
    final int iterations = 10_000;
    BMessage callback = message(1);
    BMessage longPoll = message(0);

    // Share the current wire and use one barrier to coordinate the start and end of each attempt.
    AtomicReference<HWireClientR> currentWire = new AtomicReference<>();
    CyclicBarrier barrier = new CyclicBarrier(2);
    ExecutorService sender = Executors.newSingleThreadExecutor();

    try {
      // Run the send side on a separate thread and keep it in step with the receiving test thread.
      Future<?> sent = sender.submit(() -> {
        for (int i = 0; i < iterations; i++) {
          barrier.await(5, TimeUnit.SECONDS);
          currentWire.get().send(callback, (result, error) -> {});
          barrier.await(5, TimeUnit.SECONDS);
        }
        return null;
      });

      // Run the long-poll side on the test thread and check each handoff independently.
      for (int i = 0; i < iterations; i++) {
        // Publish a fresh wire so a poll or callback from a previous attempt cannot affect this one.
        HWireClientR wire = new HWireClientR(new BWire(BWire.FLAG_DEFAULT));
        currentWire.set(wire);
        CompletableFuture<BMessage> delivered = new CompletableFuture<>();

        // Release both sides together and capture what the first long poll receives.
        barrier.await(5, TimeUnit.SECONDS);
        wire.recvLongPoll(longPoll, (request, error) -> {
          if (error == null) {
            delivered.complete(request);
          } else {
            delivered.completeExceptionally(error);
          }
        });

        // Wait for both operations to return, then verify delivery without sending another poll.
        barrier.await(5, TimeUnit.SECONDS);
        assertSame("Callback was not delivered on iteration " + i, callback, delivered.getNow(null));
      }

      // Propagate any failure that occurred in the sender thread.
      sent.get(5, TimeUnit.SECONDS);
    } finally {
      // Stop the sender even if an assertion fails while it is waiting at the barrier.
      sender.shutdownNow();
    }
  }

  private static BMessage message(long id) {
    BMessageHeader header = new BMessageHeader();
    header.messageId = id;
    return new BMessage(header, null, null);
  }
}
