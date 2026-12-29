import ai.nixiesearch.hnscrape.ArgsParser.Args
import ai.nixiesearch.hnscrape.{HNAPI, Item, Scraper}
import cats.effect.IO
import cats.effect.unsafe.implicits.global
import com.github.luben.zstd.ZstdInputStream
import io.circe.parser.*
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.io.FileInputStream
import java.nio.file.{Files, Path}
import scala.concurrent.duration.*
import scala.jdk.CollectionConverters.*
import scala.util.Using

/** An end-to-end run of the scraper against the live HN API on a tiny id range. */
class SmokeTest extends AnyFlatSpec with Matchers {
  val workers   = 8
  val batchSize = 64
  val dir: Path = Files.createTempDirectory("hnscrape-smoke")

  def scrape(dir: Path, from: Int, to: Int): Unit =
    HNAPI
      .create()
      .use(api => Scraper.run(Args(workers, dir.toString, from, Some(to), batchSize), api))
      .timeout(2.minutes)
      .unsafeRunSync()

  def fileNames(dir: Path): List[String] =
    Using.resource(Files.list(dir))(_.iterator().asScala.map(_.getFileName.toString).toList.sorted)

  def scrapedIds(dir: Path): List[Int] = for {
    name <- fileNames(dir)
    text = Using.resource(new ZstdInputStream(new FileInputStream(dir.resolve(name).toFile)))(in =>
      new String(in.readAllBytes())
    )
    line <- text.split('\n').toList if line.nonEmpty
  } yield {
    decode[Item](line).fold(err => fail(s"cannot decode '$line' from $name", err), _.id)
  }

  it should "scrape a range of ids into zstd-compressed jsonl files" in {
    scrape(dir, from = 1, to = 201)
    val names = fileNames(dir)
    names.size shouldBe 4 // 200 items in batches of 64
    all(names) should fullyMatch regex """items_\d{8}_\d{8}_\d+\.jsonl\.zst"""
    scrapedIds(dir).sorted shouldBe (1 to 200).toList
  }

  it should "resume without fetching already scraped ids again" in {
    val before = fileNames(dir)
    scrape(dir, from = 1, to = 201)
    fileNames(dir) shouldBe before
  }

  it should "only fetch the missing ids when the range grows" in {
    scrape(dir, from = 1, to = 211)
    scrapedIds(dir).sorted shouldBe (1 to 210).toList
  }

  it should "terminate on ids which do not exist yet" in {
    val empty = Files.createTempDirectory("hnscrape-smoke-empty")
    val maxid = HNAPI.create().use(_.maxitem()).unsafeRunSync()
    scrape(empty, from = maxid + 1000000, to = maxid + 1000010)
    fileNames(empty) shouldBe Nil
  }
}
