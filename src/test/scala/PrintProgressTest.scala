import ai.nixiesearch.hnscrape.PrintProgress
import cats.effect.IO
import cats.effect.unsafe.implicits.global
import fs2.Stream
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.duration.*

class PrintProgressTest extends AnyFlatSpec with Matchers {
  it should "render progress with a rate of the last interval and an eta of the whole run" in {
    // 2500 items in the last 5s is 500 rps, but 250k items in 1000s is 250 rps on average: 750k more take 3000s
    val line = PrintProgress.render("items", 250000, 1000000, 2500, 5.seconds, 1000.seconds)
    line shouldBe "processed 250000/1000000 items (25.0%), 500 rps, eta 50m 0s"
  }

  it should "not guess an eta when nothing is processed yet" in {
    val line = PrintProgress.render("items", 0, 1000, 0, 5.seconds, 5.seconds)
    line shouldBe "processed 0/1000 items (0.0%), 0 rps, eta n/a"
  }

  it should "report a stalled stream as zero rps, and still give an eta" in {
    val line = PrintProgress.render("items", 500, 1000, 0, 5.seconds, 10.seconds)
    line shouldBe "processed 500/1000 items (50.0%), 0 rps, eta 10s"
  }

  it should "render a finished and an empty run" in {
    PrintProgress.render("items", 1000, 1000, 10, 5.seconds, 100.seconds) should endWith("(100.0%), 2 rps, eta 0s")
    PrintProgress.render("items", 0, 0, 0, 5.seconds, 5.seconds) should endWith("(100.0%), 0 rps, eta 0s")
  }

  it should "render a summary" in {
    val line = PrintProgress.renderSummary("items", 9629947, 18720.seconds)
    line shouldBe "processed 9629947 items in 5h 12m, 514 rps avg"
  }

  it should "format durations" in {
    PrintProgress.formatDuration(0.seconds) shouldBe "0s"
    PrintProgress.formatDuration(45.seconds) shouldBe "45s"
    PrintProgress.formatDuration(750.seconds) shouldBe "12m 30s"
    PrintProgress.formatDuration(16380.seconds) shouldBe "4h 33m"
    PrintProgress.formatDuration(30.hours) shouldBe "30h 0m"
  }

  it should "pass the elements through as is" in {
    val result = Stream
      .range(0, 1000)
      .covary[IO]
      .through(PrintProgress.tap("numbers", total = 1000))
      .compile
      .toList
      .unsafeRunSync()
    result shouldBe (0 until 1000).toList
  }

  it should "log on a timer while the stream is running" in {
    val result = Stream
      .range(0, 5)
      .covary[IO]
      .metered(50.millis)
      .through(PrintProgress.tap("numbers", total = 5, every = 100.millis))
      .compile
      .toList
      .unsafeRunSync()
    result shouldBe List(0, 1, 2, 3, 4)
  }
}
