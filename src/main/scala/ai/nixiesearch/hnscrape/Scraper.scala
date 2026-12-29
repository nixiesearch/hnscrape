package ai.nixiesearch.hnscrape

import ai.nixiesearch.hnscrape.ArgsParser.Args
import cats.effect.IO

import java.nio.file.Paths

object Scraper extends Logging {
  def run(args: Args, api: HNAPI): IO[Unit] = for {
    // the upper bound is exclusive, so the default has to include the max item itself
    to    <- args.to.fold(api.maxitem().map(_ + 1))(IO.pure)
    _     <- info(s"scraping ids from ${args.from} till $to (exclusive) to ${args.dir}")
    queue <- WorkQueue.create(Paths.get(args.dir), args.workers, args.from, to)
    _ <- queue
      .stream()
      .chunkN(64)
      .unchunks
      .parEvalMapUnordered(args.workers)(id =>
        // the outer None is a failed request: the id goes back to the queue, and is not done yet
        api.item(id).map(Option.apply).handleErrorWith(e => queue.offer(id).map(_ => None))
      )
      .unNone
      // an id is done when it is either fetched, or known to be missing (the inner None)
      .through(PrintProgress.tap("items", total = queue.size))
      .unNone
      .through(RollingJsonSink.write(Paths.get(args.dir), args.batch))
      .compile
      .drain
  } yield {}
}
