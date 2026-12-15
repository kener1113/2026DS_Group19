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

| Maven（mock） | `665aa2a` | **150 tests，0 failures／errors／skips**（新增重播標示測試 2 個） |
| 離線 Demo 重播：用 `9486bf2` 錄的 24 個請求，`demo.mode=replay` | `665aa2a` | 與 `9486bf2` 真實 API 結果 **24/24 完全相同** |
| 真實 Tavily Smoke：/search、/pages（中、日）、/images 4 個查詢（英、中、日、😂）× 3 種模式、XSS | `665aa2a` | **16/16 回 200**；沒有重播標示、沒有本機圖、XSS 已跳脫 |
| 真實 Tavily Stage 4 迭代：英、中、日各 1 題 /sites → 取第 1 個相關詞 → 再搜尋＋Site Ranking | `665aa2a` | **3/3** 第二輪都完成 Site Ranking，見 5.1 |
| Maven（mock），合併 `fix/replay-boot-label`（`ec75928`）後 | `8dd206c` | **150 tests**，0 failures |
| 離線重播（`9486bf2` 的錄製）vs 真實結果 | `8dd206c` | 24/24 完全相同 |
| 真實 Tavily Stage 4 連續 3 輪（英、中、日） | `8dd206c` | **9/9** 輪完成 Site Ranking，見 5.1.1 |
| Maven（mock），合併 main `a849f5c` 後 | `7c1b13c` | **157 tests**，0 failures（組員新增 7 個） |
| 固定池重播（鎖定標記） | `7c1b13c` | API、修正版的指標與排序和 `3c58b70` **逐位元相同**；Domain-Aware 因新錨點公式重算，見第 7 節 |
| 離線重播（`9486bf2` 的錄製）vs 真實結果 | `7c1b13c` | 18/24 完全相同；另 6 個（蛤貓、😂 × 3 模式）排序、第 1 名、分數都相同，只差 IG／Threads 貼文改成官方內嵌後 `<img>` 少了 4 張和 1 張 |
| 真實 Tavily Smoke：/search、/pages（中、日）、/images 英中日＋😂 × 3 模式、XSS | `7c1b13c` | **16/16** 回 200；無重播標示、無本機圖、XSS 已跳脫 |

`9486bf2` 和 `3c58b70` 只差證據清單的顯示，固定池排序逐位元相同；`665aa2a` 只改重播模式的開機文案與提示，不影響排序。

## 5. Stage 0–6 課程對照（依郁方老師 Lec3 講義）

| Stage | 講義要求 | 我們的實作 | 主要類別（`hw8-tavily-search/src/main/java/tw/edu/nccu/memedetective/`） | 操作路徑 | Demo 案例 |
|---|---|---|---|---|---|
| 0（HW3） | Keyword Counting：給一個網址和關鍵字，回傳出現次數 | 抓網頁可見文字，NFKC 正規化（全半形統一）、轉小寫後計數 | `ranking/KeywordCounter`、`HtmlHandler` | `/pages`（手動網址＋關鍵字，表格每格是次數） | 例：knowyourmeme This-Is-Fine × `dog, fire, meme` |
| 1（30%+） | Page Ranking：給一組關鍵字與網址，依自訂分數排序，回傳名次、分數與各關鍵字次數 | `PageScore = Σ count(k) × weight(k)`，用 `PriorityQueue` 取出排名；抓取失敗保留原因、不排名 | `ranking/KeywordParser`、`Keyword`、`RankingEngine`、`PageRankingController` | `/pages` 填「網址」與「關鍵字:權重」（最多 10 個網址） | 例：數個梗圖網址 × `dog:2, fire:2, meme:1` |
| 2（50%+） | Site Ranking：給一組網站與關鍵字，連同子網頁一起計分，回傳名次、分數與子網頁樹（每個節點的關鍵字次數） | `ArrayDeque` BFS 逐層探索（同 host、深度 ≤ 2、每站 ≤ 12 頁、遵守 robots.txt），建 `PageTree`；`SiteScore = RootScore + 0.5 × 平均(Top-3 相關子頁 PageScore)` | `ranking/SiteExplorer`、`PageTree`、`PageNode`、`RobotsRules`、`SiteRankingController` | `/sites` 填「起始網址」（最多 5 個） | 例：imgflip This-Is-Fine 模板頁 |
| 3（70%+） | Refine the rank of Google：只給關鍵字，用搜尋引擎找網址，再套 Stage 2 排序 | Tavily 取得前 5 個不同網站，套 Stage 2 重排；同樣思路延伸到網頁（`/pages?q=`）與圖片（`/images`，三種排序可切換） | `TavilySearchService`、`SiteRankingController`、`PageRankingController`；圖片：`image/ImageRanker`、`QueryExpander`、`ranking/SitePolicy`、`EmojiCatalog`、`KaomojiCatalog`、`ImageSearchController` | `/sites?q=`、`/pages?q=`、`/images?q=` | 黑人問號 梗圖、distracted boyfriend meme、猫ミーム |
| 4（80%+） | Semantics Analysis：從找到的網站推導相關關鍵字，並反覆做 Stage 3 | 比較前 2 名網站與其餘網站的詞頻（以網站為單位）取出相關詞；點相關詞就以「原查詢＋相關詞」重新搜尋並執行 Site Ranking | `ranking/RelatedTermExtractor`、`RelatedTerms` | `/sites` 的「Stage 4 · 相關關鍵字」（也出現在 `/pages`） | 見 5.1 實測 |
| 5（90%+） | Publish Your Work Online/App：為搜尋引擎建立網站／服務 | Spring Boot + Thymeleaf 網站，首頁＋四個功能頁，支援手機；Demo 錄製／重播 | `MemeDetectiveApplication`、各 Controller、`templates/*.html`、`static/`、`DemoCache`、`DemoModeAdvice` | `/`、`/search`、`/pages`、`/sites`、`/images` | 桌機與手機（375 px）；部署見 5.2 |
| 6（100%+） | Compare with LLM Models：把搜尋技巧包成 prompt，蒐集並比較 ChatGPT、Gemini、DeepSeek 等的輸出 | 已有配對請求產生器（一般 prompt vs 加入我們搜尋技巧的 prompt）；**尚未執行真實模型** | `eval/stage6.py`、`eval/STAGE6.md` | 命令列 | 待實驗 |

`/search` 是 HW8 的 Tavily 主搜尋頁，是 Stage 3 的資料來源，不單獨算一個 Stage。離線排序評估（`eval/EvaluationRunner`、`RankingTrace`、`Metrics`、`eval/*.py`）支撐 Stage 3 圖片重排的成果數據。

### 5.1 Stage 4 實測（真實 Tavily，`665aa2a`，12/11）

每題先跑 `/sites?q=查詢`，取「Stage 4 · 相關關鍵字」第 1 個詞，用頁面上的連結（原查詢＋相關詞）再跑一次 `/sites`。

| 查詢 | 第一輪前 5 網站 | 相關詞（前 8） | 第二輪查詢 | 第二輪前 5 網站 |
|---|---|---|---|---|
| distracted boyfriend meme | dailydot.com、asmr.education、memesguy.com、screenrant.com、en.wikipedia.org | millions、sweater、stay、damn、specialized、chart、track、feelings | distracted boyfriend meme millions | grokipedia.com、www.meme0.com、www.recordstrivia.com、memesguy.com、en.wikipedia.org |
| 黑人問號 梗圖 | www.juksy.com、news.gamme.com.tw、kidsmedia.com.tw、ent.ltn.com.tw、evchk.fandom.com | 動漫、宅宅、潮流、正妹、華德、徵才、潮鞋、男生穿 | 黑人問號 梗圖 動漫 | vocus.cc、onepage.nownews.com、memes.tw、www.soogif.com、www.bilibili.com |
| 猫ミーム | retro-spot.com、cm-net.tokyo、pet-info.event.rakuten.net、heihouworld.com、dic.pixiv.net | 人々、トレンド、活用、ユーモア、ユーモラス、今後、これらの、サービス | 猫ミーム 人々 | memelabo.com、zh.moegirl.org.cn、mzh.moegirl.org.cn、baike.baidu.com、dic.pixiv.net |

迭代流程三種語言都能完成（每輪 11–18 秒）。限制：相關詞會混入網站版面或廣告用語（例如 徵才、潮鞋、millions、これらの），第 1 個相關詞不一定是好的延伸詞；依主控決策本輪不新增規則，報告照實列為限制。

### 5.1.1 Stage 4 連續迭代（真實 Tavily，`8dd206c`，12/11）

每一輪都用頁面上第 1 個相關詞的連結進入下一輪，共 3 輪。

| 鏈 | 輪 | 查詢 | 秒 | 前 5 網站 | 相關詞（前 5） |
|---|---|---|---|---|---|
| distracted boyfriend meme | 1 | distracted boyfriend meme | 9.3 | dailydot.com、asmr.education、memesguy.com、screenrant.com、en.wikipedia.org | millions、sweater、stay、damn、specialized |
| distracted boyfriend meme | 2 | distracted boyfriend meme millions | 16.1 | en.wikipedia.org、www.boredpanda.com、fstoppers.com、www.inman.com、hannahgilles.medium.com | english、pages、woman、daily、richard dawkins |
| distracted boyfriend meme | 3 | distracted boyfriend meme millions english | 18.0 | grokipedia.com、dailydot.com、www.recordstrivia.com、english.elpais.com、en.wikipedia.org | formerly、reaction、directed、unexpected、done |
| 黑人問號 梗圖 | 1 | 黑人問號 梗圖 | 16.6 | www.juksy.com、news.gamme.com.tw、kidsmedia.com.tw、ent.ltn.com.tw、evchk.fandom.com | 動漫、宅宅、潮流、正妹、華德 |
| 黑人問號 梗圖 | 2 | 黑人問號 梗圖 動漫 | 5.2 | vocus.cc、onepage.nownews.com、www.bilibili.com、baike.baidu.com、memes.tw | 生活、爆紅、媒體、歧視、尼克楊 |
| 黑人問號 梗圖 | 3 | 黑人問號 梗圖 動漫 生活 | 6.9 | chill.juksy.com、vocus.cc、onepage.nownews.com、cacaomag.co、www.mpweekly.com | 查看更多、打擊、換新、輪流、協議 |
| 猫ミーム | 1 | 猫ミーム | 10.1 | retro-spot.com、cm-net.tokyo、pet-info.event.rakuten.net、heihouworld.com、dic.pixiv.net | 人々、トレンド、活用、ユーモア、ユーモラス |
| 猫ミーム | 2 | 猫ミーム 人々 | 8.3 | trendnonews.hatenablog.com、cm-net.tokyo、oggi.jp、www.blackview.hk、baike.baidu.com | ネットミーム、コミ、モテ、誤解、スピリチュアル |
| 猫ミーム | 3 | 猫ミーム 人々 ネットミーム | 8.8 | www.r-jc.jp、oggi.jp、www.yamanashibank.co.jp、baike.baidu.com、dic.pixiv.net | バズ、写真、ネタ、募集、漫画 |

9/9 輪都完成 Site Ranking。限制：迭代會逐輪偏離主題（例如第 3 輪出現 english、查看更多、バズ 這類版面或泛用詞），相關詞品質需要在報告中照實說明；本輪不新增規則。

### 5.2 Stage 5 部署現況與零新增預算方案（Demo 用 Cloudflare Quick Tunnel，12/15 實測可用）

現況：網站在本機可完整操作，手機 375 px 寬度下 `/images`、`/sites` 沒有水平溢出；`application.properties` 綁定 `127.0.0.1`，repo 沒有 Docker 或雲端設定。

| 方案 | 費用 | 優點 | 限制與風險 |
|---|---|---|---|
| A. 本機執行＋Cloudflare Quick Tunnel（`cloudflared tunnel --url http://localhost:8080`） | 免費、不需帳號 | 不改程式；網址只在 Demo 期間存在；金鑰留在本機 | 隨機 trycloudflare.com 網址、電腦要開著；官方定位為測試用途，無 SLA，200 個同時請求上限 |
| B. Render Free Web Service（Docker） | 免費 | 固定網址、GitHub 自動部署 | 閒置 15 分鐘後休眠，喚醒約 1 分鐘；每月 750 小時；需新增 Dockerfile，並以環境變數 `SERVER_ADDRESS=0.0.0.0` 開放對外；Spring Boot 在小規格記憶體可能吃緊（未實測） |
| C. Koyeb、Fly.io、Railway、Cloud Run、Oracle Free 等 | 多數需要信用卡驗證或試用額度 | — | 不符合「零新增預算、不綁卡」，不建議 |

共通風險：公開網址會讓任何人消耗 Tavily 額度。程式目前只有 `/sites` 有同時請求上限（2），沒有全站流量限制；公開部署前需要決定是否加存取限制或只在 Demo 時段開放。金鑰一律用平台的環境變數，不進 repo。

決定：12/17 Demo 用方案 A（Demo 期間短暫公開，結束即關）；報告中說明可用方案 B 長期部署。

12/15 實測（真實 Tavily，程式 `7c1b13c`，Mac 本機 port 18090，cloudflared 2026.12.0）：透過 `https://….trycloudflare.com` 公開網址，首頁、`/api/status`、`/images`（蛤貓 約 5.7 秒／98 張；黑人問號 Domain-Aware 約 5 秒）、`/pages`（約 3.9 秒）、`/sites`（猫ミーム 約 12.8 秒）全部 HTTP 200；手機寬度 375 px 版面正常、無水平溢出。測完立即關閉，網址失效。注意：tunnel 啟動後前 5–15 秒會回 Cloudflare Error 1033，要等 `Registered tunnel connection` 才給出網址。

另一個 Demo 風險（12/15 用 Chrome 159 實測）：簡報從 `kener1113.github.io` 開啟時，內嵌 Demo 視窗連 `http://127.0.0.1:8080` 會被 Chrome 的本機網路存取限制擋下（有頭瀏覽器會跳出存取區域網路的詢問，須按允許）；同一份簡報從本機開啟則正常。最穩的做法是先開 tunnel，在簡報 Demo 頁按 📱 貼上 https 公開網址，內嵌視窗改走公開網址。

資料來源：Render 官方免費方案說明 <https://render.com/docs/free>；Cloudflare Quick Tunnel 說明 <https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/do-more-with-tunnels/trycloudflare/>（12/11 查詢）。

### 5.3 Demo 方式

Demo 採真實搜尋，網路有問題時改用明確標示的離線重播（`--demo.mode=replay`），不把重播當作即時搜尋。

**重播只保存 HTML 所需的 Tavily 回應與來源頁，不保存圖片本身**：`/images` 的圖片仍直接從原網站載入（例如 img.vocus.cc、img.ltn.com.tw），完全斷網時頁面的文字、分數與排序都會出現，但圖片不會顯示。斷網 Demo 需要另外處理圖片（例如事先截圖），或在有網路但 Tavily 不可用時使用重播。

正式 Demo 與網路搜尋評估都不使用本機梗圖庫：repo 不含 `local-memes/`（`.gitignore` 排除），啟動時另加 `--local-memes.dir=/nonexistent` 確保即使資料夾存在也不會融合。

### 5.4 重播資料保存位置（主控電腦，非 repo）

`~/Data Structure/memedetective-evidence/`，內含 `SHA256SUMS-replay.txt`：

| 資料夾 | 錄製時的 commit | 內容 | 大小 |
|---|---|---|---|
| `replay-9486bf2-mac-branch` | `9486bf2`（本分支；之後只改顯示與文件，排序相同） | 24 個請求：6 個 /images 查詢 × 3 模式、/search、/pages、/sites、惡意輸入 | 33 MB，133 檔 |
| `replay-8ad1803-other-branch` | `8ad1803`（草稿 PR #11 的分支） | 32 個請求：英、中、日各 2 個查詢＋😂 | 63 MB，264 檔 |

### 5.5 Demo 備援截圖（12/15，真實 Tavily，`7c1b13c`）

網路或現場網站出問題時使用。檔案在 Mac 的 `~/Data Structure/memedetective-evidence/demo-backup-screenshots/`（不進 repo），清單與拍攝條件見該資料夾的 README.md。涵蓋：首頁、Stage 0・1 `/pages`、Stage 2 子網頁樹、Stage 3 `/sites?q=`、Stage 4 相關詞第 2 輪、`/images` 三種排序（預設、API、Domain-Aware two buttons）、手機版。截圖只代表 12/15 當下的搜尋結果。

## 6. 期末交付清單（12/17 前）

- [ ] 6 分鐘簡報：Project Interests、Key Ideas、Achievements
- [ ] 6 分鐘現場 Demo：依 Stage 0–6 展示（見上表）
- [x] Stage 5 部署方式：Demo 用 Cloudflare Quick Tunnel（12/15 實測可用，見 5.2）
- [ ] 上傳 final report
- [ ] 上傳 source code
- [ ] Stage 6 真實模型實驗結果：一個模型已完成（PR #13）；第二個模型（例如 Gemini）待補
- [ ] 困難題庫鎖定後的排序比較，決定最終預設排序

## 7. 固定池重播結果（commit `3c58b70`，離線，非新題庫）

括號是 UNKNOWN 造成的上下界；共 10 題，保留組 5 題。

| 方法 | Exact Hit@1 | MRR@10 | 前 5 名 EXACT／NO（50 個位置） | 保留組 Hit@1 |
|---|---|---|---|---|
| Tavily 原始順位 | 80% | .800–.811 | 19／7 | 80% |
| Java 修正版（預設） | 80% | .800 | 24／6 | 80% |
| Domain-Aware（λ0.4 μ0.6，組員，`3c58b70` 舊錨點） | 80% | .800–.827 | 23／3 | 80% |
| Domain-Aware（λ0.4 μ0.6，`7c1b13c` 雙向錨點 a849f5c） | 80% | .800–.834 | 21／4 | 80% |
| 舊參數 λ1 μ1（同一新公式） | 70–80% | .733–.817 | 23／4 | 60–80% |

和 PR #7 時（`17d5a93`）相比，修正版的指標完全相同；Domain-Aware 是新公式，沒有直接的舊數字可比。

注意：組員的新公式是在這 10 題公開之後開發的，固定池對它不一定是獨立測試；困難題庫鎖定後的結果才是兩種排序的公平比較。

`7c1b13c` 合併 main 的 `a849f5c`（組員 12/12 直接推到 main）：Domain-Aware 的錨點 S 改成雙向（相似加分、同語系明顯不符扣分），並在多樣性衰減前套用。固定池上 Hit@1 不變、MRR 上界 .827 → .834，但前 5 名 EXACT 23 → 21、NO 3 → 4、UNKNOWN 4 → 7。這是凍結後的公式修改，且是在固定池公開後開發，不算獨立測試。

## 8. 尚未解決的風險

1. **修正版在真實查詢會換掉第 1 名**：`two buttons meme sweating` 今天的 Tavily 第 2 名（檔名是 two-buttons-sweating-character，很可能只有冒汗那格；依 c09 判準是 TEMPLATE，尚未人工標記）有很強的 alt 證據，修正版把它排到第 1，Tavily 第 1 名的完整模板（EXACT）掉到第 2。
2. **固定池的 Tavily 結果和今天不同**：「黑人問號 梗圖」今天的 Tavily 第 1 名是一張在固定池被標為 NO 的圖。真實 Demo 的排序無法由固定池保證；現場網路有問題時改用明確標示的重播。
3. **alt＝標題的誤判**（自由娛樂 logo、JUKSY 標籤頁）仍在，Codex 的 A／B／C 實驗尚未合入。
4. **本機梗圖庫**目前只要 `local-memes/` 資料夾存在就會融合，沒有網站上的開關；Demo 若要展示純網路結果，執行時不要放這個資料夾，或加 `--local-memes.dir=/nonexistent` 指到不存在的路徑（不要留空，空字串會變成目前資料夾）。
5. Stage 5 只在 Demo 期間用 tunnel 公開（見 5.2），沒有長期部署；Stage 6 只比了一個模型（PR #13）。
6. 困難題庫尚未鎖定，本版本沒有用它調任何參數。
7. 斷網重播不會顯示圖片（見 5.3）。
8. 依主控決策暫停新增排序規則；Two Buttons 單一案例不追加規則。
9. Stage 4 相關詞會混入網站版面與廣告用語（見 5.1）。
10. 評估工具目前沒有「雙查詢 RRF＋Java 修正版」（困難題庫 D 組）這個變體，capture 前需要補上（只改評估工具，不改排序）。
11. `a849f5c` 是排序凍結後直接推到 main 的修改，並新增 IG／Threads 官方內嵌（從 instagram.com／threads.net 載入 iframe）；內嵌在斷網重播時同樣無法顯示。
