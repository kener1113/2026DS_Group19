#!/usr/bin/env python3
"""Real-API smoke for main 80b59b7. Reads TAVILY_API_KEY only from the environment, never prints it.

Usage: python3 -I smoke-80b59b7.py BASE_URL OUT_DIR
Stops before any further Tavily-using case once the measured usage delta reaches the cap.
"""
import html, json, os, re, subprocess, sys, time, urllib.parse, urllib.request

B, OUT, LOG = sys.argv[1], sys.argv[2], sys.argv[3]
FROM = int(sys.argv[4]) if len(sys.argv) > 4 else 1   # 1-based case index to start from
CAP = int(sys.argv[5]) if len(sys.argv) > 5 else 25   # Tavily calls allowed in this run
os.makedirs(OUT, exist_ok=True)


def usage():
    """Tavily /search requests made so far by this server, from the JDK HttpClient request log (no headers logged)."""
    return sum(1 for line in open(LOG, errors="ignore") if "api.tavily.com/search" in line and "REQUEST" in line.upper())


cases = [("orig16-01 search[en]", "/search", {"q": "distracted boyfriend meme"}, "search", True),
         ("orig16-02 pages[zh]", "/pages", {"q": "黑人問號 梗圖"}, "pages", True),
         ("orig16-03 pages[ja]", "/pages", {"q": "猫ミーム"}, "pages", True)]
n = 4
for q in ["distracted boyfriend meme", "黑人問號 梗圖", "猫ミーム", "😂"]:
    for m in ["conservative", "domain", "api"]:
        cases.append((f"orig16-{n:02d} images[{q},{m}]", "/images", {"q": q, "rerank": m}, "img-" + m, True))
        n += 1
cases.append(("orig16-16 hostile-xss", "/images", {"q": "<script>alert(1)</script>"}, "xss", True))
cases += [
    ("extra-17 sites[zh]", "/sites", {"q": "黑人問號 梗圖"}, "sites", True),
    ("extra-18 images[僅原查詢,conservative]", "/images",
     {"q": "distracted boyfriend meme", "rerank": "conservative", "memeFirst": "false"}, "img-conservative", True),
    ("extra-19 images[僅原查詢,api]", "/images",
     {"q": "distracted boyfriend meme", "rerank": "api", "memeFirst": "false"}, "img-api", True),
    ("extra-20 images[梗圖優先,api]", "/images",
     {"q": "distracted boyfriend meme", "rerank": "api", "memeFirst": "true"}, "img-api", True),
    ("err-21 pages empty q", "/pages", {"q": ""}, "empty", False),
    ("err-22 sites 400-char q", "/sites", {"q": "梗" * 400}, "alert", False),
    ("err-23 pages invalid url", "/pages", {"urls": "not-a-url", "keywords": "example"}, "failrow", False),
    ("err-24 pages localhost url", "/pages", {"urls": "http://127.0.0.1:1/", "keywords": "example"}, "failrow", False),
    ("err-25 unknown route", "/missing-memedetective-smoke", {}, "404", False),
]

start = usage()
results = []
for idx, (name, path, params, kind, tavily) in enumerate(cases, 1):
    if idx < FROM:
        continue
    used = usage() - start
    if tavily and used >= CAP:
        results.append(dict(name=name, status="NOT RUN", reason=f"Tavily cap {CAP} reached ({used})"))
        print(json.dumps(results[-1], ensure_ascii=False), flush=True)
        continue
    url = B + path + ("?" + urllib.parse.urlencode(params) if params else "")
    t = time.time()
    r = subprocess.run(["curl", "-s", "-w", "\n%{http_code}", "--max-time", "180", url], capture_output=True, text=True)
    body, code = r.stdout.rsplit("\n", 1)
    sec = round(time.time() - t, 1)
    safe = re.sub(r"[^\w.-]+", "_", name)[:60]
    open(f"{OUT}/{safe}.html", "w").write(body)
    text = re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", body)))
    imgs = len(re.findall(r'<img src="', body))
    scores = len(re.findall(r'class="score"', body))
    rows = len(re.findall(r"<tr", body))
    links = len(re.findall(r'href="https?://(?!fonts\.)', body))
    alert = [html.unescape(a) for a in re.findall(r'role="alert"><h2>[^<]*</h2><p>([^<]*)', body)]
    label = "RRF 融合順位" if "RRF 融合順位" in body else ("Tavily 原始順位" if "Tavily 原始順位" in body else "")
    fails = []
    want = "404" if kind == "404" else "200"
    if code != want:
        fails.append(f"HTTP {code} (expected {want})")
    if "<script>alert(1)" in body:
        fails.append("raw script echoed")
    if kind == "search" and links < 3:
        fails.append(f"only {links} result links")
    if kind in ("pages", "sites") and rows < 3:
        fails.append(f"only {rows} table rows")
    if kind in ("img-conservative", "img-domain", "xss"):
        if imgs == 0: fails.append("no images")
        if "重排結果" not in body: fails.append("missing 重排結果 heading")
        if scores < imgs: fails.append(f"score breakdown on {scores}/{imgs} images")
    if kind == "img-api":
        if imgs == 0: fails.append("no images")
        if not label: fails.append("missing Tavily/RRF order label")
    if kind == "alert" and not alert:
        fails.append("no friendly alert")
    if kind == "failrow" and "抓取失敗" not in text:
        fails.append("no 抓取失敗 reason")
    if kind == "404" and "找不到" not in text:
        fails.append("no friendly 404 text")
    res = dict(name=name, status="PASS" if not fails else "FAIL", fails=fails, code=code, sec=sec, imgs=imgs,
               scores=scores, rows=rows, links=links, order_label=label, alert=alert[:1],
               tavily_used_so_far=usage() - start)
    if kind == "failrow":
        m = re.search(r"抓取失敗：[^ ]+", text)
        res["reason"] = m.group(0) if m else ""
    if kind == "empty":
        res["note"] = "empty query: page renders without searching"
    results.append(res)
    print(json.dumps(res, ensure_ascii=False), flush=True)

end = usage()
json.dump(dict(base=B, from_case=FROM, cap=CAP, tavily_calls_logged=end - start,
               results=results), open(f"{OUT}/results-from-{FROM}.json", "w"), ensure_ascii=False, indent=1)
p = sum(r["status"] == "PASS" for r in results)
print(f"PASS {p}/{len(results)}; Tavily searches used: {end - start}")
