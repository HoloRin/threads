# conversation-archiver

A Clojure CLI tool that fetches X (Twitter) threads and articles and writes them to clean markdown files.

- **Threads** — provide the URL of the **last tweet** in a thread; the tool walks backward up the reply chain to the root and produces a chronologically-ordered markdown file in `conversations/`.
- **Articles** — provide the URL of an X article (`https://x.com/{user}/article/{id}`); the tool fetches the full long-form content and produces a markdown file in `articles/`.

## Prerequisites

- **JDK 11+** — required by the hato HTTP client (wraps JDK's native `HttpClient`)
- **Clojure CLI** (`clojure`) — install from [clojure.org/guides/install_clojure](https://clojure.org/guides/install_clojure)
- **X API bearer token** — free tier from [developer.x.com](https://developer.x.com)

## Obtaining an X API Bearer Token

1. Sign in at [developer.x.com](https://developer.x.com) and create a project + app.
2. Under your app's **Keys and Tokens** tab, generate a **Bearer Token**.
3. Copy the token — it starts with `AAAAAAAAAAAAAAAAAAAAAA...`.

No user authentication (OAuth) is required. The bearer token grants read-only access to public tweets.

## Setup

```bash
export X_BEARER_TOKEN="AAAAAAAAAAAAAAAAAAAAAxxxxxxxx..."
```

Add this to your shell profile (e.g. `~/.zshrc`) to avoid re-entering it each session.

## Usage

### Archive a thread

Run from the `tools/conversation-archiver/` directory:

```bash
cd tools/conversation-archiver
clojure -M -m archiver.core <url>
```

where `<url>` is the URL of the **last tweet** in the thread. Example:

```bash
clojure -M -m archiver.core https://x.com/grok/status/202529025652680336
```

### Archive an article

```bash
cd tools/conversation-archiver
clojure -M -m archiver.article <url>
```

where `<url>` is the URL of the X article. Example:

```bash
clojure -M -m archiver.article https://x.com/kuryloski_rin/article/2024982677988749806
```

## Output

### Threads

The tool writes a markdown file to the repo's `conversations/` directory:

```
conversations/YYYY-MM-DD_@handle_<root-tweet-id>.md
```

- **Date** — the date of the root (first) tweet
- **Handle** — the author of the root tweet
- **Root tweet ID** — the ID of the first tweet in the thread

### Articles

The tool writes a markdown file to the repo's `articles/` directory:

```
articles/YYYY-MM-DD_@handle_<article-id>.md
```

- **Date** — the publication date of the article
- **Handle** — the author's handle
- **Article ID** — the article ID from the URL

## Markdown Format

### Thread format

```markdown
# Thread by @handle

_Archived from https://x.com/handle/status/123456789_

---

**@handle** · 2025-01-15T14:32:10.000Z

First tweet text.

---

**@handle** · 2025-01-15T14:33:22.000Z

Reply text.

---
```

### Article format

```markdown
# Article title here

**@handle** · 2026-02-20T10:00:00.000Z

_Archived from https://x.com/handle/article/ID_

---

Full article body text here, potentially spanning multiple paragraphs.
```

## Error Handling

| Situation | Behavior |
|---|---|
| `X_BEARER_TOKEN` not set | Prints message to stderr, exits 1 |
| HTTP 429 rate limit hit | Prints rate-limit reset time, exits 1 |
| HTTP 404 tweet not found | Prints tweet ID, exits 1 |
| Other HTTP error | Prints status code + body, exits 1 |
| Wrong number of arguments | Prints usage, exits 1 |
