#!/usr/bin/env python3
"""Run paired query-generation prompts through a configured model adapter."""
import argparse
import json
import random
import subprocess
import time
from pathlib import Path

PROMPTS = {
    "baseline": "Given the user's description, write one web image search query to find the target meme.",
    "trick": (
        "Write one web image search query for the described meme. Preserve the visual clues "
        "that distinguish this version: layout, characters, setting, and remembered caption. "
        "Use a known meme name or common English alias when reasonably confident. "
        "Include an appropriate meme or template term and drop generic filler. "
        "When uncertain, use the most distinctive observed clues."
    ),
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cases", type=Path, default=Path(__file__).with_name("cases.json"))
    parser.add_argument("--model", required=True, help="Exact model ID used by the adapter")
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--prepare-only", action="store_true")
    parser.add_argument("adapter", nargs=argparse.REMAINDER)
    args = parser.parse_args()
    adapter = args.adapter[1:] if args.adapter[:1] == ["--"] else args.adapter
    if not args.prepare_only and not adapter:
        parser.error("provide a model adapter command after -- or use --prepare-only")

    cases = json.loads(args.cases.read_text(encoding="utf-8"))
    jobs = [(case, arm) for case in cases for arm in PROMPTS]
    random.Random(19).shuffle(jobs)
    with args.out.open("x", encoding="utf-8") as out:
        for index, (case, arm) in enumerate(jobs, start=1):
            request = {
                "model": args.model,
                "temperature": 0,
                "system": PROMPTS[arm] + ' Return only JSON with one string field named "query".',
                "user": case["query"],
            }
            row = {"id": f"s6-{index:02d}", "case": case["id"], "arm": arm, "request": request}
            if args.prepare_only:
                row["status"] = "prepared"
            else:
                started = time.monotonic()
                try:
                    result = subprocess.run(adapter, input=json.dumps(request), text=True,
                                            capture_output=True, timeout=60, check=True)
                    query = json.loads(result.stdout)["query"]
                    if not isinstance(query, str) or not 1 <= len(query.strip()) <= 300 or "\n" in query:
                        raise ValueError("invalid query")
                    row.update(status="ok", query=query.strip())
                except (OSError, subprocess.SubprocessError, ValueError, TypeError, KeyError) as error:
                    row.update(status="error", error_type=type(error).__name__)
                row["elapsed_seconds"] = round(time.monotonic() - started, 3)
            out.write(json.dumps(row, ensure_ascii=False) + "\n")
            out.flush()


if __name__ == "__main__":
    main()
