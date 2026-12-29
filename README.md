# A simple multi-threaded HN API scraper

A concurrent parse to scrape [HN API](https://github.com/HackerNews/API).

## Features

* Heavily concurrent: written using [Scala Fs2 Streams](https://fs2.io)
* Can resume after failure: scans the output dir for already fetched items on start.
* Error handling and timeouts supported: failed tasks are rescheduled into the queue.

We run this scraper regularly and upload dumps to the Huggingface dataset repo: [nixiesearch/hackernews-comments](https://huggingface.co/datasets/nixiesearch/hackernews-comments)

## Usage

The `hnscrape` cli tool supports the following arguments:

```
INFO ai.nixiesearch.hnscrape.ArgsParser -- 
  -b, --batch-size  <arg>   On disk file chunk size, events# (optional,
                            default=1048576)
  -d, --dir  <arg>          An output directory for JSONL dumps
  -f, --from  <arg>         A numeric id to start scraping from (optional,
                            default=1)
  -t, --to  <arg>           A numeric id to scrape till, exclusive (optional,
                            default=current max item id + 1)
  -w, --workers  <arg>      Number of concurrent scraping threads to spawn
                            (optional, default=32)
  -h, --help                Show help message
```

Get the `hnscrape.jar` from the releases page, and then start it with:
```shell
java -jar hnscrape.jar --dir /tmp/out 
```

and it will start scraping.

## Resuming and incremental runs

On start `hnscrape` reads every file in the output directory and skips the ids it already holds, so the directory should contain nothing but its own `.jsonl.zst` dumps.

* To continue after a crash, run the same command again.
* A request which fails is put back into the queue, but a failure of one of the very last requests can be missed. Run the same command once more after it finishes: it is done when it logs `added 0 docs to the queue`.
* To add only new items to an existing dump, pass `--from` with the first id you do not have yet.

## Output format

`hnscrape` stores raw API responses without any processing:
```json
{
  "by": "pg",
  "descendants": 0,
  "id": 16,
  "score": 11,
  "time": 1160423503,
  "title": "Feld: Question Regarding NDAs",
  "type": "story",
  "url": "http://www.feld.com/blog/archives/001979.html"
}
```

See official [HN API spec](https://github.com/HackerNews/API) for more details on the JSON format.

## Speed and limits

HN API has no concurrency and rate limits, so with 64 concurrent threads it's possible to reach the scraping speed of 500 items/sec. With this speed it's possible to download 42M items within 24 hours.

## License

Apache 2.0