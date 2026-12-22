#!/usr/bin/env python3
"""Compare fixed-pool ranking and RRF retrieval with incomplete visual labels."""
import argparse
import csv
import json
from collections import Counter, defaultdict
from pathlib import Path

METRICS = ("exact_hit1", "recall5", "recall10", "mrr10", "template_hit5", "exact_in_pool")
METHODS = {
    "API 原始順位": "API",
    "重排 λ=1 μ=1（預設）": "K+V",
    "重排 λ=1 μ=1（高權重對照）": "K+V",
    "重排 λ=0.4 μ=0.6（預設）": "Domain",
    "只用網頁文字 K（μ=0）": "K",
    "只用 Tavily 描述 V（λ=0）": "V",
    "修正版": "Revised",
    "RRF": "RRF",
}
HOLDOUT = {"c02", "c04", "c06", "c08", "c10"}


def order_groups(path):
    groups = defaultdict(list)
    with path.open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream):
            method = METHODS.get(row["variant"])
            if method:
                groups[row["case"], method].append(row)
    for rows in groups.values():
        rows.sort(key=lambda row: int(row["rank"]))
    return groups


def first_hit(rows, labels):
    return next((int(row["rank"]) for row in rows if row["label"] in labels), 0)


def rank_bounds(rows):
    return (first_hit(rows, {"EXACT", "UNKNOWN"}), first_hit(rows, {"EXACT"}))


def metric_bounds(rows):
    def scores(extra):
        exact = first_hit(rows, {"EXACT"} | extra)
        template = first_hit(rows, {"EXACT", "TEMPLATE"} | extra)
        return (exact == 1, 0 < exact <= 5, 0 < exact <= 10,
                1 / exact if 0 < exact <= 10 else 0, 0 < template <= 5, exact > 0)
    return list(zip(scores(set()), scores({"UNKNOWN"})))


def movement(before, after):
    early_a, known_a = before
    early_b, known_b = after
    if known_b and (not early_a or known_b < early_a):
        return "better"
    if known_a and (not early_b or known_a < early_b):
        return "worse"
    if early_a == known_a == early_b == known_b and known_a:
        return "same"
    if not early_a and not early_b:
        return "no_target"
    return "undetermined"


def report_rows(groups):
    for (case, method), rows in groups.items():
        base = groups[case, "API"]
        if method != "RRF":
            assert Counter(r["image_url"] for r in rows) == Counter(r["image_url"] for r in base)
        first_possible, first_exact = rank_bounds(rows)
        yield {
            "case": case, "method": method,
            "split": "retrieval" if case == "rrf01" else "holdout" if case in HOLDOUT else "development",
            "entries": len(rows), "unique_urls": len({row["image_url"] for row in rows}),
            "unknown_urls": len({row["image_url"] for row in rows if row["label"] == "UNKNOWN"}),
            "top10_unknown_entries": sum(row["label"] == "UNKNOWN" for row in rows[:10]),
            "first_possible_exact": first_possible, "first_confirmed_exact": first_exact,
            "movement_vs_api": "" if method in {"API", "RRF"} else movement(rank_bounds(base), rank_bounds(rows)),
            **{f"{name}_{end}": value + 0
               for name, bounds in zip(METRICS, metric_bounds(rows))
               for end, value in zip(("lower", "upper"), bounds)},
        }


def summarize(rows):
    groups = defaultdict(list)
    for row in rows:
        if row["split"] == "retrieval":
            if row["method"] in {"API", "RRF"}:
                groups["retrieval", row["method"]].append(row)
        else:
            groups[row["split"], row["method"]].append(row)
            groups["all-fixed", row["method"]].append(row)
    fields = ("better", "same", "worse", "undetermined", "no_target")
    for (split, method), samples in groups.items():
        counts = Counter(row["movement_vs_api"] for row in samples)
        for metric in METRICS:
            intervals = [(s[f"{metric}_lower"], s[f"{metric}_upper"]) for s in samples]
            n = len(intervals)
            yield {
                "split": split, "method": method, "metric": metric, "captured_cases": n,
                "effective_exact_cases": sum(lo == hi for lo, hi in intervals),
                "lower": round(sum(p[0] for p in intervals) / n, 6),
                "upper": round(sum(p[1] for p in intervals) / n, 6),
                **{f: counts[f] if method not in {"API", "RRF"} else "" for f in fields},
            }


def failure_rows(trace, groups):
    for case, method in groups:
        if method != "K+V" or case == "rrf01":
            continue
        api = groups[case, "API"]
        legacy = groups[case, method]
        base = rank_bounds(api)
        new = rank_bounds(legacy)
        outcome = movement(base, new)
        if not base[1] or new[1] <= base[1]:
            continue
        records = {row["scores"]["newRank"]: row for row in trace if row["caseId"] == case}
        target_ranks = {new[1]} | {r for r, row in records.items() if row["inputPosition"] == base[1]}
        targets = [records[r] for r in sorted(target_ranks)]
        overtakers = [r for r in range(1, new[1]) if legacy[r - 1]["label"] != "EXACT"]
        target = records[new[1]]["scores"]
        for row in targets + [records[r] for r in overtakers]:
            score = row["scores"]
            new_rank = score["newRank"]
            swings = []
            if new_rank in overtakers:
                def adjusted(item, field):
                    if field == "noisePenalty":
                        return item["finalScore"] / item[field]
                    if field == "diversityDecay":
                        return item["finalScore"] / item[field]
                    return (item["finalScore"] -
                            item[field] * item["noisePenalty"] * item["diversityDecay"])
                for feature in ("k", "v", "memeBoost", "noisePenalty", "diversityDecay"):
                    if adjusted(score, feature) < adjusted(target, feature):
                        swings.append(feature)
            evidence = score["evidence"]
            yield {
                "case": case, "case_outcome": outcome,
                "role": ("best_replay_exact" if new_rank == new[1] else
                         "api_first_exact" if new_rank in target_ranks else "overtaker"),
                "api_position": row["inputPosition"], "api_base_rank": score["baseRank"],
                "kv_position": new_rank, "label": legacy[new_rank - 1]["label"],
                "image_url": score["candidate"]["imageUrl"],
                "source_url": score["candidate"]["sourcePageUrl"],
                "source_status": row["sourceStatus"],
                "p": score["p"], "k": score["k"], "v": score["v"], "m": score["memeBoost"],
                "noise_penalty": score["noisePenalty"], "diversity_decay": score["diversityDecay"],
                "final_score": score["finalScore"],
                "meme_reason": score["memeReason"], "noise_reason": score["noiseReason"],
                "matched_fields": " | ".join(f"{e['field']}={e['coverage']:.3f} {', '.join(e['matchedTerms'])}"
                                           for e in evidence if e["coverage"]),
                "missing_fields": " | ".join(f"{e['field']}: {e['missingReason']}"
                                           for e in evidence if not e["present"]),
                "pair_order_flips_if_neutralized": ",".join(swings),
            }


def write_csv(path, records):
    records = list(records)
    if not records:
        path.write_text("", encoding="utf-8")
        return
    with path.open("w", encoding="utf-8", newline="") as out:
        writer = csv.DictWriter(out, fieldnames=records[0].keys())
        writer.writeheader()
        writer.writerows(records)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixed", type=Path)
    parser.add_argument("rrf", type=Path)
    parser.add_argument("trace", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    fixed = order_groups(args.fixed)
    rrf = {key: rows for key, rows in order_groups(args.rrf).items() if key[1] in {"API", "RRF"}}
    rows = list(report_rows(fixed | rrf))
    write_csv(args.out / "per-case.csv", rows)
    write_csv(args.out / "metrics.csv", summarize(rows))
    write_csv(args.out / "failure-analysis.csv",
              failure_rows(json.loads(args.trace.read_text(encoding="utf-8")), fixed))


if __name__ == "__main__":
    main()
