# conversation-archiver

A Clojure CLI tool that fetches an X (Twitter) thread and writes it to a clean markdown file.

You provide the URL of the **last tweet** in a thread; the tool walks backward up the reply chain to the root and produces a chronologically-ordered markdown file in `conversations/`.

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

Run from the `tools/conversation-archiver/` directory:

```bash
cd tools/conversation-archiver
clojure -M -m archiver.core <url>
```

where `<url>` is the URL of the **last tweet** in the thread. Example:

```bash
clojure -M -m archiver.core https://x.com/grok/status/202529025652680336
```

## Output

The tool writes a markdown file to the repo's `conversations/` directory:

```
conversations/YYYY-MM-DD_@handle_<root-tweet-id>.md
```

- **Date** — the date of the root (first) tweet
- **Handle** — the author of the root tweet
- **Root tweet ID** — the ID of the first tweet in the thread

## Markdown Format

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

## Error Handling

| Situation | Behavior |
|---|---|
| `X_BEARER_TOKEN` not set | Prints message to stderr, exits 1 |
| HTTP 429 rate limit hit | Prints rate-limit reset time, exits 1 |
| HTTP 404 tweet not found | Prints tweet ID, exits 1 |
| Other HTTP error | Prints status code + body, exits 1 |
| Wrong number of arguments | Prints usage, exits 1 |
