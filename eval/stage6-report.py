#!/usr/bin/env python3
"""Blind visual review and uncertainty-aware Stage 6 report."""
import argparse
import csv
import html
import json
import random
from collections import Counter, defaultdict
from pathlib import Path

ARMS = ("S0", "S1", "S2", "S3")
METRICS = ("hit1", "mrr10", "top5_exact", "top5_no", "top5_hit")


def read(root):
    plan = json.loads((root / "plan.json").read_text())
    arms = json.loads((root / "stage6-arms.json").read_text())
    data = defaultdict(list)
    with (root / "stage6-order.csv").open(newline="", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            data[row["case"], row["arm"]].append(row)
    for rows in data.values():
        rows.sort(key=lambda r: int(r["rank"]))
        assert [int(r["rank"]) for r in rows] == list(range(1, len(rows) + 1))
    return plan, arms, data


def sheets(root, plan, data):
    directory = root / "blind"
    directory.mkdir(exist_ok=True)
    mapping = {}
    for case in plan:
        id = case["id"]
        # Top 10 union is the priority review subset. All candidates are available in a separate sheet.
        all_urls = sorted({r["image_url"] for arm in ARMS for r in data[id, arm]})
        top_urls = sorted({r["image_url"] for arm in ARMS for r in data[id, arm][:10]})
        rng = random.Random("stage6-blind-v1-" + id)
        rng.shuffle(all_urls)
        index = {url: f"{id}-{i:03d}" for i, url in enumerate(all_urls, 1)}
        mapping[id] = {index[u]: u for u in all_urls}
        for name, urls in (("priority", [u for u in all_urls if u in set(top_urls)]), ("all", all_urls)):
            style = "body{font:15px system-ui;margin:12px}main{display:grid;grid-template-columns:repeat(6,1fr);gap:5px}figure{margin:0;text-align:center;border:1px solid #ddd}img{width:100%;height:117px;object-fit:contain;background:#eee;display:block}a{color:#555}"
            body = f'<!doctype html><meta charset=utf-8><style>{style}</style><h3>{html.escape(id)} · {html.escape(case["target"])}</h3><main>'
            for u in urls:
                if not u.startswith(("https://", "http://")):
                    continue
                safe = html.escape(u, quote=True)
                body += f'<figure><a href="{safe}" target="_blank" rel="noreferrer"><img src="{safe}" referrerpolicy="no-referrer"></a><figcaption>{index[u]}</figcaption></figure>'
            body += '</main>'
            (directory / f"{id}-{name}.html").write_text(body, encoding="utf-8")
    (directory / "mapping.json").write_text(json.dumps(mapping, ensure_ascii=False, indent=2)+"\n")


def first(rows, allow_unknown):
    return next((i for i,r in enumerate(rows,1)
                 if r["label"] == "EXACT" or (allow_unknown and r["label"] == "UNKNOWN")), 0)


def bounds(rows):
    confirmed, possible = first(rows, False), first(rows, True)
    def rank_scores(rank):
        return (int(rank == 1), 1/rank if 0 < rank <= 10 else 0)
    c, p = rank_scores(confirmed), rank_scores(possible)
    top = rows[:5]
    counts = Counter(r["label"] for r in top)
    exact, no, unknown = counts["EXACT"], counts["NO"], counts["UNKNOWN"]
    return (possible, confirmed), [*zip(c,p), (exact,exact+unknown), (no,no+unknown),
                                   (int(exact>0), int(exact+unknown>0))]


def movement(before, after):
    lo0, hi0 = before
    lo1, hi1 = after
    if hi1 and (not lo0 or hi1 < lo0): return "better"
    if hi0 and (not lo1 or hi0 < lo1): return "worse"
    if lo0 == hi0 == lo1 == hi1 and hi0: return "same"
    if not lo0 and not lo1: return "no_target"
    return "undetermined"


def write(path, rows):
    if rows:
        with path.open("w", encoding="utf-8", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=rows[0].keys())
            writer.writeheader()
            writer.writerows(rows)


def report(root, plan, manifest, data):
    ok = {(r["caseId"],r["arm"]):r["status"]=="OK" for r in manifest}
    per_case=[]
    for c in plan:
        id=c["id"]
        for arm in ARMS:
            rows=data[id,arm]
            present=ok.get((id,arm),False)
            ranks, values=bounds(rows)
            move=movement(bounds(data[id,"S0"])[0],ranks) if present and ok.get((id,"S0")) and arm!="S0" else ""
            per_case.append(dict(case=id,arm=arm,status="OK" if present else "MISSING",entries=len(rows),
                unique_urls=len({r["image_url"] for r in rows}),
                unknown_urls=len({r["image_url"] for r in rows if r["label"]=="UNKNOWN"}),
                top10_unknown=sum(r["label"]=="UNKNOWN" for r in rows[:10]),
                first_possible_exact=ranks[0] if present else "",first_confirmed_exact=ranks[1] if present else "",
                movement_vs_s0=move,
                **{f"{m}_{end}":v if present else "" for m, pair in zip(METRICS,values) for end,v in zip(("lower","upper"),pair)}))
    write(root/"stage6-per-case.csv",per_case)
    summary=[]
    paired={c["id"] for c in plan if all(ok.get((c["id"],a),False) for a in ARMS)}
    for arm in ARMS:
        for scope in ("available","all-four-paired"):
            samples=[r for r in per_case if r["arm"]==arm and r["status"]=="OK" and
                     (scope=="available" or r["case"] in paired)]
            n=len(samples)
            counts=Counter(r["movement_vs_s0"] for r in samples)
            for m in METRICS:
                vals=[(r[m+"_lower"],r[m+"_upper"]) for r in samples]
                summary.append(dict(scope=scope,arm=arm,metric=m,planned_cases=len(plan),captured_cases=n,
                    determined_cases=sum(x==y for x,y in vals),
                    lower=sum(x for x,y in vals)/n if n else "",upper=sum(y for x,y in vals)/n if n else "",
                    better=counts["better"],same=counts["same"],worse=counts["worse"],
                    undetermined=counts["undetermined"],no_target=counts["no_target"]))
    write(root/"stage6-metrics.csv",summary)


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory",type=Path)
    parser.add_argument("--sheets",action="store_true")
    args=parser.parse_args()
    plan, manifest, data=read(args.directory)
    if args.sheets: sheets(args.directory,plan,data)
    report(args.directory,plan,manifest,data)
