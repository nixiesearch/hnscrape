import ai.nixiesearch.hnscrape.{HNAPI, Item}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import cats.effect.unsafe.implicits.global
import io.circe.Json

class HNAPITest extends AnyFlatSpec with Matchers {
  it should "get max id" in {
    val (client, shutdown) = HNAPI.create().allocated.unsafeRunSync()
    val maxid              = client.maxitem().unsafeRunSync()
    maxid should be > 40000000
    shutdown.unsafeRunSync()
  }
  it should "get an item" in {
    val (client, shutdown) = HNAPI.create().allocated.unsafeRunSync()
    val event              = client.item(8863).unsafeRunSync()
    event.map(_.id) shouldBe Some(8863)
    shutdown.unsafeRunSync()
  }
  it should "return none for an id which does not exist yet" in {
    val (client, shutdown) = HNAPI.create().allocated.unsafeRunSync()
    val maxid              = client.maxitem().unsafeRunSync()
    val event              = client.item(maxid + 1000000).unsafeRunSync()
    event shouldBe None
    shutdown.unsafeRunSync()
  }
}
