# 期末簡報與 Final Report 技術素材

> 用途：6 分鐘 PPT（Project Interests、Key Ideas、Achievements）與 Final Report 的技術內容來源。
> 只列已有程式與已有數據；**尚未完成的數據一律標「待補」，不得填入推測值**。
> 程式版本以 PR #12（`integration/final-candidate-mac`）為準，引用數字時一併寫 commit。

## 1. Motivation（Project Interests）

- 使用者常記得梗圖「長什麼樣子」，卻說不出名字；也常要找「特定版本」（原圖、沒有字、空白模板），而一般圖片搜尋會混入改圖、新聞配圖、網站 logo 與圖示。
- 專題目標：**Exact-Version Meme Retrieval**：用文字描述（中、英、日、俄、韓、emoji、顏文字）找到指定版本的梗圖，並說明每張圖為什麼排在這裡。
- 方法立場：站在既有搜尋引擎（Tavily）之上，用 Java 自己的資料結構與可解釋的分數公式重排，而不是另訓練模型。

## 2. Architecture

```
瀏覽器（桌機／手機）
  └─ Spring Boot + Thymeleaf（Stage 5）
       ├─ SearchController        /search   Tavily 主搜尋（HW8）
       ├─ PageRankingController   /pages    Stage 0、1、3、4
       ├─ SiteRankingController   /sites    Stage 2、3、4
       └─ ImageSearchController   /images   Stage 3 圖片重排（三種排序）
            ├─ TavilySearchService   Tavily API；TTL-LRU 快取、同查詢合併
            ├─ HtmlHandler           Jsoup 抓來源頁；robots.txt；並行上限
            ├─ QueryExpander         補強查詢＋RRF 融合（emoji、顏文字、無梗圖字查詢）
            ├─ ImageRanker           K／V／T 證據、雜訊懲罰、三種模式
            └─ RelatedTermExtractor  Stage 4 相關詞
  DemoCache：record／replay（彩排錄製、現場網路備援，頁面明確標示重播）
  eval/：固定候選池重播、人工標記、指標、Stage 6 請求產生器
```

程式規模（`7c1b13c`）：主程式 Java 約 7,106 行；測試 26 個類別、157 個測試。

## 3. Data Structures（課程重點）

| 資料結構 | 用在哪裡 | 為什麼 |
|---|---|---|
| `PriorityQueue`（max-heap） | `RankingEngine`：Page Ranking 依分數取出名次，同分保留輸入順序 | 取前 k 名 O(n log n)，排名穩定 |
| `PriorityQueue`（min-heap） | `PageTree`：每個網站只保留 Top-N 相關子頁 | 固定大小的 Top-N，O(n log N) |
| `ArrayDeque`（佇列） | `SiteExplorer`：BFS 逐層探索網站 | 先近後遠，深度上限自然成立 |
| 樹（`PageTree`／`PageNode`） | Stage 2 子網頁樹，每個節點記錄關鍵字次數與分數 | 講義要求的「子網址樹狀結構」 |
| `LinkedHashMap`（存取順序）＋時間戳 | `TtlLruCache`：Tavily 結果快取 | LRU 淘汰＋過期時間，避免重複呼叫 API |
| `HashMap`／`HashSet` | 去重（圖片網址正規化、網站 host）、詞頻、DF 計數 | O(1) 查詢 |
| `EnumMap` | `ImageRanker`：每張圖的證據欄位（檔名、alt、caption、標題、描述…） | 欄位固定、順序固定，顯示證據清單 |
| `ConcurrentHashMap` | 同查詢合併、並行抓取的共享狀態 | 多執行緒安全 |

## 4. Ranking（Key Ideas）

- **Page Ranking**：`PageScore(p) = Σ count(k, p) × weight(k)`。
- **Site Ranking**：`SiteScore = RootScore + 0.5 × 平均(Top-3 相關子頁 PageScore)`；BFS 同 host、深度 ≤ 2、每站 ≤ 12 頁、遵守 robots.txt。
- **圖片重排（/images，三種模式可切換）**：
  - Java 修正版（預設）：`P + 0.5 × min(T, V)`。P = 1 / log2(原始名次 + 1)；T 是「確認屬於同一張圖」的 alt／caption 覆蓋率；V 是 Tavily 圖片描述覆蓋率；兩種證據互相支持才加分；只套「不可能是圖片內容」的網址懲罰（自動頭像、追蹤像素、過期簽章）。
  - Domain-Aware（組員版）：`(P + λK + μV + M + S) × 雜訊懲罰 × 多樣性衰減`，λ = 0.4、μ = 0.6。K 是來源頁文字證據，M 是梗圖專門站加權，S 是與第 1 名的相似度調整（相似加分、同語系明顯不符扣分，`a849f5c`）。
  - 不重排：Tavily 原始順位，或觸發補強查詢時的 RRF 融合順位（權重 0.75／1.6、k = 10，已凍結）。
- **可解釋性**：每張圖都列出證據欄位；缺少的證據顯式標示 Missing，不加分。
- **Stage 4**：比較前 2 名網站與其餘網站的詞頻（以網站為單位計 DF）推導相關詞，點選即以「原查詢＋相關詞」重新搜尋並做 Site Ranking。

## 5. Stage 0–6

完整對照（講義要求、實作、類別、路徑、Demo 案例）見 [`FINAL-INTEGRATION.md`](FINAL-INTEGRATION.md) 第 5 節。摘要：

| Stage | 狀態 |
|---|---|
| 0 Keyword Counting | 完成（`/pages`） |
| 1 Page Ranking | 完成（`/pages`） |
| 2 Site Ranking | 完成（`/sites`） |
| 3 Refine the rank of Google | 完成：網站、網頁、圖片三種重排 |
| 4 Semantics Analysis | 完成，迭代流程 12/11 以真實 API 驗證；相關詞品質有限制 |
| 5 Publish Online/App | 網站完成、支援手機；Demo 期間用 Cloudflare Quick Tunnel 產生公開網址（12/15 實測可用），沒有長期部署 |
| 6 Compare with LLM Models | 工具完成；10 題的模型查詢實驗已跑（見 6.4）；**其他模型與直接問答比較待補** |

## 6. 已有實驗結果（只列已完成的）

### 6.1 固定池 10 題（離線重播，Codex 鎖定標記，commit `3c58b70`）

括號為 UNKNOWN 造成的上下界；保留組 5 題。

| 方法 | Exact Hit@1 | MRR@10 | 前 5 名 EXACT／NO（50 位置） | 保留組 Hit@1 |
|---|---|---|---|---|
| Tavily 原始順位 | 80% | .800–.811 | 19／7 | 80% |
| Java 修正版（預設） | 80% | .800 | 24／6 | 80% |
| Domain-Aware（λ0.4 μ0.6，`3c58b70`） | 80% | .800–.827 | 23／3 | 80% |
| Domain-Aware（λ0.4 μ0.6，`7c1b13c`，雙向錨點） | 80% | .800–.834 | 21／4 | 80% |
| 舊參數 λ1 μ1 | 70–80% | .733–.817 | 23／4 | 60–80% |

解讀限制：10 題樣本小；Domain-Aware 在這 10 題公開後開發，對它不是獨立測試。

### 6.2 系統驗收（真實 API 與重播）

| 項目 | commit | 結果 |
|---|---|---|
| Maven 測試（mock） | `665aa2a` | 150 tests 全過 |
| Maven 測試（mock），合併 main 後 | `7c1b13c` | 157 tests 全過 |
| 固定池：API、修正版與 `3c58b70` 比較 | `7c1b13c` | 逐位元相同 |
| 真實 Tavily Smoke | `7c1b13c` | 16/16 |
| 真實 Tavily E2E | `9486bf2` | 24/24 |
| 離線重播與真實結果比對 | `9486bf2`、`665aa2a` | 24/24 完全相同 |
| 真實 Tavily Smoke | `665aa2a` | 16/16 |
| Stage 4 迭代（英、中、日） | `665aa2a` | 3/3 |
| Stage 4 連續 3 輪（英、中、日） | `8dd206c` | 9/9 輪完成；逐輪偏離主題 |

### 6.3 困難題庫 20 題（A–G 七組）

**待補**：題庫尚未鎖定（`eval/hard-set-draft` 的 `153e0cb`），參考圖、來源與人工確認 0/20 完成。

| 組 | Hit@1 | MRR@10 | 前 5 名 EXACT／NO |
|---|---|---|---|
| A 單查詢 Tavily | 待補 | 待補 | 待補 |
| B 單查詢＋Java 修正版 | 待補 | 待補 | 待補 |
| C RRF | 待補 | 待補 | 待補 |
| D RRF＋Java 修正版 | 待補 | 待補 | 待補 |
| E 單查詢＋Domain-Aware | 待補 | 待補 | 待補 |
| F RRF＋Domain-Aware | 待補 | 待補 | 待補 |
| G Google Images（外部對照） | 待補 | 待補 | 待補 |

### 6.4 Stage 6 LLM 比較（既有 10 題、n=10，資料來源：`eval/stage6-formal-20261211` 的 `eval/STAGE6-RESULTS-20261211.md`，commit `5378519`，尚未併入 PR #12）

- 做法：把搜尋技巧寫成提示詞，請模型（ChatGPT 登入的 Codex CLI，`gpt-6.2-sol`，reasoning low，無法控制 temperature）為 10 題各產生 baseline 與 domain 兩種查詢，共 20 筆已存檔模型輸出（不重新產生），再丟給 Tavily。
- S0 原查詢＋Tavily；S1 baseline 模型查詢＋Tavily；S2 domain 模型查詢＋Tavily；S3 原查詢＋預設 Java 修正版。30 個不重複 Tavily 查詢全部成功，2026-12-11 18:31–18:33（台北）擷取；本機梗圖庫為空。
- 10 題原查詢都已含「meme／梗圖」，沒有觸發 RRF，S0 與 S3 同一份候選池，差異只來自排序。
- 盲評：303 張檢視或嘗試，118 EXACT、76 TEMPLATE、68 NO、41 UNKNOWN；2,020 個不重複題目／網址候選中 1,758 個仍為 UNKNOWN 或未檢視，沒有把 UNKNOWN 當 NO。

| 組 | Hit@1 | MRR@10 | 前 5 名 EXACT 平均數 | 前 5 名 NO 平均數 | 相對 S0 好／同／差／不確定 |
|---|---|---|---|---|---|
| S0 | 70–80% | .787–.867 | 1.9–2.5 | .4–1.0 | — |
| S1 | 80–90% | .875–.950 | 2.7–3.8 | .2–1.3 | 1/6/0/3 |
| S2 | 70–80% | .783–.850 | 2.4–3.1 | .6–1.3 | 1/6/1/2 |
| S3 | 60–70% | .723–.817 | 2.4–2.9 | .4–.9 | 0/7/1/2 |

解讀限制：這 10 題是團隊早已熟悉的題；S1 的 MRR 下界高於 S0 上界，但 domain 提示詞沒有顯示優於 baseline；S3 在這次擷取把 c09 的第一個 EXACT 從第 1 名移到第 2 名，預設 Java 修正版在此次未優於 Tavily 原始順位。尚未做「直接問 ChatGPT／Gemini／DeepSeek 要圖」的比較（待補）。

## 7. 限制（Final Report 必寫）

1. 依賴 Tavily 的候選圖；Tavily 沒找到的圖，任何重排都救不回來；而且 Tavily 結果每天會變（固定池 10 題中，「黑人問號 梗圖」今天的第 1 名已和固定池不同）。
2. 只用文字證據，不看圖片內容；alt 等於網頁標題時會誤判（例如網站 logo）。
3. Java 修正版在部分真實查詢會把「只有一格」的模板圖排到完整模板前面（two buttons meme sweating）；依決策不針對單題加規則。
4. Stage 4 相關詞會混入網站版面與廣告用語，連續迭代會逐輪偏離主題。
5. 離線重播不保存圖片本身，完全斷網時圖片不會顯示。
6. 只在 Demo 期間用 tunnel 公開，沒有長期部署；公開期間任何人都能消耗 Tavily 額度，所以用完即關。
7. 評估樣本小（固定池 10 題、困難題庫 20 題），數字只能看方向。

## 8. 6 分鐘 PPT 建議結構

| 段落 | 時間 | 內容來源 |
|---|---|---|
| Project Interests | 約 1 分鐘 | 第 1 節 |
| Key Ideas | 約 2.5 分鐘 | 第 2–4 節（架構圖、資料結構表、三種排序公式） |
| Achievements | 約 2 分鐘 | 第 5 節 Stage 狀態、第 6 節已有數字（困難題庫與 Stage 6 完成後補） |
| Limitations／Next | 約 0.5 分鐘 | 第 7 節 |
