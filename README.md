# MemeDetective

國立政治大學資料結構第 19 組的期末專題：**以描述精準尋找特定版本梗圖（Exact-Version Meme Retrieval）的搜尋與重排引擎**（Java 17 + Spring Boot + Thymeleaf + Jsoup + Tavily Search API）。

## 功能一覽

| 路徑 | 對應階段 | 說明 |
| --- | --- | --- |
| `/` | HW8 | Tavily 網頁搜尋、結果去重與友善錯誤提示 |
| `/pages` | Stage 0, 1, 3, 4 | 抓取真實網頁計算 `PageScore = Σ count(k,p) × weight(k)`（`PriorityQueue` 排序）並推導相關關鍵字 |
| `/sites` | Stage 2, 3, 4 | 同 host 有限深度 BFS（`ArrayDeque` + `PageTree` + `robots.txt` + 單站時間上限），依 `SiteScore` 重排網站 |
| `/images` | Stage 3（專題核心） | 整合 Tavily 頂層圖片與來源頁文字證據，以 `FinalScore = (P + λ·K + μ·V) × noisePenalty` 重排並顯式標示 `Missing` |
| `eval/` | 離線評估 | 固定 10 題梗圖案例重播、人工標記工具與 Recall@5/10、Hit@1、MRR@10 指標比較 |

- [應用程式原始碼與完整操作說明](hw8-tavily-search/README.md)
- [離線圖片排序評估說明](eval/README.md)
- [版本更新與改良紀錄](CHANGELOG.md)

## 快速啟動

需要 JDK 17 或以上（已使用 JDK 21 驗證）。

### macOS / Linux（zsh）

```zsh
cd hw8-tavily-search
read -rs 'TAVILY_API_KEY?輸入 Tavily API key：'; echo
export TAVILY_API_KEY
./mvnw spring-boot:run
```

### Windows PowerShell

```powershell
cd hw8-tavily-search
$secret = Read-Host '輸入 Tavily API key' -AsSecureString
$env:TAVILY_API_KEY = [System.Net.NetworkCredential]::new('', $secret).Password
.\mvnw.cmd spring-boot:run
```

啟動後開啟 [http://127.0.0.1:8080](http://127.0.0.1:8080)。離線 Demo 重播模式（`--demo.mode=record` / `replay`）、測試與打包方式請見 [hw8-tavily-search/README.md](hw8-tavily-search/README.md)。
