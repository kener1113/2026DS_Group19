# 更新紀錄（Changelog）

本文件記錄 **MemeDetective** 各版本的主要功能與修正項目。

## ver1.2（2026-12-04）

回應速度優化，並將「梗圖優先」與中文字典／百科站降權全面推廣至 `/images`、`/pages`、`/sites` 與 Stage 4 相關關鍵字（自動測試由 92 項增加至 97 項，全數通過）：

### 速度優化
- **`HtmlHandler` 縮短連線與抓取逾時**：連線逾時由 10 秒調降為 5 秒、單頁抓取由 15 秒調降為 6 秒、`robots.txt` 由 10 秒調降為 4 秒，大幅減少單一慢站拖垮整頁回應的等待時間。
- **`SiteExplorer` 調整預設探索上限**：每站預設上限由 20 頁調為 12 頁、單站總時間上限由 25 秒調為 15 秒，兼顧 BFS 樹深與展示流暢度。

### 共用「梗圖優先」規則（`SitePolicy`）
- 抽出 `SitePolicy` 統一管理梗圖專門站清單（含台灣 `memes.tw` 與圖床 CDN `memeprod.ap-south-1.linodeobjects.com`）、中文字典／成語典／百科非梗圖站清單（`moe.edu.tw`、`cloud.edu.tw`、`moedict.tw`、`zdic.net`、`wiktionary.org` 等）、商業浮水印圖庫清單與梗圖補強查詢規則。

### 圖片重排 `/images` 強化
- **平滑 `K` 分母**：由固定除以 9 改為除以 `max(有效欄位權重和, 3)`，改善無來源頁的頂層梗圖被過度壓低的問題。
- **梗圖優先加權 `M`（`FinalScore = (P + λ·K + μ·V + M) × noisePenalty`）**：
  - 來自已知梗圖專門站（KnowYourMeme、Imgflip、Memes.tw、Tenor 等）加 `+0.25`。
  - 圖片描述或網頁文字含梗圖特徵詞（`meme`、`template`、`caption`、`梗圖`、`迷因`、`表情包`、`原圖` 等）加 `+0.15`。
  - 卡片介面即時顯示 `+ M` 分數與綠底「梗圖優先」理由標籤。
- **擴充非梗圖雜訊降權（× 0.25）**：商業浮水印圖庫、中文字典／成語典／百科頁（含標題「辭典／釋義／筆順／造句」等特徵）與長寬比極端（`> 3.2:1`）的橫幅廣告皆降權。
- **雙查詢 RRF 融合（Multi-query Retrieval）**：預設開啟「梗圖優先（雙查詢 RRF）」，查詢未含 `梗圖 / meme` 時自動補強一組梗圖查詢並以 RRF（`1/(10+origRank) + 1.25/(10+memeRank)`）合併候選池。

### 網頁排名 `/pages`、網站排名 `/sites` 與 Stage 4 強化
- **新增「梗圖優先 / 標準計數」可切換模式**：
  - 手動貼網址模式維持課程 Stage 1/2 標準公式 `Σ count × weight` 與原始 `SiteScore`，不影響作業驗收。
  - 搜尋詞（`q`）模式預設開啟「梗圖優先」：查詢未含梗圖字眼時優先向搜尋引擎補強查詢；對字典／百科網域套用 × 0.25 降權，`/pages` 另針對多詞查詢套用覆蓋率折扣（防止字典頁靠單詞重複刷分），並於頁面上誠實標示調整理由。
- **Stage 4 相關關鍵字過濾字典樣板詞**：`RelatedTermExtractor` 將「辭典、字典、釋義、注音、部首、筆順、造句、近義詞、反義詞、出處、典故、成語典、萌典、漢典」等字詞加入中文停用詞，避免相關關鍵字被字典用語污染。

---

## ver1.1（2026-12-03）

第一批全面健檢與穩定性／安全性修正（自動測試由 87 項增加至 92 項，全數通過）：

### 安全性修正
- **阻擋手動網址欄的 `javascript:` 連結（XSS 防護）**
  - `PageNode.hasSafeUrl()` 檢查網址是否為合法 `http`/`https`。
  - `pages.html` 與 `sites.html` 僅對合法網址渲染 `<a>` 超連結，不合法協議改以純文字顯示。

### 表單與介面修正
- **修正 `/pages` 與 `/sites` 的表單狀態污染**
  - 在 `q` 搜尋模式下，不再將 Tavily 取得的網址塞回 `urls` 文字框（修正 `pages.html` 漏掉的判斷）。
  - 自動拆詞產生的關鍵字不再回填 `keywords` 輸入框，避免下次改搜新的 `q` 時誤用上一次的關鍵字算分。
- **修正 `/images` 分數公式顯示**
  - 卡片分數拆解由 `λ·K`、`μ·V` 改為直接顯示實際乘數（例如 `0.4×K ... + 0.6×V ...`），讓調整 `λ`、`μ` 時畫面數值與 `Final` 一致。
- **圖片破圖降級與防重複送出**
  - `images.html` 的 `<img>` 新增 `onerror` 降級樣式（`style.css`），遇到防盜鏈或過期連結時顯示友善提示。
  - `/pages`、`/sites`、`/images` 補上送出表單後的按鈕停用與「處理中…」提示（並於 `pageshow` 復原）。

### 效能與穩定性修正
- **`HtmlHandler` 移除 `ThreadLocal` 記憶體洩漏並加入短期網頁快取**
  - 移除 `ThreadLocal<String> lastHtml`，改由內部直接回傳 `PageWithHtml`，避免 Tomcat 執行緒長期持有最近一次的 HTML。
  - 新增 `RecentPageCache`（LRU 最多 100 頁、TTL 5 分鐘），調整 `λ`、`μ` 重排圖片時不必重抓所有來源頁。
- **`SiteExplorer` 單站時間上限與錯誤隔離**
  - 新增單站 BFS 時間上限（預設 25 秒），超時會停止展開剩餘子頁並誠實記錄於 `notes`，避免單一慢站卡死整個請求與併發名額。
  - `rankSites()` 隔離單一網站的未預期例外，不再因單站異常導致整批網站排名失敗。
- **`RobotsRules` 改為線性萬用字元比對**
  - 以迭代雙指標取代遞迴回溯（`O(|p|·|s|)`），防止多個 `*` 萬用字元造成指數時間效能問題。

### 文件更新
- 更新根目錄 `README.md` 為完整期末專題功能總覽與快速啟動說明，並新增本 `CHANGELOG.md`。

---

## ver1（2026-12-03）

- 將 `feature/stage3-sites`（commit `be62fc0`）完整合併進 `main`。
- 包含 HW8 Tavily 搜尋、Stage 0–6（Page Ranking、BFS Site Ranking、Site Re-ranking、Related Terms、共用導覽列）、圖片候選重排（`P + λ·K + μ·V` 與顯式 `Missing`）、`eval/` 離線評估框架、Demo 錄製／離線重播模式與 70 種惡意輸入壓測（87 項測試全數通過）。
