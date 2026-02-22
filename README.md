# threads

An archive of notable X (Twitter) threads.

## Directory Layout

```
articles/               ← archived X articles as markdown files
conversations/          ← archived threads as markdown files
tools/
└── conversation-archiver/   ← Clojure tool that fetches and renders threads and articles
```

## Archived Threads

Markdown files in `conversations/` are named:

```
YYYY-MM-DD_@handle_<root-tweet-id>.md
```

Each file contains the full thread in chronological order, with author handles, timestamps, and tweet text.

## Archived Articles

Markdown files in `articles/` are named:

```
YYYY-MM-DD_@handle_<article-id>.md
```

Each file contains the article title, author handle, timestamp, source URL, and full article body.

## Tooling

See [`tools/conversation-archiver/README.md`](tools/conversation-archiver/README.md) for setup and usage instructions.
