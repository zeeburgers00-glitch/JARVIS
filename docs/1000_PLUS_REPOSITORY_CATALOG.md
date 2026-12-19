# 1000+ Repository Catalog — How It Was Built (2026-12-19)

**Short mein:** 1,000 se zyada unique repos ki asal list ready hai —
GitHub topic API se crawl karke `docs/REPOSITORY_CATALOG.csv` mein save
ki. Ye *candidates* hain (review baaki); install kuch bhi nahi kiya.
Ginti CSV se li gayi hai, andazay se nahi.

## Numbers (from the CSV itself)

| Slice | Count |
|---|---|
| Unique candidates discovered | **6,310** |
| Permissive license (MIT/Apache/BSD/ISC/MPL/Unlicense/CC0) + not archived | 3,855 |
| …and pushed since 2024-12-19 | 3,469 |
| …and ≥100 stars | 3,117 |

So the "1000+" target is met at the *discovery* level with margin.
The *verified-for-integration* shortlist is built per phase (license
file check + maintenance + hardware fit), see
`docs/INTEGRATION_PRIORITY.md`. License column = GitHub SPDX detection
(`NOASSERTION`/`UNKNOWN` rows must be checked manually and are treated
as **not reusable** until verified).

## Method

- Script: `scripts/discover_repositories.py` (stdlib only, metadata only,
  never clones/installs).
- Source: GitHub Search API `topic:` queries × 26 topics
  (ai-agents, agentic-ai, mcp, rag, llm, automation, self-hosted,
  voice-assistant, computer-vision, trading, seo, android, …),
  top-3 pages by stars per topic, deduplicated by `full_name`.
- Refresh anytime:
  `GH_TOKEN=... python3 scripts/discover_repositories.py --output docs/REPOSITORY_CATALOG.csv --max-pages 3`

## CSV columns

`full_name, url, description, license_spdx, stars, forks, open_issues,
pushed_at, archived, topics, language, status`
where `status` is always `candidate-needs-review` until a human phase
review promotes an entry into `docs/THIRD_PARTY_COMPONENTS.md`.

## Honesty rules applied

- GPL/AGPL rows stay *study-only* unless the owner accepts copyleft.
- Archived repos stay flagged (`archived=true`), e.g. rhasspy/piper.
- Paid SaaS and free tiers are **not** relabeled "open source" —
  see `docs/PAID_TO_OPEN_SOURCE_ALTERNATIVES.md`.
