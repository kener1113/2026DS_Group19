# 圖片排序評估（固定案例重播）

固定 Tavily 回應和來源頁 HTML，才能把候選池與排序效果分開比較。10 題查詢與 EXACT 條件在 cases.json。人工標記以圖片網址為鍵，支援 EXACT、TEMPLATE、NO、UNKNOWN。未列出的圖也視為 UNKNOWN。NO 只適用於目視確認不相關的圖。評分依圖片畫面，避免由網址或 Tavily 描述推測。

在 repo 根目錄執行：

```sh
(cd hw8-tavily-search && ./mvnw clean test package)
jar=hw8-tavily-search/target/memedetective-hw8-1.0.0.jar
# capture 使用既有環境變數 TAVILY_API_KEY，既有存檔會略過。
java -jar "$jar" --spring.main.web-application-type=none --eval.mode=capture --eval.dir=eval
# 離線產生檢閱頁，圖片預覽時瀏覽器會向第三方來源請求圖片。
env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none --eval.mode=sheets --eval.dir=eval
# 審閱並寫入 labels.json 後，離線產生結果與每個方法的逐圖順序。
for mode in evaluate review; do
  env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none --eval.mode="$mode" --eval.dir=eval
done
python3 eval/partial-bounds.py eval/review-order.csv eval
```

重抓時建議另開評估目錄並複製 cases.json。覆寫會改變候選與人工標記的對應。快照包含 Tavily 原始回應、抓取完成時間、來源頁抓取結果及成功擷取的 HTML。第三方來源 HTML 預設由 .gitignore 排除，完整重播須取得原快照。截圖只用於判讀證據，重播排序採用儲存的文字訊號。

## 評分

- 固定池比較使用同一個原查詢的候選。比較 API、K 係數開啟、V 係數開啟、K+V。V 是 Tavily 圖片描述，沒有 OCR。重排各組仍共用 API 順位先驗、領域訊號、懲罰與多樣性衰減。K 涵蓋非 Tavily 圖片描述的加權文字證據，包含網頁欄位及圖片 URL 等欄位。
- Recall@5/10 是第一個 EXACT 是否在前 5/10 名的案例比例。Exact Hit@1 是第一名為 EXACT 的比例。MRR@10 是第一個 EXACT 名次的倒數平均，第 11 名之後得 0。Template Hit@5 允許 EXACT 或 TEMPLATE。
- 固定池排序的改善、相同、退步以第一個 EXACT 名次與 API 比較，排除兩者均沒有 EXACT 的案例。正式點估計只納入完整標記的案例。partial-bounds.py 另外輸出已知標記下的保守上下界，未知圖片在下界不給命中，在上界允許命中。逐案例 CSV 的名次 0 表示沒有找到該類候選，需搭配未知數判讀。
- 雙查詢獨立列出候選池大小、EXACT 是否在候選池、RRF 順位及該池上套用 K+V 後的名次。雙查詢配對需要兩池都完整標記。原查詢已有 meme／梗圖時，產品規則通常不送第二查詢。要驗證雙查詢，另建一份案例檔，保留同一 target 並使用未含此類詞語的查詢。雙查詢的收錄率和固定池排序的改善統計使用各自分母。

## 本機網站及 Stage 6

啟動網站，例如 `java -jar "$jar" --server.port=18081`。另一個終端執行 `bash eval/live-smoke.sh live-evidence` 保存實際 HTTP 回應。參照 STAGE6.md 產生與執行 LLM 配對輸入。
