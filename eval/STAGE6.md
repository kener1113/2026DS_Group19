# Stage 6｜一般提示與搜尋技巧提示

用同一模型產生圖片搜尋詞，測量領域搜尋提示是否提高命中。模型只收到 cases.json 的 query 欄位。target 留給判圖者。每題兩個獨立輸入，以固定種子打亂執行順序，模型版本、temperature、推論設定及輸出限制相同。

```sh
python3 eval/stage6.py --model MODEL_ID --prepare-only --out requests.jsonl
python3 eval/stage6.py --model MODEL_ID --out stage6-runs.jsonl -- /path/to/model-adapter
```

Adapter 從 stdin 讀取一行 JSON，欄位為 model、temperature、system、user，向有權使用的模型送一次無工具、無對話歷史的請求。stdout 只輸出模型回覆的 JSON，例如 `{"query":"..." }`。金鑰由本機環境或已登入的 CLI 提供。若模型不支援 temperature 0，兩組固定使用同一個支援值並記錄。記錄 20 筆輸入、輸出、錯誤與時間。遇到模型錯誤時保留失敗列與原因。

以成功輸出的 query 呼叫相同 Tavily 影像設定，每個唯一 query 最多一次，保存帶時間的原始回應和固定候選池。把查詢映射成 eval 的 cases.json，各臂共用原本 target，評分時隱藏臂別與模型回覆。以 API 原始順位作主比較，按完全相同的 EXACT/TEMPLATE/NO/UNKNOWN 判準評圖。比較成對完整標記的 Recall@5/10、Exact Hit@1、MRR@10、Template Hit@5、首次 EXACT 改善／持平／退步、候選池 EXACT 覆蓋和 API 用量。模型無效輸出和抓取失敗須列出，公開完整成對樣本數。若再套 Java K+V，對兩臂同時執行，另列重排後結果。

本衝刺只驗證請求生成，未執行模型或 Stage 6 的 Tavily 比較。
