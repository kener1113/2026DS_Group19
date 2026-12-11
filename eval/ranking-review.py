#!/usr/bin/env python3
"""Generate a local visual labeling page for the fixed and retrieval snapshots."""
import argparse
import csv
import json
from pathlib import Path
from urllib.parse import urlsplit

PAGE = """<!doctype html><html lang="zh-Hant"><meta charset="utf-8">
<meta name="referrer" content="no-referrer">
<title>MemeDetective 人工判圖</title>
<style>
body{font:16px system-ui,sans-serif;margin:24px;color:#191919}
header{position:sticky;top:0;background:white;padding:12px 0;border-bottom:1px solid #aaa}
main{display:grid;grid-template-columns:repeat(auto-fill,minmax(240px,1fr));gap:12px}
article{border:1px solid #aaa;padding:8px;overflow-wrap:anywhere}
img{width:100%;height:160px;object-fit:contain;background:#eee;display:block}
button,select{font:inherit;margin:4px} a{display:block} #status{margin:8px 0}
</style>
<header><h1>人工判圖</h1>
<label>案例 <select id="case"></select></label>
<label>顯示 <select id="filter"><option value="priority">前十名聯集的 UNKNOWN</option>
<option value="top">前十名聯集</option><option value="unknown">全部 UNKNOWN</option>
<option value="all">所有候選</option></select></label>
<button id="save">下載本組 labels.json</button>
<label>續看已下載標記 <input id="load" type="file" accept=".json,application/json"></label>
<p id="target"></p><p id="status" role="status"></p></header>
<p>先看圖片再選標記。載入失敗可開啟原圖重試，無法確認時保留 UNKNOWN。下載標記可繼續工作。</p>
<main id="cards"></main>
<script id="payload" type="application/json">PAYLOAD</script>
<script>
const data = JSON.parse(document.getElementById('payload').textContent);
const labels = data.labels;
const pick = document.getElementById('case');
const filter = document.getElementById('filter');
const status = document.getElementById('status');
const tags = ['UNKNOWN', 'EXACT', 'TEMPLATE', 'NO'];
for (const [id, item] of Object.entries(data.cases)) pick.add(new Option(id + ' · ' + item.query, id));
function render() {
  const item = data.cases[pick.value];
  const group = item.group;
  const current = labels[group][pick.value] ??= {};
  document.getElementById('target').textContent = 'EXACT 條件 · ' + item.target;
  const cards = document.getElementById('cards');
  const entries = Object.entries(item.candidates);
  const chosen = entries.filter(([url, positions]) => {
    const top = positions.length > 0;
    const unknown = !current[url] || current[url] === 'UNKNOWN';
    return filter.value === 'all' || (filter.value === 'unknown' && unknown)
      || (top && (filter.value === 'top' || unknown));
  });
  status.textContent = '顯示 ' + chosen.length + ' / ' + entries.length + ' 張';
  cards.replaceChildren();
  for (const [url, positions] of chosen) {
    const card = document.createElement('article');
    const img = document.createElement('img');
    img.loading = 'lazy';
    img.referrerPolicy = 'no-referrer';
    img.alt = '候選圖';
    img.onerror = () => { img.alt = '無法載入，請開啟原圖或保留 UNKNOWN'; };
    img.src = url;
    const link = document.createElement('a');
    link.href = url;
    link.target = '_blank';
    link.rel = 'noopener noreferrer';
    link.textContent = '開啟原圖';
    const ranks = document.createElement('p');
    ranks.textContent = positions.join(' · ');
    const select = document.createElement('select');
    select.setAttribute('aria-label', '圖片標記');
    for (const tag of tags) select.add(new Option(tag));
    select.value = current[url] ?? 'UNKNOWN';
    select.onchange = () => { current[url] = select.value; };
    card.append(img, link, ranks, select);
    cards.append(card);
  }
}
pick.onchange = filter.onchange = render;
document.getElementById('save').onclick = () => {
  const group = data.cases[pick.value].group;
  const file = new Blob([JSON.stringify(labels[group], null, 2)], {type:'application/json'});
  const link = document.createElement('a');
  link.download = group === 'fixed' ? 'labels.json' : 'rrf-labels.json';
  link.href = URL.createObjectURL(file);
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 1000);
};
document.getElementById('load').onchange = async (event) => {
  try {
    const input = JSON.parse(await event.target.files[0].text());
    for (const [id, items] of Object.entries(input)) {
      const test = data.cases[id];
      if (!test) continue;
      const current = labels[test.group][id] ??= {};
      for (const [url, tag] of Object.entries(items)) {
        if (Object.hasOwn(test.candidates, url) && tags.includes(tag)) current[url] = tag;
      }
    }
    render();
  } catch {
    status.textContent = '無法讀取標記 JSON';
  }
  event.target.value = '';
};
render();
</script></html>
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixed", type=Path)
    parser.add_argument("rrf", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    data = {"cases": {}, "labels": {}}
    for group, root, filename in (("fixed", args.fixed, "comparison-order.csv"),
                                  ("rrf", args.rrf, "review-order.csv")):
        data["labels"][group] = json.loads((root / "labels.json").read_text(encoding="utf-8"))
        for case in json.loads((root / "cases.json").read_text(encoding="utf-8")):
            data["cases"][case["id"]] = dict(case, group=group, candidates={})
        with (root / filename).open(encoding="utf-8", newline="") as stream:
            for row in csv.DictReader(stream):
                url = row["image_url"]
                if urlsplit(url).scheme not in {"http", "https"}:
                    continue
                case_id = row["case"]
                ranks = data["cases"][case_id]["candidates"].setdefault(url, [])
                if int(row["rank"]) <= 10:
                    ranks.append(f"{row['variant']} #{row['rank']}")
                if row["label"] != "UNKNOWN":
                    data["labels"][group].setdefault(case_id, {}).setdefault(url, row["label"])
    payload = json.dumps(data, ensure_ascii=False).replace("<", "\\u003c")
    args.out.write_text(PAGE.replace("PAYLOAD", payload), encoding="utf-8")


if __name__ == "__main__":
    main()
