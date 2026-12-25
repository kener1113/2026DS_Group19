#!/usr/bin/env python3
"""Seed a new Stage 6 directory with the 12/11 snapshots that can be reused.

Usage: python3 -I prepare_dir.py <old dir> <new dir>
<new dir> must already contain plan.json and query-map.json (written by a capture run without a key).
Copies: Tavily snapshots whose query text is identical (originals and meme secondaries),
per-case source pages (they depend only on the original pool), and labels.json.
"""
import json
import shutil
import sys
from pathlib import Path

old, new = map(Path, sys.argv[1:])
old_map = json.loads((old / "query-map.json").read_text(encoding="utf-8"))
new_map = json.loads((new / "query-map.json").read_text(encoding="utf-8"))
reused = 0
for query, new_id in new_map.items():
    old_id = old_map.get(query)
    target = new / "replay" / new_id
    if old_id and (old / "replay" / old_id).is_dir() and not (target / "tavily.json").exists():
        shutil.rmtree(target, ignore_errors=True)
        shutil.copytree(old / "replay" / old_id, target)
        reused += 1
for case_dir in (old / "replay").glob("c[0-9][0-9]"):
    shutil.copytree(case_dir, new / "replay" / case_dir.name, dirs_exist_ok=True)
shutil.copy(old / "labels.json", new / "labels.json")
need = [q for q, i in new_map.items() if not (new / "replay" / i / "tavily.json").exists()]
print(f"reused {reused} query snapshots; {len(need)} queries still need Tavily:")
for q in need:
    print("  ", new_map[q], q)
