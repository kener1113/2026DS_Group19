# 更新紀錄（Changelog）

本文件記錄 **MemeDetective** 各版本的主要功能與修正項目。

## ver1.7（2026-12-08）

全面升級前端開場演出、跨瀏覽器（Chrome / Safari）與響應式視窗適配、主／子分頁 3D 擬真視窗空間轉場、全站 Emoji 語意搜尋與環繞星雲神經連結，並完成全專案程式碼健檢與效能最佳化（自動測試由 119 項增加至 122 項，全數通過；所有 HW8 與 Stage 0–6 課程公式維持 100% 相容）：

### 開場演出與星雲神經網絡視覺升級
- **英文兩行歡迎詞陰影浮現 ＋ 延長像素裂開特效（`cosmic.js` / `style.css`）**：將開場歡迎詞改為隔行英文 **「Rise and Shine,」 / 「Detective of Memes」**，搭配立體深空陰影逐行從容浮現停留（`2.15s→5.45s`），隨後以離屏光柵化 Canvas 2D **像素裂縫電弧閃光、斷裂板塊錯位與色差像素碎片爆散**（`5.45s→7.95s`）消逝於星際穿越中。
- **立體螺旋環繞星雲與中央神經突觸連結橋（`cosmic.js` / `style.css`）**：在最小改動下沿用既有 WebGL Shader，於中央多語神經字元行星周圍加入 3 條體積感螺旋星雲雲團（440 團柔和霧團＋1,750 顆交織星塵）、30 條自中央球面節點雙向延伸至星雲錨點的螺旋神經突觸脈衝橋、以及外圍星雲環向細絲；並將主頁舞台改為滿寬畫布消除側邊裁切。

### Chrome / Safari 跨瀏覽器與自動視窗適配
- **Safari / Chrome 相容性全面加固（`style.css` / `cosmic.js` / 模板）**：全面補齊 `-webkit-backdrop-filter`、`-webkit-mask-image`、`-webkit-user-select`、`-webkit-transform-style`、`-webkit-appearance: none`（統一搜尋欄與下拉選單箭頭）、`viewport-fit=cover` 與 `env(safe-area-inset-*)`、`100dvh` 動態視口高度；修復 Safari 3D 卡片背面渲染（`translateZ(2px)`＋`is-back-facing`）、WebGL 條件式 `highp float`、`webglcontextlost` 保護，並於 `pageshow` 重置轉場與 `OrbitalCosmos3D.transitionLock` 根除 `bfcache` 返回凍結問題。
- **響應式視窗自動適配**：以 `ResizeObserver`、`visualViewport`、`orientationchange` 與動態 DPR 即時連動 3D 攝影機距離（`camDist`）、軌道半徑（`rOrb`）、卡片與球面字體縮放；補齊矮螢幕筆電（`max-height: 680px`）、平板與窄手機（最低 `320px`）斷點。

### 主／子分頁擬真 3D 視窗空間轉場與介面精簡
- **轉正 → 全螢幕彈出放大 ／ 拉遠收縮返回軌道（`cosmic.js` / `style.css` / `fragments.html`）**：從主頁或地平線任一角度點擊子分頁時，目標卡片先以最短路徑平滑轉回鏡頭正前方、歸零傾角並淡化其餘卡片，隨後以玻璃高光掃過並無縫放大至全螢幕銜接目標分頁；點擊 `⌂`、頁首品牌或地平線星球返回主頁時，整個子分頁拉遠收縮為懸浮 3D 玻璃視窗，並將對應分頁置中對齊回主頁軌道。
- **精簡結果卡片雜訊（`images.html` / `pages.html`）**：移除 `/images` 結果卡面上的綠色「梗圖優先」標籤，將 `加權 M` 理由收納至可展開的 `<details>證據</details>` 清單內，保留完整公式透明性同時讓圖片呈現更乾淨。

### 全站 Emoji 表情符號語意搜尋
- **零外部相依 `EmojiCatalog`（`ranking.EmojiCatalog` / `QueryTerms` / `QueryExpander` / `SitePolicy` / 四大 Controller）**：內建超過 120 組常見情緒、動物、動作與梗圖 Emoji 中／英／別名對照，支援變體選擇器（`FE0F`）、膚色修飾符、ZWJ 複合表情、重複符號去重、國旗代碼（如 `🇹🇼`→`taiwan`/`台灣`、`🇯🇵`→`japan`/`日本`）自動解析、冷門 Emoji 透過 `Character.getName()` 推導語意詞，以及孤立膚色修飾符／鍵帽組合符安全防呆；`/search`、`/pages`、`/sites`、`/images` 皆支援純 Emoji 與中英混打搜尋並顯示語意轉譯提示。

### 全面程式碼健檢與效能最佳化
- **WebGL 60fps 零開銷與資源清理（`cosmic.js`）**：`OrbitalCosmos3D` 全面快取 Uniform / Attribute 位置並在每個 Pass 結束正確關閉頂點屬性陣列，消除每幀重複字串查詢與 Safari Metal 驅動狀態殘留；`stop()` 完整釋放所有事件監聽器；`buildWelcomePixelShards()` 加入零尺寸保護與平滑淡出降級。
- **後端清理與測試擴充**：統一共用 `SitePolicy.HAS_HAN` / `HAS_KANA`、清理 Controller 匯入與 `sites.html` `maxlength="300"`，並新增 `EmojiSearchTest` 覆蓋一般、複合、國旗與異常邊界 Emoji 案例（總測試數達 122 項）。

---

## ver1.6（2026-12-08）

後端架構健壯性、可解釋性、併發資源控管與跨入口一致性全面加固（自動測試由 112 項增加至 119 項，全數通過；所有 HW8 與 Stage 0–6 課程公式維持 100% 相容）：

### P0｜正確性、公式可解釋性與穩定度
- **`/images` 多樣性衰減公式完全透明化（`RankedImage` / `ImageRanker` / `images.html`）**：於 `RankedImage` 記錄 `diversityDecay`，並在前端公式列與卡片明示 `× 0.85` 及「同來源頁多樣性衰減」，確保畫面上 `FinalScore = (P + λ·K + μ·V + M) × 雜訊懲罰 × 多樣性衰減` 左右完全相等。
- **`/sites` 補齊零主題詞保護（`PageTree.applyMemeFirstPolicy`）**：與 `/pages` 對齊，當網站（根頁與相關子頁）僅靠格式詞（`meme`/`梗圖` 等）刷分而未命中任何主題詞時，不再給予 `×1.6` 梗圖站加權，改為壓縮刷分並降權 `×0.35`。
- **`HtmlHandler` Body 串流總逾時保護**：新增 `readWithTimeout()`（預設 6 秒），以獨立計時器在超時時強制關閉 `InputStream` 並回報 `FetchStatus.TIMEOUT`，防止慢速伺服器在回傳 Response Headers 後無限阻塞執行緒。
- **Tavily 致命錯誤 Fast-Fail（`TavilySearchService.SearchException`）**：區分 `retryable` 旗標（未設定金鑰 / 401 / 403 / 429 / Demo 缺檔為 `false`，400 / 5xx / 逾時為 `true`）；`/pages`、`/sites`、`/images` 遇不可重試錯誤立刻拋出，不再吞掉並重複呼叫 Tavily API。

### P1｜併發池管理、快取強化與跨入口一致
- **統一有界執行緒池（`BackendExecutors`）**：以 Spring 管理的具名 daemon 執行緒池（附 `@PreDestroy` 關閉）取代四處每請求現場建立並 `shutdownNow` 的 `ExecutorService`，控管多人併發時的執行緒資源上限。
- **失敗頁 60 秒負快取與 `robots.txt` 安全重導（`HtmlHandler`）**：對 403 / 逾時等暫時性抓取失敗新增 60 秒負快取以加速 `/images` 調參重排；`fetchRobotsTxt()` 補上最多 3 次 301/302 重導（每跳重檢 SSRF 內網位址）與併發 `inFlightRobots` 去重。
- **跨入口一致性與離線評估雙查詢 RRF**：`/images` 將 `memeFirst` 旗標完整傳遞至 `ImageRanker.rank(..., memeFirst)`（`false` 時關閉 `M` 加權與領域降權，保留技術性介面雜訊過濾）；`/pages` 與 `/sites` 同步套用 `segmentMixedScript()` 切分無空格日文混合詞；`EvalStore` 與 `EvaluationRunner` 新增 `tavily_meme.json` 存檔重播與「雙查詢 RRF + 重排 λ=1 μ=1」變體評估。

### P2｜架構清理與解除循環依賴
- **解除 `ranking <-> image` 套件循環依賴與 Controller 互調**：抽出共用工具 `ranking.QueryTerms` 集中多語停用詞、格式詞與自動拆詞邏輯，消除 `ranking` 對 `image` 的反向依賴與 `SiteRankingController` 對 `PageRankingController` 的靜態互調。
- **收斂泛型 `TtlLruCache<K, V>` 與 `DemoCache` 正規化鍵**：統一 `TavilySearchService` 與 `HtmlHandler` 三處重複的 TTL+LRU 快取實作；`HtmlHandler` 讀寫 `DemoCache` 統一採用 `SiteExplorer.normalize()` 並保留舊未正規化鍵相容回退。

---

## ver1.5（2026-12-08）

多語系（Hybrid A+ 在地精準召回 ＋ 英文原圖橋接）與後端搜尋／爬蟲／重排全面升級（自動測試由 103 項增加至 112 項，全數通過；所有 HW8 與 Stage 0–6 課程公式維持 100% 相容）：

### 多語系在地精準召回與跨語系橋接
- **依 Unicode 腳本自動補在地梗圖詞（`SitePolicy.memeQueryFor`）**：修復含漢字日文被誤補繁中「梗圖」導致中文劫持的問題；改依腳本分流補齊（日文假名→`ミーム`、韓文→`밈`、西里爾→`мем`、漢字→`梗圖`、其餘拉丁語系→`meme`），並正確辨識各語系已有梗圖詞（`ネタ画像`、`짤`、`짤방`、`мем`、`mème`）以省去重複 API 呼叫。
- **Unicode 空格語系字詞邊界與正規式快取（`KeywordCounter`）**：將字詞邊界擴展至拉丁含重音、西里爾、希臘、阿拉伯、希伯來語系，根除歐／俄／阿／韓單字子字串假陽性（如 `кот` 誤中 `которая`、`été` 誤中 `répété`、`짤` 誤中 `짤막한`）；同步正規化阿拉伯文母音符號並快取編譯正規式。
- **查詢擴展與跨語系英文橋接（`QueryExpander` / `ImageRanker.matchLevel`）**：加入英／日／韓／法／西／德／俄多語停用詞與格式詞降權、無空格日文片假名切分（`猫ミーム面白い`）、高頻視覺概念跨英文原圖橋接，以及 `ImageRanker` 層的重音折疊（`drôle↔drole`）、平片假名互通（`ねこ↔ネコ`）與輕量英文單複數變體（`cats↔cat`）。
- **全語系 Stage 4 相關關鍵字（`RelatedTermExtractor`）**：改採分腳本 Unicode 斷詞，解決歐語重音字被切出亂碼與日韓俄阿 0% 召回問題；新增多語停用詞、社群分享按鈕過濾（`facebook`/`pinterest`/`twitter`/`sns`），並修復 `coveredDf` 誤吞查詢相鄰有效詞的邊界漏洞。

### 後端排序品質、防洗版與速度優化
- **修復 `/pages` 與 `/sites` 冒號查詢崩潰**：自動拆詞改由 `PageRankingController.autoKeywordsFromQuery` 直接建置 `Keyword`，避免 `Re:Zero` 報錯或 `10:30` 權重遭竄改，同時去除詞首尾標點並在 `memeFirst` 下套用格式詞降權。
- **同來源頁防洗版、全語系檔名與電商／素材站降權（`ImageRanker` / `SitePolicy`）**：加入同來源頁多樣性衰減（第 2/3/4+ 張依序 `×0.85/×0.72/×0.62`）；升級 `filenameText` 支援全語系並以 `O(n)` 線性時間濾除 UUID／長十六進位／TikTok `~tplv` 隨機雜湊；擴充多語系字典、小說、在地梗圖站與電商／去背素材／AI 提示詞農場降權（`amazon`、`ebay`、`shopee`、`redbubble`、`klipartz`、`pngegg`、`seaart.ai` 等）；修復 `fuseRrf` 合併保留雙邊 `resultPages`。
- **並行雙查詢、Jsoup 編碼偵測、防刷分與 BFS 避開導覽列**：`ImageSearchController` 改以雙執行緒並行送出原查詢與補強查詢（實測平均省下 `3.4s`）；`HtmlHandler` 改用 Jsoup 自動偵測 `<meta charset>`（修復 `Shift_JIS`/`EUC-KR`/`Windows-1251` 亂碼）、索引 `srcset`/`data-src`、向上擷取 `<a>` 外層文字、正規化快取並加入 `inFlight` 去重與 `robots.txt` 快取；`RankingEngine` 封堵梗圖站零主題詞刷分；`SiteExplorer` 與 `HtmlHandler.extractLinks` 優先探索正文與關鍵字連結以避開導覽列餓死。

---

## ver1.4（2026-12-04）

全新寫實電影級「深空星象觀測站（Cosmic Observatory）」前端視覺改版與 API 狀態聯動覺醒演出（自動測試由 102 項增加至 103 項，全數通過；所有 HW8 與 Stage 0–6 功能與安全規則維持 100% 相容）：

### API 狀態聯動與觀測者睜眼穿梭入場（DSH + Codex 美學融合）
- **後端安全狀態輸出**：於 `TavilySearchService`、`DemoModeAdvice` 與 `SearchController` 新增 `isApiConfigured()`、`apiReady`、`apiState` 及 `GET /api/status` 端點，僅回傳就緒布林與狀態碼（`ONLINE / REPLAY / STANDBY`），絕不將 `TAVILY_API_KEY` 外洩至前端。
- **DSH 風格極簡啟動 → 星際穿越與打字機歡迎詞 → 透明背景正面雙眸右眼傳送門開場（`eyes-front-closed.png` / `eyes-front-open.png`）**：
  - 待機畫面移除舊側臉人像，改以純淨深空終端呈現「系統尚未啟動」與 `/api/status` 狀態輪詢；將「預覽啟動動畫」與單一「直接進入」收納至右上角**橫拉式選單（`.boot-hmenu`）**，平時收折為極簡拉柄，懸停或點擊即向左橫拉展開。
  - 全站頁首移除「星圖中樞」彈窗與按鈕，右下角左右轉動鍵正中間配置 **Home 鍵（`[◀] [⌂] [▶]`）**：於四個子分頁按下 Home 鍵會星際躍遷返回星球主頁 `/`，僅在星球主頁 `/` 按下 Home 鍵時才會開啟啟動畫面；右上角保留純粹 API 狀態膠囊。
  - 接通 API（或點擊預覽）後，依序執行：「系統尚未啟動」編碼亂碼切換為「已成功連上系統」→ 面板淡出並展開第一段 3D 星際穿越特效 → 穿越中段居中打字機大字逐字打出 **「歡迎回來，迷因偵探」** 並以編碼色散特效消散 → 原創金屬銀睫星眸（透明背景純雙眸，眼尾主色調採銀白金屬光澤、右眼虹膜本體挖空並由上銀睫自然框住）於畫面中央浮現並緩緩睜開，於挖空右眼疊加上眼瞼投影、球面角膜景深與水潤高光，使底層真實 3D 神經網絡頁宛如真實倒映於瞳孔之中 → 鏡頭滑進右眼並以第二段星際穿越無縫抵達主頁。
- **物理級流體大氣層與廣義相對論寫實黑洞（`cosmic.js` WebGL GLSL）**：
  - 3D 神經網絡行星升級為**物理體積大氣模擬**：地表雲層依科氏力緯度差速與雙層域扭曲渦旋流動並投射實體雲影至海面／大陸，晨昏線呈真實瑞利散射夕陽暖橘紅移；外球殼大氣層採 4 步光線-球殼光學深度積分（指數氣壓標高瑞利散射＋Henyey-Greenstein 米氏前向輝光＋流動平流層氣流＋兩極磁極極光簾幕）。
  - `/sites`（180°）星域黑洞升級為**史瓦西零測地線光線追蹤黑洞**（`d²r/dλ² = -(3/2) r_s h² r / |r|^5`），具真實事件視界暗影、克卜勒差速磁流體湍流吸積盤、上下重力透鏡拱弧、愛因斯坦光子球亮環、相對論都卜勒聚束藍／紅移黑體輻射色溫與彎折背景愛因斯坦星弧。

### 寫實 WebGL 真 3D 多語文字神經網絡行星 ＋ 同步轉動之四張 3D 透視玻璃子分頁
- **純原生 WebGL GLSL 真 3D 行星引擎（`cosmic.js`，零外部套件依賴、離線可跑）**：
  - 逐像素 Fragment Shader 渲染 3D 高細分球體，含 3D FBM 大陸板塊與飄移雲層、海洋鏡面反光、日夜明暗交界線（Day/Night Terminator）、以及暗面閃爍的**地球夜間神經城市光網**。
  - 外球殼獨立體積 Fresnel 大氣散射光環、3D 球面曲率神經突觸弧線＋GPU 流動光纖脈衝、1,300 顆硬體 Depth Test 前後遮擋的 3D 土星級行星塵埃光環、以及 900 顆 3D 視差深空星場。
  - 同 4×4 MVP 相機矩陣投影的高清多語文字層，背對相機的文字自動被 3D 行星遮蔽，正面隨距離透視縮放並持續切換多國語言。
- **統一深邃天文暗空 ＋ 真實星座星圖 ＋ 3D 天球流星雨（`createCosmicPanorama`）**：調暗並統一四大星域的墨黑深空基調（第一眼渾然一體、細看呈現青藍／幽紫／深鈷／暗琥珀微差）；依真實銀道面高斯分布配置 1,750 顆恆星，內建 **8 座真實星座**（獵戶座、北斗七星、仙后座、天鵝座、天琴座、南十字座、天蠍座、獅子座）之星等光譜主星與幽明星圖連線，並於 WebGL 360° 全景星空中重現 3D 劃空流星雨。
- **神經網絡球跨頁唯一最近搜尋關鍵字 ＋ 全節點動態躍遷放大文字**：自動記錄使用者於四個子分頁最近搜尋的關鍵字（跨分頁去重，同名關鍵字僅計算一次），取消固定節點限制、讓多語詞彙與暖金搜尋關鍵字皆有機會在 3D 球面**所有節點**間動態隨機躍遷顯現，並大幅放大文字與柔暗描邊使其成為神經網絡球主體。
- **放大版黃道傾斜曲面環狀 3D 子分頁（`/search`、`/pages`、`/sites`、`/images`）**：移除人工外環線，恢復約 `9.7°` 傾斜黃道偏移巧思，並整體放大四片曲面子分頁卡片（寬度達 `456px`、預覽高 `108px`），取消強制面向使用者、沿圓環切面 360° 緊密公轉包圍中央自轉神經球。
- **四個子分頁背景與字體高對比調校**：依四個子分頁各自星空色溫（青藍銀河、黃金超巨星、皇家鈷藍黑洞、極光紫羅蘭星雲）配置專屬深色霧面可讀性防護層、多重文字陰影與高對比漸層主標色票，確保標題、公式、表單標籤與結果列表在耀眼星雲與黑洞前依然清晰易讀。
- **全站 360° 聯動全景動態星海穹頂 ＋ 子分頁底右星球點擊回主頁與環繞切換座**：主頁 `/` 與四個子分頁（`/search`、`/pages`、`/sites`、`/images`）全面啟用 WebGL 360° 全景深空穹頂與 1,550 顆 3D 恆星（青藍銀河核心 → 極光紫羅蘭星雲 → 星際重力透鏡黑洞吸積盤與面紗星雲 → 黃金超巨星自然日冕）；子分頁底右巨型 3D 神經網絡星球地平線上同步環繞四張 3D 透視衛星分頁卡片與 `◀` / `▶` 轉動鈕，拖曳空白星空、Shift+滾輪或點擊轉動鈕即可同步旋轉星球地平線、四張環繞子分頁與 360° 星海，**直接點擊底右 3D 神經網絡星球即可星際躍遷返回主頁 `/`**，點擊任一環繞子分頁則可直接攜帶查詢詞跨頁切換。

---

## ver1.3.1（2026-12-04）

修正「主題詞＋梗圖」查詢（如「國立政治大學 梗圖」）容易被不相關梗圖插隊的問題（自動測試由 101 項增加至 102 項，全數通過）：

- **格式輔助詞降權（`QueryExpander.GENRE_WEIGHT = 0.25`）**：當查詢同時包含主題詞與格式詞（`梗圖 / 迷因 / 表情包 / 貼圖 / meme / gif`）時，將格式詞基礎權重由 `1.0` 調降為 `0.25`，確保主題相關度主導 `K` 與 `V` 計分（純搜「梗圖」則維持 `1.0`）。並補上 `國立政治大學 ↔ 政大 / NCCU` 變體對照。
- **主題門檻控管 `M` 加權（Topic-Gated Meme Boost）**：於 `ImageRanker` 中，當候選池已有圖片命中主題詞時，完全未命中任何主題詞的無關梗圖不再獲得 `M`（`+0.25` / `+0.15`）加分，防止無關熱門梗圖插隊。

---

## ver1.3（2026-12-04）

針對實測查詢（如「發瘋啦 嚴厲斥責」、「都是同齡人」）出現的維基／翻譯／文化長文霸榜、`/sites` 名額被不可抓取社群站佔滿、以及 `/images` 被小說封面與影片縮圖擠壓等現象，全面升級三個分頁的排序與召回演算法（自動測試由 97 項增加至 101 項，全數通過）：

### 共用策略擴充（`SitePolicy`）
- **擴充翻譯／維基百科／百科文化降權（× 0.25）**：納入 `wikipedia.org`、Glosbe、Linguee、Reverso、DeepL、Cambridge/Yahoo 詞典、內容農場文化站，以及標題含「維基百科、翻譯、雙語例句、文化百科、傳統文化」等特徵（若標題明含梗圖／迷因字眼則豁免）。
- **新增分級非梗圖降權**：小說／書城／章節站（`× 0.35`）、新聞媒體（`× 0.45`）、影片平台縮圖（`× 0.65`，溫和降權以保留實況／迷因截圖彈性）。
- **新增不可由 Jsoup BFS 抓取之社群站清單（`UNCRAWLABLE_SOCIAL_HOSTS`）**：涵蓋 Instagram、Threads、Facebook、Reddit、X/Twitter、TikTok、小紅書、Dcard。
- **擴充梗圖站與特徵詞**：新增 LINE 貼圖、巴哈姆特圖床、Pinterest、表情包站與 `gif`、`貼圖`、`二創` 等特徵詞。

### 網頁排名 `/pages` 與網站排名 `/sites`
- **正向梗圖加權與長文頻次壓縮**：在 `q` 搜尋且 `memeFirst=true` 時（手動網址模式仍維持課程原始公式），對梗圖專門站或標題含梗圖特徵的網頁／網站給予 `× 1.6` 加權；非梗圖長文在 `/pages` 分數超過 5 後套用對數壓縮，防止長文靠重複詞頻輾壓短文本梗圖頁。
- **`/sites` 避開不可抓取社群站**：`TavilySearchService` 新增 `exclude_domains` 與可調 `max_results` 多載；`/sites` 在 `q` 模式搜尋時預設擴大候選至 15 筆並排除登入牆／反爬蟲社群站，且 `SiteRankingController.pickSites()` 改為兩階段挑站（優先挑可抓取網站，不足 5 個才補回，略過站透明記錄於「已略過網站」）。

### 圖片重排 `/images` 與查詢擴展
- **分級降權**：於 `ImageRanker` 套用分級雜訊／非梗圖降權（圖示與字典翻譯 `× 0.25`、小說封面 `× 0.35`、新聞配圖 `× 0.45`、影片縮圖 `× 0.65`），讓純梗圖優先排在前面。
- **拉開雙查詢 RRF 權重**：`ImageRanker.fuseRrf()` 調整為梗圖補強查詢 `1.6 / (10 + rank)` 搭配原查詢 `0.75 / (10 + rank)`，讓 `... 梗圖` 召回候選顯著主導前排。
- **中文語氣詞自動拆出核心變體**：`QueryExpander` 對長度 ≥ 3 且以語氣詞結尾的中文詞（如「發瘋啦」），自動補上去語氣詞核心（「發瘋」）作為 `0.5` 權重變體，避免因缺少語氣詞導致字面比對 0 分。

---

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
