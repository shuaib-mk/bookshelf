package app.q04ti.shelf.compose

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class StarterTransferTest {
 @Test fun pendingUntilDownloadCompletes()=runBlocking {
  val transfer=StarterTransfer()
  val gate=CompletableDeferred<Unit>()
  val job=launch(start=CoroutineStart.UNDISPATCHED){transfer.fetch{gate.await()}}
  assertFalse(transfer.ready)
  gate.complete(Unit)
  job.join()
  assertTrue(transfer.ready)
 }
 @Test fun cancellingWhileWaitingCannotOpenReader()=runBlocking {
  val transfer=StarterTransfer()
  val job=launch(start=CoroutineStart.UNDISPATCHED){transfer.fetch{awaitCancellation()}}
  job.cancelAndJoin()
  assertFalse(transfer.ready)
  assertFalse(transfer.failed)
 }
 @Test fun retryAfterFailure()=runBlocking {
  val transfer=StarterTransfer()
  transfer.fetch{throw IOException()}
  assertTrue(transfer.failed)
  assertFalse(transfer.ready)
  transfer.retry()
  assertFalse(transfer.failed)
  transfer.fetch{}
  assertTrue(transfer.ready)
 }
}
