#!/usr/bin/env python3
"""Build a blind labeling page for images that have no label yet.

Usage: python3 -I make_labeler.py <experiment dir> <out.html> [--top N]
Only images in the top N (default 10) of any arm and missing from labels.json are included.
The page shows no arm, rank or query: just the case's target description and the image.
"""
import csv
import html
import json
import random
import sys
from collections import defaultdict
from pathlib import Path

root, out = Path(sys.argv[1]), Path(sys.argv[2])
top = int(sys.argv[sys.argv.index("--top") + 1]) if "--top" in sys.argv else 10
plan = {c["id"]: c["target"] for c in json.loads((root / "plan.json").read_text(encoding="utf-8"))}
labels = json.loads((root / "labels.json").read_text(encoding="utf-8"))
rows = defaultdict(list)
with (root / "stage6-order.csv").open(newline="", encoding="utf-8") as f:
    for r in csv.DictReader(f):
        rows[r["case"], r["arm"]].append(r)
items = []
for (case, arm), rs in rows.items():
    for r in sorted(rs, key=lambda r: int(r["rank"]))[:top]:
        if r["image_url"] not in labels.get(case, {}):
            items.append((case, r["image_url"]))
items = sorted(set(items))
random.Random("stage6-second-model-blind").shuffle(items)
data = [{"c": c, "u": u} for c, u in items]
page = """<!doctype html><html lang="zh-Hant"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Stage 6 盲判</title>
<style>
body{font:16px system-ui,-apple-system,"Noto Sans TC",sans-serif;margin:0;background:#f5f5f4;color:#1c1917}
header{position:sticky;top:0;background:#fff;border-bottom:1px solid #e7e5e4;padding:10px 16px;display:flex;gap:12px;align-items:center;flex-wrap:wrap}
main{max-width:980px;margin:16px auto;padding:0 16px}
.target{background:#fff;border:1px solid #e7e5e4;border-radius:8px;padding:12px 14px;margin-bottom:12px;line-height:1.55}
.img{background:#e7e5e4;border-radius:8px;display:flex;align-items:center;justify-content:center;height:56vh;overflow:hidden}
.img img{max-width:100%;max-height:100%;object-fit:contain}
.btns{display:grid;grid-template-columns:repeat(4,1fr);gap:8px;margin-top:12px}
button{font:inherit;padding:12px 8px;border-radius:8px;border:1px solid #d6d3d1;background:#fff;cursor:pointer}
button.on{outline:3px solid #2563eb}
.E{border-color:#16a34a}.T{border-color:#ca8a04}.N{border-color:#dc2626}.U{border-color:#78716c}
small{color:#57534e}.nav{display:flex;gap:8px;margin-top:10px}.nav button{padding:8px 12px}
a{color:#2563eb}
</style>
<header><b>Stage 6 盲判</b><span id="prog"></span><button id="exp">匯出結果 JSON</button><small>快捷鍵：1 EXACT・2 TEMPLATE・3 NO・4 UNKNOWN・← → 換張。進度自動存在這個瀏覽器。</small></header>
<main>
<div class="target"><b>判準（<span id="case"></span>）</b><br><span id="tg"></span></div>
<div class="img"><img id="im" referrerpolicy="no-referrer" alt="候選圖"></div>
<small>圖片載不出來時：<a id="ln" target="_blank" rel="noreferrer">開原圖連結</a>；仍看不到就選 UNKNOWN。</small>
<div class="btns">
<button class="E" data-l="EXACT">1 EXACT 正確版本</button><button class="T" data-l="TEMPLATE">2 TEMPLATE 同梗其他版本</button>
<button class="N" data-l="NO">3 NO 不是這個梗</button><button class="U" data-l="UNKNOWN">4 UNKNOWN 無法判斷</button></div>
<div class="nav"><button id="prev">← 上一張</button><button id="next">下一張 →</button><button id="skip">跳到下一張未判</button></div>
</main>
<script>
const DATA=__DATA__, TARGET=__TARGET__, KEY='stage6-second-model-labels';
let L=JSON.parse(localStorage.getItem(KEY)||'{}'), i=0;
const k=d=>d.c+'\\n'+d.u, $=s=>document.querySelector(s);
function show(){const d=DATA[i];if(!d)return;$('#case').textContent=d.c;$('#tg').textContent=TARGET[d.c];
$('#im').src=d.u;$('#ln').href=d.u;const v=L[k(d)];document.querySelectorAll('[data-l]').forEach(b=>b.classList.toggle('on',b.dataset.l===v));
$('#prog').textContent=`第 ${i+1} / ${DATA.length} 張　已判 ${Object.keys(L).length} 張`;}
function set(l){L[k(DATA[i])]=l;localStorage.setItem(KEY,JSON.stringify(L));if(i<DATA.length-1)i++;show();}
document.querySelectorAll('[data-l]').forEach(b=>b.onclick=()=>set(b.dataset.l));
$('#prev').onclick=()=>{if(i>0)i--;show()};$('#next').onclick=()=>{if(i<DATA.length-1)i++;show()};
$('#skip').onclick=()=>{const j=DATA.findIndex(d=>!L[k(d)]);if(j>=0)i=j;show()};
addEventListener('keydown',e=>{const m={'1':'EXACT','2':'TEMPLATE','3':'NO','4':'UNKNOWN'}[e.key];if(m)set(m);
if(e.key==='ArrowLeft')$('#prev').click();if(e.key==='ArrowRight')$('#next').click();});
$('#exp').onclick=()=>{const o={};for(const d of DATA){const v=L[k(d)];if(v){(o[d.c]=o[d.c]||{})[d.u]=v;}}
const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([JSON.stringify(o,null,1)],{type:'application/json'}));
a.download='stage6-second-model-labels.json';a.click();};
$('#skip').click();
</script></html>"""
page = page.replace("__DATA__", json.dumps(data, ensure_ascii=False)).replace("__TARGET__", json.dumps(plan, ensure_ascii=False))
out.write_text(page, encoding="utf-8")
print(f"{len(data)} images to label -> {out}")
