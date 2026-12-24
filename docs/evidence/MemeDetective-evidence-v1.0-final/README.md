# MemeDetective 書面報告附件：證據摘要

對應程式版本：GitHub `kener1113/2026DS_Group19` tag `v1.0-final`＝`main` commit `12243c4`。
本附件只包含結果表、測試摘要與工具腳本，不含截圖、圖片、API 金鑰或伺服器記錄。所有檔案都標明 commit 與類型（mock／replay／real API）。

| 資料夾 | 內容 | 對應報告章節 | 類型 |
|---|---|---|---|
| `1-acceptance/12243c4/` | 最終版驗收：25 項 smoke 逐案結果、限流測試、端到端 24 項摘要 | 6.4、附錄 B | real API |
| `1-acceptance/80b59b7/` | PR #12 合併後的同一套 25 項驗收 | 附錄 B | real API |
| `1-acceptance/replay-vs-live/` | `9486bf2` 錄製的真實結果與 `665aa2a` 離線重播的逐項比對 | 附錄 B | real API vs replay |
| `2-fixed-pool/3c58b70/`、`7c1b13c/`、`12243c4/` | 固定池 10 題的指標、逐題結果、失敗分析；`12243c4` 為 12/22 重算，與 `7c1b13c` 結果相同 | 6.2 | replay |
| `2-fixed-pool/e829145-first-kv/` | 第一版 K+V（12/08，`e829145`）的指標、逐題結果與錯誤分析 | 2.5、6.2 | replay |
| `3-stage6/gpt-6.2-sol-20261211/` | gpt 組結果、指標、逐題、標記（303 張由 AI 助理 Codex 看盲判截圖標記，未經組員逐張複核）、實驗設定 | 6.3 | real API＋replay |
| `3-stage6/gemini-20261222/` | Gemini 組 20 則答案、執行紀錄、指標、逐題、排序、標記（新增 101 張由組員盲判，其餘沿用 12/11 的 Codex 標記） | 6.3、附錄 C | real API＋replay |
| `tools/` | smoke 腳本與 Stage 6 輔助腳本（建立題目、判圖頁、合併標記） | 附錄 E | — |

說明：
- 固定池與 Stage 6 的原始 Tavily 快照及來源網頁 HTML 屬第三方內容，未放入附件；需要時可向組員索取完整快照重播。
- 指標區間的下界把未判定圖當錯、上界當對，不是信賴區間。
- 判圖者：固定池 10 題的標記由 AI 助理（Codex）看圖判定，未經組員逐張複核，判圖時沒有遮蔽名次與排序方法的紀錄，因此不視為盲判。Stage 6 的 12/11 標記由 Codex 看盲判截圖判定；Codex 同時是執行 gpt 組的工具，判圖可能有偏袒。12/22 新增的 101 張由組員以 `tools/make_labeler.py` 產生的盲判頁面判定。
