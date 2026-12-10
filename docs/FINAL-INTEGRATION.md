# 期末整合候選版（integration/final-candidate-mac）

> 狀態：**候選版，等主控審查**。尚未合併到 main。本文件的所有數字都標明 commit 與測試種類。

## 1. 整合內容

以最新 main `2f6f96e` 為底，依序用 merge commit 併入四個 PR。每個 PR 和組員的原始 commit 都保留在歷史中，沒有 rebase 或覆寫：

| 順序 | 來源 | 內容 | 合併 commit |
|---|---|---|---|
| 0 | main `2f6f96e`（組員 6 個新 commit） | 顏文字搜尋、K/V 重新平衡（完整分母 9、未驗證標題 ×0.5、描述與網頁文字重複不計 V）、相關搜尋列、繁簡互通、首名錨點加分 S | — |
| 1 | PR #7 `17d5a93` | Java 修正版（Conservative）排序、c06／c09 規則修正、評估工具（trace／compare、上下界、Stage 6 請求產生器） | `a27fa1d` |
| 2 | PR #8 `ee09f10` | 不重排時依實際情況標示「Tavily 原始順位」或「RRF 融合順位」 | `1198faf` |
| 3 | PR #9 `ce9c522` | 首頁卡片公式文字、自動頭像產生器雜訊 | `264a9b9` |
| 4 | PR #10 `67722e7` | 追蹤像素／過期簽章圖片雜訊、姓名學與百科站、本機梗圖庫混合檢索、導覽列淡出 | `9486bf2` |
| 5 | 整合修正 | 修正版證據清單照實顯示計入的描述 | `3c58b70` |

## 2. 三種排序模式（/images 的「排序」選單）

| 參數 `rerank=` | 名稱 | 公式 | 來源 |
|---|---|---|---|
| `conservative`（預設） | Java 修正版 | `P + 0.5 × min(T, V)` × 不可能是圖片內容的網址懲罰 | Codex（PR #7） |
| `domain`（舊網址 `legacy` 也導向這裡） | Domain-Aware 重排 | `(P + λK + μV + M + S) × 雜訊懲罰 × 多樣性衰減`，λ = 0.4、μ = 0.6 | 組員（main） |
| `api`（舊網址 `false`） | 不重排 | API 順位；標題依實際情況顯示 Tavily 原始／RRF 融合／含本機梗圖庫的融合順位 | — |

預設仍是 Java 修正版（主控 12/10 決策：困難題庫測試完成後再決定最終預設），組員的 Domain-Aware 保留為可切換模式。

## 3. 衝突處理

| 檔案 | 衝突 | 處理 |
|---|---|---|
| `ImageRanker.java` | main 改了 K 分母、描述去重、錨點加分；PR #7 加了修正版分支 | 保留 main 全部改動給 Domain-Aware 模式。修正版分支照舊不使用 λ、μ、M、雜訊推測、衰減與錨點 S。main 的描述去重會讓修正版的 V 變 0，所以修正版改用描述原文計 V，維持固定池驗證過的定義。 |
| c06／c09 規則 | main 已自行移植同樣的兩條修正 | 兩邊內容相同，保留 main 的版本與註解。 |
| #9 頭像 vs #10 追蹤像素／過期簽章 | 兩個 PR 各自在 `noisePenalty` 開頭加規則 | 合成同一個 `nonContentPenalty()`，兩種模式共用，不重複判斷。這三類只看網址、不會誤殺梗圖，所以修正版也採用；依網域或文字推測的規則只用在 Domain-Aware。 |
| `ImageSearchController.java` | main 加了相關搜尋、#10 加了本機梗圖庫、#7 加了模式切換 | 三者都保留；相關搜尋使用目前模式的排序結果。 |
| `images.html` | 四方都改了說明、選單、分數行 | 說明改寫為三種模式；分數行依模式顯示；保留 main 的顏文字提示與 S 證據、#10 的本機梗圖庫標籤、#8 的順位標題。 |
| `EvaluationRunner.java` | main 改了變體名稱與預設 λ、μ | 用 main 的變體清單；`eval/ranking-analysis.py` 同時認得新舊名稱。 |
| `LocalMemeLibraryTest` 的計分測試 | 測試是照舊 K 分母寫的，main 改分母後本機圖不再必然第 1 | 改成找出本機圖後驗證公式（含 S），不再假設名次。 |

本機梗圖庫只在網站上即時融合；`EvaluationRunner` 不讀本機圖庫，所以正式的網路搜尋品質評估不含本機圖。

## 4. 測試證據

| 種類 | commit | 結果 |
|---|---|---|
| Maven（mock，`env -u TAVILY_API_KEY ./mvnw clean test package`） | `3c58b70` | **148 tests，0 failures／errors／skips** |
| 離線重播：固定池 10 題，Codex 鎖定標記（labels.json SHA-256 開頭 91381caa） | `3c58b70` | 見第 6 節 |
| 真實 Tavily E2E：24 個請求（Stage 0–4 與 /images 三種模式、6 個查詢、3 個惡意輸入），`demo.mode=record` | `9486bf2` | 24/24 回 200；只有「超過 300 字」顯示預期的錯誤訊息；XSS 字串已跳脫 |
| 離線 Demo 重播：同 24 個請求，`demo.mode=replay`，未設 API Key | `9486bf2` | 與真實 API 結果 **24/24 完全相同**（狀態碼、標題、圖片數、第 1 名、表格列數） |
| Stage 6 請求產生器：`eval/stage6.py --prepare-only` | `3c58b70` | 產生 20 筆配對請求（10 題 × baseline／trick），未呼叫任何模型 |

`9486bf2` 和 `3c58b70` 只差證據清單的顯示，固定池排序逐位元相同。

## 5. Stage 0–6 對照與 Demo 路徑

Stage 5、6 依老師本學期 Lec3 講義與 11/05 Proposal 的定義；Stage 0–4 依 repo 內頁面的標示整理，請對照講義確認編號。

| Stage | 內容 | 主要類別（`hw8-tavily-search/src/main/java/tw/edu/nccu/memedetective/`） | 操作路徑 | Demo 案例 |
|---|---|---|---|---|
| 0 | 搜尋 API 串接（HW8） | `SearchController`、`TavilySearchService`（TTL-LRU 快取、同查詢合併） | `/search?q=` | 黑人問號 梗圖 |
| 1 | 關鍵字計數與網頁排序 | `ranking/KeywordCounter`、`KeywordParser`、`Keyword`、`RankingEngine`（`PriorityQueue`）、`PageRankingController` | `/pages` | 黑人問號 梗圖：`PageScore = Σ count × weight` |
| 2 | 網站排序（樹） | `ranking/SiteExplorer`（`ArrayDeque` BFS）、`PageTree`、`PageNode`、`RobotsRules`、`SiteRankingController` | `/sites`（手動輸入起始網址） | imgflip This-Is-Fine：BFS 探索樹與 SiteScore |
| 3 | 搜尋引擎結果重排 | 網站：`SiteRankingController`（取搜尋前 5 個不同網站重排）；圖片：`image/ImageRanker`、`QueryExpander`、`EvidenceField`、`ranking/SitePolicy`、`EmojiCatalog`、`KaomojiCatalog`、`ImageSearchController` | `/sites?q=`、`/images`（三種排序切換） | two buttons meme sweating、蛤貓（觸發 RRF）、😂、(╯°□°）╯︵ ┻━┻、猫ミーム |
| 4 | 相關關鍵字 | `ranking/RelatedTermExtractor`、`RelatedTerms` | `/pages`、`/sites` 的「Stage 4 · 相關關鍵字」與各頁相關搜尋列 | 同上 |
| 5 | Publish Your Work Online/App | Spring Boot（`MemeDetectiveApplication`）、各 Controller、Thymeleaf 範本（`templates/*.html`）、`static/`（首頁 3D 導覽、手機版版面）、`DemoCache`（錄製／重播） | `/`（四個子頁入口）、`/search`、`/pages`、`/sites`、`/images` | 桌機與手機（375 px）操作；見第 5.1 節部署現況 |
| 6 | Compare with LLM Models | `eval/stage6.py`、`eval/STAGE6.md` | 命令列 | 一般提示 vs 包含我們搜尋技巧的提示，比較 ChatGPT／Gemini 等輸出；**尚未執行真實模型** |
| 評估 | 離線重排評估 | `eval/EvaluationRunner`、`RankingTrace`、`Metrics`、`eval/*.py` | `java -jar … --eval.mode=review\|trace\|compare` | 固定池 10 題，c06／c09 失敗分析 |

### 5.1 Stage 5 部署現況（12/10）

- 網站服務已完成：Spring Boot + Thymeleaf，四個功能頁＋首頁，手機 375 px 寬度下 `/images`、`/sites` 頁面沒有水平溢出（寬表格在自己的捲軸內捲動）。
- **尚未公開上線**：`application.properties` 綁定 `127.0.0.1`，repo 沒有 Docker 或雲端部署設定。目前只能在本機或同一台電腦展示；若 Stage 5 需要可公開存取的網址，需另外部署（並以環境變數提供 Tavily 金鑰，不可寫進 repo）。
- 重播模式頁面會明確顯示「離線重播模式 · API REPLAY」。

### 5.2 Demo 方式

Demo 採真實搜尋，網路有問題時改用明確標示的離線重播（`--demo.mode=replay`），不把重播當作即時搜尋。

**重播只保存 HTML 所需的 Tavily 回應與來源頁，不保存圖片本身**：`/images` 的圖片仍直接從原網站載入（例如 img.vocus.cc、img.ltn.com.tw），完全斷網時頁面的文字、分數與排序都會出現，但圖片不會顯示。斷網 Demo 需要另外處理圖片（例如事先截圖），或在有網路但 Tavily 不可用時使用重播。

正式 Demo 與網路搜尋評估都不使用本機梗圖庫：repo 不含 `local-memes/`（`.gitignore` 排除），啟動時另加 `--local-memes.dir=/nonexistent` 確保即使資料夾存在也不會融合。

### 5.3 重播資料保存位置（主控電腦，非 repo）

`~/Data Structure/memedetective-evidence/`，內含 `SHA256SUMS-replay.txt`：

| 資料夾 | 錄製時的 commit | 內容 | 大小 |
|---|---|---|---|
| `replay-9486bf2-mac-branch` | `9486bf2`（本分支；之後只改顯示與文件，排序相同） | 24 個請求：6 個 /images 查詢 × 3 模式、/search、/pages、/sites、惡意輸入 | 33 MB，133 檔 |
| `replay-8ad1803-other-branch` | `8ad1803`（草稿 PR #11 的分支） | 32 個請求：英、中、日各 2 個查詢＋😂 | 63 MB，264 檔 |

## 6. 期末交付清單（12/17 前）

- [ ] 6 分鐘簡報：Project Interests、Key Ideas、Achievements
- [ ] 6 分鐘現場 Demo：依 Stage 0–6 展示（見上表）
- [ ] 上傳 final report
- [ ] 上傳 source code
- [ ] Stage 6 真實模型實驗結果
- [ ] 困難題庫鎖定後的排序比較，決定最終預設排序

## 7. 固定池重播結果（commit `3c58b70`，離線，非新題庫）

括號是 UNKNOWN 造成的上下界；共 10 題，保留組 5 題。

| 方法 | Exact Hit@1 | MRR@10 | 前 5 名 EXACT／NO（50 個位置） | 保留組 Hit@1 |
|---|---|---|---|---|
| Tavily 原始順位 | 80% | .800–.811 | 19／7 | 80% |
| Java 修正版（預設） | 80% | .800 | 24／6 | 80% |
| Domain-Aware（λ0.4 μ0.6，組員） | 80% | .800–.827 | 23／3 | 80% |
| 舊參數 λ1 μ1（同一新公式） | 70–80% | .733–.817 | 23／4 | 60–80% |

和 PR #7 時（`17d5a93`）相比，修正版的指標完全相同；Domain-Aware 是新公式，沒有直接的舊數字可比。

注意：組員的新公式是在這 10 題公開之後開發的，固定池對它不一定是獨立測試；困難題庫鎖定後的結果才是兩種排序的公平比較。

## 8. 尚未解決的風險

1. **修正版在真實查詢會換掉第 1 名**：`two buttons meme sweating` 今天的 Tavily 第 2 名（檔名是 two-buttons-sweating-character，很可能只有冒汗那格；依 c09 判準是 TEMPLATE，尚未人工標記）有很強的 alt 證據，修正版把它排到第 1，Tavily 第 1 名的完整模板（EXACT）掉到第 2。
2. **固定池的 Tavily 結果和今天不同**：「黑人問號 梗圖」今天的 Tavily 第 1 名是一張在固定池被標為 NO 的圖。真實 Demo 的排序無法由固定池保證；現場網路有問題時改用明確標示的重播。
3. **alt＝標題的誤判**（自由娛樂 logo、JUKSY 標籤頁）仍在，Codex 的 A／B／C 實驗尚未合入。
4. **本機梗圖庫**目前只要 `local-memes/` 資料夾存在就會融合，沒有網站上的開關；Demo 若要展示純網路結果，執行時不要放這個資料夾，或加 `--local-memes.dir=/nonexistent` 指到不存在的路徑（不要留空，空字串會變成目前資料夾）。
5. Stage 5 尚未公開上線；Stage 6 尚未執行真實模型。
6. 困難題庫尚未鎖定，本版本沒有用它調任何參數。
7. 斷網重播不會顯示圖片（見 5.2）。
8. 依主控決策暫停新增排序規則；Two Buttons 單一案例不追加規則。
