#!/usr/bin/env python3
"""Merge exported labeler JSON files into <dir>/labels.json.

Usage: python3 -I merge_labels.py <experiment dir> <export1.json> [export2.json ...]
Existing 12/11 labels are never overwritten. When two people disagree on a new image,
it is recorded as UNKNOWN and listed in conflicts.txt for the team to resolve.
"""
import json
import sys
from pathlib import Path

root = Path(sys.argv[1])
labels = json.loads((root / "labels.json").read_text(encoding="utf-8"))
new = {}
for path in sys.argv[2:]:
    for case, urls in json.loads(Path(path).read_text(encoding="utf-8")).items():
        for url, label in urls.items():
            new.setdefault((case, url), set()).add(label)
added = conflicts = 0
lines = []
for (case, url), votes in sorted(new.items()):
    if url in labels.get(case, {}):
        continue
    if len(votes) == 1:
        labels.setdefault(case, {})[url] = next(iter(votes))
    else:
        labels.setdefault(case, {})[url] = "UNKNOWN"
        conflicts += 1
        lines.append(f"{case}\t{url}\t{'/'.join(sorted(votes))}")
    added += 1
(root / "labels.json").write_text(json.dumps(labels, ensure_ascii=False, indent=2), encoding="utf-8")
(root / "conflicts.txt").write_text("\n".join(lines) + ("\n" if lines else ""), encoding="utf-8")
print(f"added {added} labels, {conflicts} conflicts recorded as UNKNOWN (see conflicts.txt)")
