# 困難案例測試：20 題草稿（未鎖定）

> 狀態：**DRAFT**。組員確認並 commit 鎖定版之前，不得用這些查詢抓取或判讀結果。完整欄位見 `draft.json`。

## 規則

- 題目依「目標梗圖」與「使用者會怎麼問」擬定，沒有跑過任何搜尋引擎；不得依 Tavily、Google 或 MemeDetective 的表現增刪或改寫題目。
- 鎖定時：組員可修改文字，但修改理由只能是題意不清或判準有歧義，不能是「這題太難／搜不到」。鎖定版 commit 後記下 SHA-256，之後才開始 capture。
- 判讀時 EXACT／TEMPLATE／NO／UNKNOWN 沿用現有 eval 規則；下列判準未涵蓋的情況記為 UNKNOWN 並寫原因，不事後改判準。
- 全部 20 題的結果都要進報告，包括失敗題。

## 流程

1. 組員檢查每題的查詢、EXACT、TEMPLATE 判準是否清楚（只能因題意不清修改，不能因為「搜不到」修改）。
2. 主控確認後把 `draft.json` 改名為 `cases.json`、`status` 改為 LOCKED，commit，並在報告記下 commit SHA 與檔案 SHA-256。
3. 鎖定後才跑 capture：單查詢與雙查詢 RRF 各抓一次，存下原始 Tavily 回應。
4. 盲測判讀（不顯示排序方法）→ evaluate：單查詢 vs RRF 召回、Tavily 原始順位 vs Java 修正版（同一候選池）、EXACT 與 TEMPLATE 分開算。

## 題目

| ID | 類型 | 查詢 | 目標梗圖 | 預期困難點 |
|---|---|---|---|---|
| h01 | 模糊視覺描述 | `動漫 戴眼鏡的男生 指著蝴蝶` | [Is This a Pigeon?](https://knowyourmeme.com/memes/is-this-a-pigeon) | 查詢沒有梗圖名稱也沒有「梗圖」字，召回只能靠畫面描述與圖片描述 V。 |
| h02 | 模糊視覺描述 | `青蛙布偶 拿杯子喝紅茶` | [Kermit Sipping Tea / But That's None of My Business](https://knowyourmeme.com/memes/kermit-sipping-tea-but-thats-none-of-my-business) | 「青蛙布偶」與 Kermit 名稱不同語，必須靠描述；同角色其他梗圖是強干擾。 |
| h03 | 模糊視覺描述 | `白髮老爺爺 坐在電腦前 拿著馬克杯 假笑` | [Hide the Pain Harold](https://knowyourmeme.com/memes/hide-the-pain-harold) | 圖庫網站本身有大量相似照片；會測到 stock photo 降權是否誤殺原圖。 |
| h04 | 模糊視覺描述 | `金髮女人 很困惑 旁邊飄滿數學公式` | [Confused Math Lady](https://knowyourmeme.com/memes/confused-math-lady) | 描述以「數學公式」為主，容易召回數學教材而非梗圖。 |
| h05 | 模糊視覺描述 | `黑人男生 用手指點太陽穴 一臉聰明` | [Roll Safe](https://knowyourmeme.com/memes/roll-safe) | 與既有題 c06 的「黑人＋表情」描述重疊，測試會不會混成另一個梗。 |
| h06 | 指定版本 | `galaxy brain 四格 原版 空白模板` | [Galaxy Brain / Expanding Brain](https://knowyourmeme.com/memes/galaxy-brain) | 要求「四格」且「空白」，大部分搜尋結果是填了字或格數不同的版本。 |
| h07 | 指定版本 | `evil kermit 兩格 黑帽 me inside me` | [Evil Kermit](https://knowyourmeme.com/memes/evil-kermit) | 與 h02 同角色；查詢混合英文與中文。 |
| h08 | 指定版本 | `Gru 計畫 四格 最後一格回頭` | [Gru's Plan](https://knowyourmeme.com/memes/grus-plan) | 電影官方圖片大量存在，且「四格」與「回頭」是版本細節。 |
| h09 | 指定版本 | `驚訝的皮卡丘 原圖 沒有字` | [Surprised Pikachu](https://knowyourmeme.com/memes/surprised-pikachu) | 要「沒有字」的原圖；商品圖與官方圖強干擾。 |
| h10 | 指定版本 | `change my mind 原版 校園桌子 招牌` | [Change My Mind](https://knowyourmeme.com/memes/steven-crowders-change-my-mind-campus-sign) | 幾乎所有網路上的版本都是改字版，原版反而少。 |
| h11 | 跨語言 | `стонкс мем` | [Stonks](https://knowyourmeme.com/memes/stonks) | 俄文音譯查詢；STONKS 是錯字，搜尋引擎可能自動校正成 stocks。 |
| h12 | 跨語言 | `棺桶ダンス ミーム` | [Coffin Dance / Dancing Pallbearers](https://knowyourmeme.com/memes/coffin-dance-dancing-pallbearers) | 日文描述一個迦納起源、英文圈命名的梗。 |
| h13 | 跨語言 | `perro cheems meme` | [Cheems](https://knowyourmeme.com/memes/cheems) | 西班牙文社群最流行；Doge 是同品種強干擾，測試會不會混淆。 |
| h14 | 跨語言 | `슬픈 개구리 밈` | [Feels Bad Man / Sad Frog (Pepe)](https://knowyourmeme.com/memes/feels-bad-man-sad-frog) | 韓文描述性查詢，沒有出現 Pepe 名字。標記時只收一般悲傷表情，帶仇恨符號的變體一律記 NO。 |
| h15 | 跨語言 | `尷尬 猴子 布偶 眼睛飄走` | [Awkward Look Monkey Puppet](https://knowyourmeme.com/memes/awkward-look-monkey-puppet) | 中文描述一個英文名稱的梗；「布偶」容易召回玩具商品。 |
| h16 | 歧義干擾 | `chad 梗` | [Yes Chad / Nordic Gamer](https://knowyourmeme.com/memes/yes-chad) | Chad 也是國名與人名。 |
| h17 | 歧義干擾 | `敲鼓的貓` | [Bongo Cat](https://knowyourmeme.com/memes/bongo-cat) | 沒有梗名稱，字面意思會直接召回真貓照片。 |
| h18 | 歧義干擾 | `彩虹貓` | [Nyan Cat](https://knowyourmeme.com/memes/nyan-cat) | 彩虹貓字面可指任何彩色貓圖案。 |
| h19 | 歧義干擾 | `臭臉貓` | [Grumpy Cat](https://knowyourmeme.com/memes/grumpy-cat) | 臭臉貓是一般形容詞；網路上大量真貓照片符合字面。 |
| h20 | 歧義干擾 | `蜘蛛人 互相指` | [Spider-Man Pointing at Spider-Man](https://knowyourmeme.com/memes/spider-man-pointing-at-spider-man) | 蜘蛛人官方圖片極多；真人重現版是 TEMPLATE 不是 EXACT，判讀時要分清楚。 |

與既有 10 題（c01–c10）不重複目標；h05、h13、h02/h07/h14 刻意與既有題或彼此形成干擾。

參考連結僅確認 Know Your Meme 頁面存在（HTTP 200／301），未用任何搜尋引擎試查題目。
