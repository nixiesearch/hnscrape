package ai.nixiesearch.hnscrape

import ai.nixiesearch.hnscrape.ArgsParser.Args
import cats.effect.IO
import fs2.Stream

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
      .through(PrintProgress.tap("items"))
      .parEvalMapUnordered(args.workers)(id =>
        // a failed request goes back to the queue, a missing item (None) is skipped
        api.item(id).handleErrorWith(e => queue.offer(id).map(_ => None))
      )
      .flatMap(op => Stream.fromOption(op))
      .through(RollingJsonSink.write(Paths.get(args.dir), args.batch))
      .compile
      .drain
  } yield {}
}
