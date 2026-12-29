import ai.nixiesearch.hnscrape.ArgsParser
import ai.nixiesearch.hnscrape.ArgsParser.Args
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import cats.effect.unsafe.implicits.global

class ArgsParserTest extends AnyFlatSpec with Matchers {
  it should "parse args" in {
    val args = ArgsParser
      .parse(List("--workers", "1", "--dir", "foo", "--from", "1", "--to", "100", "--batch-size", "1000"))
      .unsafeRunSync()
    args shouldBe Args(1, "foo", 1, Some(100), 1000)
  }
  it should "leave the upper bound empty when --to is not set" in {
    val args = ArgsParser.parse(List("--dir", "foo")).unsafeRunSync()
    args shouldBe Args(32, "foo", 1, None, 1024 * 1024)
  }
}
