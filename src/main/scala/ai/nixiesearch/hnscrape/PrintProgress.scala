package ai.nixiesearch.hnscrape

import cats.effect.{IO, Ref}
import fs2.{Pipe, Stream}

import java.util.Locale
import scala.concurrent.duration.*

object PrintProgress extends Logging {

  /** A periodic progress line. The rate covers the last interval only, so it shows what is happening right now. The ETA
    * is based on the average rate since the start, so it does not jump around with each interval.
    */
  def render(
      suffix: String,
      done: Long,
      total: Long,
      intervalDone: Long,
      interval: FiniteDuration,
      elapsed: FiniteDuration
  ): String = {
    val percent = if (total > 0) 100.0 * done / total else 100.0
    val eta =
      if (done >= total) "0s"
      else if (done <= 0 || elapsed.toMillis <= 0) "n/a"
      else formatDuration(((total - done) * elapsed.toMillis / done).millis)
    s"processed $done/$total $suffix (${"%.1f".formatLocal(Locale.ROOT, percent)}%), " +
      s"${rate(intervalDone, interval)} rps, eta $eta"
  }

  /** The last line, printed once when the stream is over. */
  def renderSummary(suffix: String, done: Long, elapsed: FiniteDuration): String =
    s"processed $done $suffix in ${formatDuration(elapsed)}, ${rate(done, elapsed)} rps avg"

  def rate(count: Long, duration: FiniteDuration): Long =
    if (duration.toNanos <= 0) 0L else math.round(count * 1e9 / duration.toNanos)

  def formatDuration(duration: FiniteDuration): String = {
    val seconds = duration.toSeconds
    if (seconds < 60) s"${seconds}s"
    else if (seconds < 3600) s"${seconds / 60}m ${seconds % 60}s"
    else s"${seconds / 3600}h ${(seconds % 3600) / 60}m"
  }

  /** Counts the elements passing through, and logs the progress on a timer: a stalled stream is reported as 0 rps
    * instead of going silent.
    */
  def tap[T](suffix: String, total: Long, every: FiniteDuration = 5.seconds): Pipe[IO, T, T] = input =>
    Stream.eval(IO.monotonic.product(Ref.of[IO, Long](0L))).flatMap { case (start, counter) =>
      val snapshot = IO.monotonic.product(counter.get)
      val ticks = Stream
        .awakeEvery[IO](every)
        .evalMap(_ => snapshot)
        .zipWithPrevious
        .evalMap { case (previous, (now, done)) =>
          val (previousTime, previousDone) = previous.getOrElse((start, 0L))
          info(render(suffix, done, total, done - previousDone, now - previousTime, now - start))
        }
      val summary = snapshot.flatMap { case (now, done) => info(renderSummary(suffix, done, now - start)) }
      input.chunks
        .evalTap(chunk => counter.update(_ + chunk.size))
        .unchunks
        .concurrently(ticks)
        .onFinalize(summary)
    }
}
