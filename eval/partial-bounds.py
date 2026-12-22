#!/usr/bin/env python3
"""Compute conservative first-hit and metric bounds from review-order.csv."""
import argparse
import csv
from collections import defaultdict
from pathlib import Path


def ranks(labels, positive):
    confirmed = next((i for i, label in enumerate(labels, 1) if label in positive), 0)
    possible = next((i for i, label in enumerate(labels, 1)
                     if label in positive or label == "UNKNOWN"), 0)
    return possible, confirmed


def metrics(exact, template):
    return (
        int(0 < exact <= 5),
        int(0 < exact <= 10),
        int(exact == 1),
        1 / exact if 0 < exact <= 10 else 0,
        int(0 < template <= 5),
        int(exact > 0),
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("review", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)

    groups = defaultdict(list)
    with args.review.open(encoding="utf-8", newline="") as source:
        for row in csv.DictReader(source):
            groups[row["case"], row["pool"], row["variant"]].append((int(row["rank"]), row["label"]))

    by_variant = defaultdict(list)
    names = ("recall5", "recall10", "exact_hit1", "mrr10", "template_hit5", "exact_in_pool")
    with (args.out / "partial-by-case.csv").open("w", encoding="utf-8", newline="") as dest:
        writer = csv.writer(dest)
        writer.writerow(("case", "pool", "variant", "entries", "unknown_entries",
                         "first_possible_exact", "first_confirmed_exact",
                         "first_possible_template_or_exact", "first_confirmed_template_or_exact"))
        for (case, pool, variant), entries in groups.items():
            labels = [label for _, label in sorted(entries)]
            exact = ranks(labels, {"EXACT"})
            template = ranks(labels, {"EXACT", "TEMPLATE"})
            writer.writerow((case, pool, variant, len(labels), labels.count("UNKNOWN"), *exact, *template))
            by_variant[pool, variant].append((metrics(exact[1], template[1]), metrics(exact[0], template[0])))

    with (args.out / "partial-metric-bounds.csv").open("w", encoding="utf-8", newline="") as dest:
        writer = csv.writer(dest)
        writer.writerow(("pool", "variant", "cases",
                         *(f"{name}_{side}" for name in names for side in ("lower", "upper"))))
        for (pool, variant), values in by_variant.items():
            writer.writerow((pool, variant, len(values), *(
                round(sum(value[side][i] for value in values) / len(values), 6)
                for i in range(len(names)) for side in range(2))))


if __name__ == "__main__":
    main()
