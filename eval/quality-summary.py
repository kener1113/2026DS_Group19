#!/usr/bin/env python3
"""Report fixed-pool ranking and retrieval separately from an offline quality export."""
import argparse
import csv
from collections import Counter, defaultdict
from pathlib import Path

METRICS = ("hit1", "recall5", "recall10", "mrr10", "template_hit5", "exact_in_pool")


def metrics(rows, unknown_positive):
    exact = next((i for i, r in enumerate(rows, 1)
                  if r["label"] == "EXACT" or (unknown_positive and r["label"] == "UNKNOWN")), 0)
    template = next((i for i, r in enumerate(rows, 1)
                     if r["label"] in ("EXACT", "TEMPLATE") or
                     (unknown_positive and r["label"] == "UNKNOWN")), 0)
    return (int(exact == 1), int(0 < exact <= 5), int(0 < exact <= 10),
            1 / exact if 0 < exact <= 10 else 0, int(0 < template <= 5), int(exact > 0))


def bounds(rows):
    return list(zip(metrics(rows, False), metrics(rows, True)))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    args = parser.parse_args()
    base = args.directory
    with (base / "quality-pools.csv").open(encoding="utf-8", newline="") as f:
        manifest = list(csv.DictReader(f))
    groups = defaultdict(list)
    with (base / "quality-order.csv").open(encoding="utf-8", newline="") as f:
        for r in csv.DictReader(f):
            if r["label"] not in ("EXACT", "TEMPLATE", "NO", "UNKNOWN"):
                raise ValueError("Invalid label")
            groups[r["case"], r["pool"], r["variant"]].append(r)
    for rows in groups.values():
        rows.sort(key=lambda r: int(r["rank"]))
        assert [int(r["rank"]) for r in rows] == list(range(1, len(rows) + 1))
    per_case = []
    for entry in manifest:
        case = entry["case"]
        status = entry["rrf_status"]
        for pool, baseline, size_col in (("single", "Tavily", "single_entries"), ("dual", "RRF", "dual_entries")):
            if entry[size_col] == "":
                continue
            size = int(entry[size_col])
            originals = groups[case, pool, baseline]
            assert len(originals) == size
            expected = Counter(r["image_url"] for r in originals)
            for method in (baseline, "Conservative", "Domain-Aware"):
                rows = groups[case, pool, method]
                assert Counter(r["image_url"] for r in rows) == expected, (case, pool, method)
                per_case.append(dict(
                    case=case, pool=pool, method=method, rrf_status=status, entries=size,
                    unknown_urls=len({r["image_url"] for r in rows if r["label"] == "UNKNOWN"}),
                    **{f"{m}_{side}": v for m, pair in zip(METRICS, bounds(rows))
                       for side, v in zip(("lower", "upper"), pair)}))
    def write(name, rows):
        if not rows:
            return
        with (base / name).open("w", encoding="utf-8", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=rows[0].keys())
            writer.writeheader()
            writer.writerows(rows)
    write("quality-per-case.csv", per_case)
    aggregate = defaultdict(list)
    for row in per_case:
        aggregate["all-available", row["pool"], row["method"]].append(row)
        if row["rrf_status"] == "CAPTURED":
            aggregate["paired-rrf-triggered", row["pool"], row["method"]].append(row)
    summary = []
    for (scope, pool, method), rows in aggregate.items():
        for metric in METRICS:
            pairs = [(r[metric+"_lower"], r[metric+"_upper"]) for r in rows]
            n = len(pairs)
            summary.append(dict(scope=scope, pool=pool, method=method, metric=metric,
                                locked_cases=len(manifest), captured_cases=n,
                                determined_cases=sum(lo==hi for lo,hi in pairs),
                                lower=sum(lo for lo,hi in pairs)/n, upper=sum(hi for lo,hi in pairs)/n))
    write("quality-metrics.csv", summary)


if __name__ == "__main__":
    main()
