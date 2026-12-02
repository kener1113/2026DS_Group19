# 圖片排序評估（固定案例重播）

為什麼要存檔：Tavily 每次回傳的圖片可能不同，直接比較會混入「這次剛好搜到」的運氣。
這裡先把每個案例的 Tavily 回應與來源頁 HTML 存下來，之後所有排序方法都在**同一份候選池**上比較。

| 檔案 | 內容 |
| --- | --- |
| `cases.json` | 10 個固定案例：查詢字串與 EXACT（目標圖）的判定標準 |
| `labels.json` | 人工標記：`{"c01": {"圖片網址": "EXACT", "另一張": "TEMPLATE"}}`，沒列出的都算 NO |
| `replay/<id>/tavily.json` | Tavily 原始回應（不含 API Key） |
| `replay/<id>/pages/` | 來源頁 HTML 與抓取紀錄（含失敗原因） |
| `replay/<id>/labeling.html` | 候選圖一覽，用瀏覽器打開來標記 |
| `results.md`, `results.csv` | 評估結果 |

## 執行（在 hw8-tavily-search 目錄）

```bash
mvn -q clean package
# 1. 存檔（會呼叫 Tavily，需要環境變數 TAVILY_API_KEY；已有存檔的案例會略過）
java -jar target/memedetective-hw8-1.0.0.jar --spring.main.web-application-type=none --eval.mode=capture --eval.dir=../eval
# 2. 產生標記用的一覽頁，打開 eval/replay/c01/labeling.html 等，把目標圖網址填進 labels.json
java -jar target/memedetective-hw8-1.0.0.jar --spring.main.web-application-type=none --eval.mode=sheets --eval.dir=../eval
# 3. 重播並計算指標（不連網路、不需要 Key）
java -jar target/memedetective-hw8-1.0.0.jar --spring.main.web-application-type=none --eval.mode=evaluate --eval.dir=../eval
```

要重抓某個案例，刪掉 `replay/<id>/` 再跑 capture；全部重抓加 `--eval.overwrite=true`（舊標記可能對不上新候選）。

## 指標

- **Recall@5 / Recall@10**：EXACT 是否在前 5／10 名。
- **Exact Hit@1**：第 1 名是否就是 EXACT。
- **MRR@10**：第一個 EXACT 名次的倒數（超過 10 名算 0）的平均。
- **Template Hit@5**：前 5 名是否有 EXACT 或 TEMPLATE。
- **好／同／差**：每個案例中，重排後第一個 EXACT 的名次比 API 原始順位前面、相同、後面的案例數。目標不在候選池的案例不計入。

注意：重排只改變順序，不會產生新候選。目標不在候選池時，任何排序方法都救不回來，要靠多查詢（RRF）或 Stage 4 擴充查詢。

## 版本控制

`replay/*/pages/`（第三方網頁原始 HTML）預設不上傳 GitHub（見 `.gitignore`），避免把別人的網頁內容散佈出去、也避免 repo 變大。
`tavily.json`、`labels.json`、`results.*` 會上傳。只有存檔的人能完整重播重排結果；其他組員要重跑請自己 capture。
