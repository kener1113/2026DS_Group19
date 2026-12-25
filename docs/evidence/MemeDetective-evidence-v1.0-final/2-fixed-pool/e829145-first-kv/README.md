# 第一版 K+V 的錯誤分析（replay，離線重播）

- 2026-12-08，基準 commit `e829145`，同一份 12/08 固定池快照。
- metrics.csv：Tavily 原始順序、只用 K、只用 V、第一版 K+V 與修正版的指標。
- per-case.csv：逐題結果。
- failure-analysis.csv：每題第一張正確圖、超越它的圖，以及各自的 P / K / V / M / 雜訊懲罰 / 多樣性衰減與最終分數（報告 2.5 節的 Two Buttons、Drake、黑人問號例子出自此檔）。
- 標記由 AI 助理（Codex）看圖判定，未經組員逐張複核。
