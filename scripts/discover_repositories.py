#!/usr/bin/env python3
"""Discover candidate repositories by GitHub topic (metadata only).

Searches public GitHub topics, deduplicates results, and writes a CSV
catalog for human review. This script never clones or installs anything.
Re-running it refreshes the catalog; counts in docs are taken from the
generated CSV, never invented.

Usage:
    GH_TOKEN=... python3 scripts/discover_repositories.py \
        --output docs/REPOSITORY_CATALOG.csv --max-pages 2
"""

import argparse
import csv
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

TOPICS = [
    "ai-agents", "agentic-ai", "agent-framework", "agent-skills", "mcp",
    "mcp-server", "llm", "rag", "local-llm", "automation", "self-hosted",
    "open-source-alternatives", "topics", "voice-assistant",
    "computer-vision", "ai-coding-assistant", "workflow-automation",
    "devops", "cybersecurity", "android", "machine-learning",
    "ecommerce", "trading", "seo", "video-editing", "model-context-protocol",
]

FIELDS = [
    "full_name", "url", "description", "license_spdx", "stars",
    "forks", "open_issues", "pushed_at", "archived", "topics",
    "language", "status",
]


def fetch_json(url: str, token: str) -> dict:
    headers = {
        "Accept": "application/vnd.github+json",
        "User-Agent": "jarvis-catalog-discovery",
    }
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def discover(token: str, max_pages: int) -> dict[str, dict]:
    found: dict[str, dict] = {}
    for topic in TOPICS:
        for page in range(1, max_pages + 1):
            query = urllib.parse.urlencode(
                {"q": f"topic:{topic}", "sort": "stars", "order": "desc",
                 "per_page": 100, "page": page}
            )
            url = f"https://api.github.com/search/repositories?{query}"
            try:
                data = fetch_json(url, token)
            except urllib.error.HTTPError as exc:
                if exc.code == 403:
                    print(f"rate-limited at topic={topic} page={page}; waiting 20s",
                          file=sys.stderr)
                    time.sleep(20)
                    try:
                        data = fetch_json(url, token)
                    except Exception as retry_exc:  # noqa: BLE001
                        print(f"skip {topic} p{page}: {retry_exc}", file=sys.stderr)
                        break
                else:
                    print(f"skip {topic} p{page}: {exc}", file=sys.stderr)
                    break
            except Exception as exc:  # noqa: BLE001
                print(f"skip {topic} p{page}: {exc}", file=sys.stderr)
                break
            items = data.get("items", [])
            if not items:
                break
            for item in items:
                name = item.get("full_name", "")
                if not name:
                    continue
                entry = found.setdefault(name, {"topics": set()})
                entry.update(
                    {
                        "full_name": name,
                        "url": item.get("html_url", ""),
                        "description": (item.get("description") or "").replace("\n", " ")[:300],
                        "license_spdx": ((item.get("license") or {}).get("spdx_id") or "UNKNOWN"),
                        "stars": item.get("stargazers_count", 0),
                        "forks": item.get("forks_count", 0),
                        "open_issues": item.get("open_issues_count", 0),
                        "pushed_at": item.get("pushed_at", ""),
                        "archived": str(bool(item.get("archived"))).lower(),
                        "language": item.get("language") or "",
                        "status": "candidate-needs-review",
                    }
                )
                entry["topics"].add(topic)
            time.sleep(0.3)
    return found


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", default="docs/REPOSITORY_CATALOG.csv")
    parser.add_argument("--max-pages", type=int, default=2)
    args = parser.parse_args()

    token = os.environ.get("GH_TOKEN", "")
    found = discover(token, args.max_pages)
    rows = sorted(found.values(), key=lambda r: r["stars"], reverse=True)

    os.makedirs(os.path.dirname(args.output) or ".", exist_ok=True)
    with open(args.output, "w", newline="", encoding="utf-8") as handle:
        writer = csv.DictWriter(handle, fieldnames=FIELDS)
        writer.writeheader()
        for row in rows:
            out = dict(row)
            out["topics"] = ";".join(sorted(row["topics"]))
            writer.writerow({key: out.get(key, "") for key in FIELDS})

    print(f"unique repositories: {len(rows)} -> {args.output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
