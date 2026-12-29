package ai.nixiesearch.hnscrape

import cats.effect.{ExitCode, IO, IOApp}

object Main extends IOApp {
  override def run(args: List[String]): IO[ExitCode] = for {
    args <- ArgsParser.parse(args)
    _    <- HNAPI.create(connections = args.workers).use(api => Scraper.run(args, api))
  } yield {
    ExitCode.Success
  }
}
