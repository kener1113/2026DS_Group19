# Smoke acceptance: main 80b59b7 (PR #12 merge) — type: REAL API (live Tavily)

- Date: 2026-12-22 (UTC 15:05–15:12)
- Commit: 80b59b775bd37c76bdf65b6e7734c4ce86dfb391 (fresh worktree from origin; 80b59b7 is an ancestor of origin/main 12243c4)
- No code changed; main not touched. Java 21.0.12.1.
- Server: 127.0.0.1, TAVILY_API_KEY from environment only (not printed, not written to any file; server logs checked: 0 occurrences of key/Authorization),
  --local-memes.dir=/nonexistent, --demo.mode=off.

## 1. Unit tests
`./mvnw test` (no key): Tests run 169, Failures 0, Errors 0, Skipped 0 — BUILD SUCCESS.

## 2. Smoke cases (same 16 cases/format as the earlier 16/16 smoke, plus extras)

| # | Case | Result | Notes |
|---|---|---|---|
| 01 | /search distracted boyfriend meme | PASS | 200, 8 result links |
| 02 | /pages 黑人問號 梗圖 | PASS | 200, 10 rows |
| 03 | /pages 猫ミーム | PASS | 200, 10 rows |
| 04–06 | /images distracted boyfriend meme × conservative/domain/api | PASS ×3 | 32 images; score breakdown on 32/32 in both rerank modes; api shows 「Tavily 原始順位」 |
| 07–09 | /images 黑人問號 梗圖 × 3 modes | PASS ×3 | 185 images; 185/185 breakdowns |
| 10–12 | /images 猫ミーム × 3 modes | PASS ×3 | 191 images; 191/191 breakdowns |
| 13–15 | /images 😂 × 3 modes | PASS ×3 | 91 images; RRF triggered (「RRF 融合順位」) |
| 16 | /images `<script>alert(1)</script>` | PASS | 200, not echoed as script |
| 17 | /sites 黑人問號 梗圖 | PASS | 71 rows |
| 18 | /images 僅原查詢 (memeFirst=false), conservative | PASS | 32 images, 32/32 breakdowns |
| 19 | /images 僅原查詢, api | PASS | 「Tavily 原始順位」 |
| 20 | /images 梗圖優先 (memeFirst=true), api | PASS | query already contains "meme", so no second query (same pool as 19 — expected, not a distinct RRF test) |
| 21 | /pages empty q | PASS | renders without searching |
| 22 | /sites 400-char q | PASS | 「關鍵字請勿超過 300 個字。」 |
| 23 | /pages invalid URL | PASS | 「抓取失敗：網址格式不合法（只接受 http/https 網址）」 |
| 24 | /pages localhost URL | PASS | 「抓取失敗：拒絕抓取內部或本機網址」 |
| 25 | unknown route | PASS | 404 「找不到這個頁面」 |

Total: 25/25 PASS, 0 FAIL. (Original 16-case set: 16/16.)

## 3. Public rate limit (RATELIMIT_PER_MINUTE=2, run WITHOUT a key so no Tavily can be spent)
search 1: 200 · search 2: 200 · search 3: **429** (Retry-After: 60, 「搜尋太頻繁了：每分鐘最多 2 次，請稍等一分鐘再試。」) · home: 200 · style.css: 200 · Tavily requests: 0.

## 4. Tavily usage
- Cases 10–25: **7** /search calls, counted from the JDK HttpClient request log (URL + method only).
- Cases 01–09: run first, before request logging was enabled (the usage-counter API I used for the cap got rate-limited mid-run and the script stopped after case 09).
  Not counted exactly; by the code path (no second query for these queries) estimated **5–7**.
- Total: **about 12–14, under the 25 cap.** Exact figure pending the Tavily usage counter (baseline before this run: 356).

## Anomalies (not failures)
- The smoke script crashed after case 09 because Tavily's /usage endpoint blocked repeated polling; cases 10–25 were re-run on a fresh server (cases 01–09 were not repeated, to save quota).
- Case 20 cannot show the 梗圖優先 second query because the test query already contains "meme"; the RRF path itself is exercised in cases 13–16.
