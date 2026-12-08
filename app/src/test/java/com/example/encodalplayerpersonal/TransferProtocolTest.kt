package com.example.encodalplayerpersonal

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.encodalplayerpersonal.transfer.FileReceiver
import com.example.encodalplayerpersonal.transfer.FileSender
import com.example.encodalplayerpersonal.transfer.SendItem
import com.example.encodalplayerpersonal.transfer.TransferPausedException
import com.example.encodalplayerpersonal.transfer.TransferProtocol
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TransferProtocolTest {

  private fun sha256(file: File): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buf = ByteArray(64 * 1024)
      while (true) {
        val n = input.read(buf)
        if (n <= 0) break
        digest.update(buf, 0, n)
      }
    }
    return digest.digest()
  }

  private fun createDeterministicFile(dir: File, name: String, sizeBytes: Int): File {
    val file = File(dir, name)
    file.outputStream().use { out ->
      val chunk = ByteArray(64 * 1024)
      var remaining = sizeBytes
      var seed = 17
      while (remaining > 0) {
        val n = minOf(chunk.size, remaining)
        for (i in 0 until n) {
          seed = (seed * 1103515245 + 12345)
          chunk[i] = (seed ushr 16).toByte()
        }
        out.write(chunk, 0, n)
        remaining -= n
      }
    }
    return file
  }

  @Test
  fun `parallel multipart v2 transfer matches source byte for byte`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val workDir = File(context.cacheDir, "test_v2_parallel_${System.nanoTime()}").apply { mkdirs() }
    val destDir = File(workDir, "dest").apply { mkdirs() }
    val srcFile = createDeterministicFile(workDir, "sample_9mb.bin", 9 * 1024 * 1024)
    val completedLatch = CountDownLatch(1)
    val savedFileRef = AtomicReference<File?>()

    val receiver =
      FileReceiver(
        context = context,
        pin = "4242",
        destinationRoot = destDir,
        listener =
          object : FileReceiver.Listener {
            override fun onFileStarted(
              key: String,
              id: Long,
              name: String,
              totalBytes: Long,
              initialReceivedBytes: Long,
              senderHost: String,
              senderName: String,
            ) = Unit

            override fun onBytesReceived(
              key: String,
              id: Long,
              totalReceivedBytes: Long,
              deltaBytes: Long,
            ) = Unit

            override fun onFilePaused(key: String, id: Long, receivedBytes: Long) = Unit

            override fun onFileCompleted(key: String, id: Long, savedUri: Uri?) {
              savedFileRef.set(savedUri?.path?.let(::File))
              completedLatch.countDown()
            }

            override fun onFileFailed(key: String, id: Long, reason: String) {
              completedLatch.countDown()
            }
          },
      )

    try {
      val port = receiver.start("ReceiverTest")
      val sender = FileSender(context)
      val item =
        SendItem(
          uri = Uri.fromFile(srcFile),
          name = srcFile.name,
          mimeType = "application/octet-stream",
          sizeBytes = srcFile.length(),
          transferId = 9001L,
        )
      val sentTotal = AtomicLong(0L)
      sender.sendItem(
        host = "127.0.0.1",
        port = port,
        pin = "4242",
        senderId = "sender-test-1",
        senderName = "TestPhone",
        item = item,
        onProgressSynced = { synced -> sentTotal.set(synced) },
        onBytesSent = { delta -> sentTotal.addAndGet(delta) },
      )
      assertTrue(completedLatch.await(10, TimeUnit.SECONDS))
      val receivedFile = savedFileRef.get()!!
      assertTrue(receivedFile.exists())
      assertEquals(srcFile.length(), receivedFile.length())
      assertArrayEquals(sha256(srcFile), sha256(receivedFile))
    } finally {
      receiver.stop()
      workDir.deleteRecursively()
    }
  }

  @Test
  fun `pause and resume transfers remaining bytes cleanly without corruption`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val workDir = File(context.cacheDir, "test_v2_resume_${System.nanoTime()}").apply { mkdirs() }
    val destDir = File(workDir, "dest").apply { mkdirs() }
    val srcFile = createDeterministicFile(workDir, "resume_10mb.bin", 10 * 1024 * 1024)
    val pausedLatch = CountDownLatch(1)
    val completedLatch = CountDownLatch(1)
    val savedFileRef = AtomicReference<File?>()

    val receiver =
      FileReceiver(
        context = context,
        pin = "7777",
        destinationRoot = destDir,
        listener =
          object : FileReceiver.Listener {
            override fun onFileStarted(
              key: String,
              id: Long,
              name: String,
              totalBytes: Long,
              initialReceivedBytes: Long,
              senderHost: String,
              senderName: String,
            ) = Unit

            override fun onBytesReceived(
              key: String,
              id: Long,
              totalReceivedBytes: Long,
              deltaBytes: Long,
            ) = Unit

            override fun onFilePaused(key: String, id: Long, receivedBytes: Long) {
              pausedLatch.countDown()
            }

            override fun onFileCompleted(key: String, id: Long, savedUri: Uri?) {
              savedFileRef.set(savedUri?.path?.let(::File))
              completedLatch.countDown()
            }

            override fun onFileFailed(key: String, id: Long, reason: String) = Unit
          },
      )

    try {
      val port = receiver.start("ResumeReceiver")
      val sender = FileSender(context)
      val item =
        SendItem(
          uri = Uri.fromFile(srcFile),
          name = srcFile.name,
          mimeType = "application/octet-stream",
          sizeBytes = srcFile.length(),
          transferId = 9002L,
        )

      val sentBeforePause = AtomicLong(0L)
      var sawPauseException = false
      try {
        sender.sendItem(
          host = "127.0.0.1",
          port = port,
          pin = "7777",
          senderId = "sender-resume-1",
          senderName = "TestPhone",
          item = item,
          onProgressSynced = { sentBeforePause.set(it) },
          onBytesSent = { delta ->
            if (sentBeforePause.addAndGet(delta) >= 2L * 1024 * 1024) {
              sender.pauseItem(item.transferId)
            }
          },
        )
      } catch (_: TransferPausedException) {
        sawPauseException = true
      }

      assertTrue("Expected pause exception", sawPauseException)
      assertTrue(pausedLatch.await(5, TimeUnit.SECONDS))

      val syncedOnResume = AtomicLong(-1L)
      sender.sendItem(
        host = "127.0.0.1",
        port = port,
        pin = "7777",
        senderId = "sender-resume-1",
        senderName = "TestPhone",
        item = item,
        onProgressSynced = { synced ->
          if (syncedOnResume.get() < 0L) syncedOnResume.set(synced)
        },
        onBytesSent = {},
      )

      assertTrue("Expected receiver to keep partial bytes", syncedOnResume.get() > 0L)
      assertTrue(completedLatch.await(10, TimeUnit.SECONDS))
      val finalFile = savedFileRef.get()!!
      assertArrayEquals(sha256(srcFile), sha256(finalFile))
    } finally {
      receiver.stop()
      workDir.deleteRecursively()
    }
  }

  @Test
  fun `group share delivers file concurrently to two receivers`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val workDir = File(context.cacheDir, "test_v2_group_${System.nanoTime()}").apply { mkdirs() }
    val destA = File(workDir, "destA").apply { mkdirs() }
    val destB = File(workDir, "destB").apply { mkdirs() }
    val srcFile = createDeterministicFile(workDir, "group_3mb.bin", 3 * 1024 * 1024)
    val latch = CountDownLatch(2)
    val savedA = AtomicReference<File?>()
    val savedB = AtomicReference<File?>()

    fun makeReceiver(dest: File, pin: String, out: AtomicReference<File?>): FileReceiver =
      FileReceiver(
        context = context,
        pin = pin,
        destinationRoot = dest,
        listener =
          object : FileReceiver.Listener {
            override fun onFileStarted(
              key: String,
              id: Long,
              name: String,
              totalBytes: Long,
              initialReceivedBytes: Long,
              senderHost: String,
              senderName: String,
            ) = Unit

            override fun onBytesReceived(
              key: String,
              id: Long,
              totalReceivedBytes: Long,
              deltaBytes: Long,
            ) = Unit

            override fun onFilePaused(key: String, id: Long, receivedBytes: Long) = Unit

            override fun onFileCompleted(key: String, id: Long, savedUri: Uri?) {
              out.set(savedUri?.path?.let(::File))
              latch.countDown()
            }

            override fun onFileFailed(key: String, id: Long, reason: String) {
              latch.countDown()
            }
          },
      )

    val recA = makeReceiver(destA, "1111", savedA)
    val recB = makeReceiver(destB, "2222", savedB)
    try {
      val portA = recA.start("DeviceA")
      val portB = recB.start("DeviceB")
      val senderA = FileSender(context)
      val senderB = FileSender(context)
      val item =
        SendItem(
          uri = Uri.fromFile(srcFile),
          name = srcFile.name,
          mimeType = "application/octet-stream",
          sizeBytes = srcFile.length(),
          transferId = 9003L,
        )

      listOf(
          async {
            senderA.sendItem("127.0.0.1", portA, "1111", "group-sender", "Phone", item, {}, {})
          },
          async {
            senderB.sendItem("127.0.0.1", portB, "2222", "group-sender", "Phone", item, {}, {})
          },
        )
        .awaitAll()

      assertTrue(latch.await(10, TimeUnit.SECONDS))
      val expectedHash = sha256(srcFile)
      assertArrayEquals(expectedHash, sha256(savedA.get()!!))
      assertArrayEquals(expectedHash, sha256(savedB.get()!!))
    } finally {
      recA.stop()
      recB.stop()
      workDir.deleteRecursively()
    }
  }

  @Test
  fun `computeParts splits large files into parallel streams and keeps small files single`() {
    val small = TransferProtocol.computeParts(1024L * 1024L)
    assertEquals(1, small.size)
    assertEquals(1024L * 1024L, small[0].length)

    val largeSize = 25L * 1024L * 1024L
    val large = TransferProtocol.computeParts(largeSize)
    assertEquals(TransferProtocol.MAX_PARALLEL_STREAMS, large.size)
    assertEquals(largeSize, large.sumOf { it.length })
    assertEquals(0L, large.first().offset)
  }
}
