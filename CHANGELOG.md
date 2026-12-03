# 更新紀錄（Changelog）

本文件記錄 **MemeDetective** 各版本的主要功能與修正項目。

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
