#!/usr/bin/env python3
"""Read the filled PROMPTS-FOR-SECOND-MODEL.md and write plan.json for the second model.

Usage: python3 -I make_plan.py <filled.md> <old plan.json> <out plan.json>
S0 (original) and S3 stay identical to 12/11; S1/S2 become the second model's baseline/domain queries.
"""
import json
import re
import sys

filled, old_plan, out = sys.argv[1:]
text = open(filled, encoding="utf-8").read()
blocks = re.split(r"^## \d\d\. ", text, flags=re.M)[1:]
answers = {}
for b in blocks:
    head = b.splitlines()[0]
    case = head.split(" ")[0]
    arm = "baseline" if "baseline" in head else "domain"
    fences = re.findall(r"```\n(.*?)```", b, flags=re.S)
    if len(fences) < 2 or not fences[1].strip():
        sys.exit(f"missing reply for {case} {arm}")
    reply = fences[1].strip()
    m = re.search(r"\{.*\}", reply, flags=re.S)
    if not m:
        sys.exit(f"reply is not JSON for {case} {arm}: {reply[:80]}")
    query = json.loads(m.group(0)).get("query", "").strip()
    if not query:
        sys.exit(f"empty query for {case} {arm}")
    answers[case, arm] = query
plan = json.load(open(old_plan, encoding="utf-8"))
for c in plan:
    c["baseline"] = answers[c["id"], "baseline"]
    c["domain"] = answers[c["id"], "domain"]
json.dump(plan, open(out, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(f"wrote {len(plan)} cases to {out}")
