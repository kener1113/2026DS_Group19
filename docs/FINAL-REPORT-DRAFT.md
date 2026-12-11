# MemeDetective 期末報告（初稿）

> 初稿。技術數據以 `FINAL-REPORT-MATERIALS.md` 為單一正式來源，此處只組織章節與敘事。**標「待補」之處不得填推測值**。

## 摘要
MemeDetective 以 Java（Spring Boot）建在 Tavily 搜尋之上，針對「以文字描述找指定版本梗圖」重排結果，並為每張圖列出證據。專案涵蓋講義 Stage 0–6：關鍵字計數、頁面排名、網站排名、重排、語意分析、網站化、與 LLM 比較。主要誠實結論：在既有 10 題上，預設 Java 修正版**未明顯優於** Tavily 原始順位；其價值主要在可解釋性與雜訊過濾。困難題庫（20 題）尚待鎖定與評測。

## 1 動機與問題定義
（素材 §1）Exact-Version Meme Retrieval；使用者需求與一般圖搜的落差。

## 2 系統架構
（素材 §2）架構圖、元件與資料流；DemoCache 的 record／replay 與標示規則。

## 3 資料結構與演算法
（素材 §3 表格）逐項說明用途與複雜度：PriorityQueue、ArrayDeque BFS、PageTree、TTL-LRU、HashMap／HashSet、EnumMap、ConcurrentHashMap。

## 4 排序方法
（素材 §4）Page／Site Ranking 公式；圖片三種模式；RRF（權重 0.75／1.6、k=10）；可解釋性設計。

## 5 Stage 0–6 完成度
（素材 §5）每個 Stage 的實作、路徑、驗證方式與狀態；Stage 5 說明零預算部署調查（Cloudflare Quick Tunnel 供 Demo、Render Free 為長期方案，**未實際部署**）；Stage 6 說明方法與限制。

## 6 實驗與結果
- 6.1 固定池 10 題（素材 §6.1）
- 6.2 系統驗收：150 tests、E2E 24/24、重播 24/24、Smoke 16/16、Stage 4 連續 9/9（素材 §6.2）
- 6.3 困難題庫 20 題，A–G 七組：**待補**（題庫未鎖定；參考圖／來源／確認 0/20）
- 6.4 Stage 6 LLM 比較：10 題結果（素材 §6.4）；與 ChatGPT／Gemini／DeepSeek 直接問答的比較：**待補**
- 6.5 討論：Conservative 與 Tavily 原始順位的差距、召回上限（蛤貓、This Is Fine 皆找不到）、固定池熟悉題的偏差。

## 7 限制
（素材 §7）七項，加上：Stage 4 主題偏移；小樣本；Domain-Aware 非獨立測試。

## 8 公平性與實驗倫理
鎖定前不使用正式查詢查看引擎表現；UNKNOWN 不當 NO；標籤在解讀前凍結；全部 20 題含失敗題都進報告；local-memes 在正式評測為空；API key 只走環境變數，舊 key 已需撤銷。

## 9 結論與未來工作
OCR（Apple Vision 3/4 vs Tesseract 0/6 的初步觀察）、圖片內容理解、公開部署與限流、Taiwan 梗圖題庫擴充。

## 附錄
A. 專案與測試證據清單（commit SHA 與類型：mock／replay／real）　B. 題庫與判準（鎖定後附）　C. 重現指令（`eval/README.md`、`STAGE6-FORMAL.md`）
