# 困難案例測試：20 題草稿 v2（未鎖定）

> 狀態：**DRAFT v2**。組員補上參考圖與來源網址、主控確認並 commit 鎖定版之前，**不得**用這些查詢抓取或判讀任何結果。完整欄位見 `draft-v2.json`（v1 在 git 歷史 commit 7942828）。

## 規則（沿用 v1）

- 題目依「目標梗圖」與「使用者會怎麼問」擬定，沒有跑過任何搜尋引擎；不得依 Tavily、Google 或 MemeDetective 的表現增刪或改寫題目。
- 鎖定時：組員可修改文字，但修改理由只能是題意不清或判準有歧義，不能是「這題太難／搜不到」。鎖定版 commit 後記下 SHA-256，之後才開始 capture。
- 判讀時 EXACT／TEMPLATE／NO／UNKNOWN 沿用現有 eval 規則；下列判準未涵蓋的情況記為 UNKNOWN 並寫原因，不事後改判準。
- 全部 20 題的結果都要進報告，包括失敗題。

## v2 修改對照

主控審查用的代號（A3、B1…）和 v1 檔案的 h01–h20 編號不同；下表是依修改內容判斷的對應，若對錯請直接改。

| 主控代號 | 對應題 | 修改 |
|---|---|---|
| A3 | h20 | 明確區分雙人動畫原版（EXACT）、三人真人版與其他動畫重繪（TEMPLATE）。 |
| B1 | h06 | 刪除查詢中的「原版」（原始流行版本並非四格空白），查詢與 EXACT 都是「四格＋空白」。 |
| B3 | h08 | 原 Gru 計畫題替換為「指定圖片內文字」的中文梗圖（候選，需組員確認）。 |
| B5 | h10 | 原 Change My Mind 題替換為「指定角色與動作原版、二創算 TEMPLATE」的題目，避開與 c03 類似的「照片原版 vs 改圖」。 |
| C2 | h12 | EXACT 明確指定人數、服裝、棺材位置與全身同框構圖。 |
| C5 | h11 | 改為俄文視覺描述，不再出現 Stonks 音譯。 |
| D1 | h14 | EXACT 只限 Feels Bad Man 單一版本，其他 Pepe 表情算 TEMPLATE。 |
| D3 | h18 | 明確指定 Nyan Cat 的構圖（面向、彩虹方向、背景）。 |
| D4 | h19 | 原照（EXACT）與加字／合成圖（TEMPLATE）分開，不再同時算 EXACT。 |

其他 11 題（h01–h05、h07、h09、h13、h15–h17）未修改。

## 組員要補的欄位

每題補三個欄位，補完才可鎖定：

- `reference_image_url`：符合 EXACT 判準的一張參考圖網址（從參考頁或原始出處取得，**不要**用搜尋引擎搜題目的查詢字來找）。
- `reference_source_url`：參考圖所在頁面或原始出處。
- `reference_checked_by`：確認人與日期。

人工確認時若發現題目本身有問題（例如目標不唯一、參考頁和判準不符），在 PR 留言提出，由主控決定修改，不因「搜不到」修改。h08、h10 是候選題，請特別確認 `status_note`。

## 題目

| ID | 類型 | 查詢 | 目標 | EXACT 摘要 |
|---|---|---|---|---|
| h01 | 模糊視覺描述 | `動漫 戴眼鏡的男生 指著蝴蝶` | [Is This a Pigeon?](https://knowyourmeme.com/memes/is-this-a-pigeon) | 1990 年代動畫截圖：戴眼鏡的男子伸手指向一隻蝴蝶（可有或沒有 Is this a pigeon? 字幕與其他標籤… |
| h02 | 模糊視覺描述 | `青蛙布偶 拿杯子喝紅茶` | [Kermit Sipping Tea / But That's None of My Business](https://knowyourmeme.com/memes/kermit-sipping-tea-but-thats-none-of-my-business) | Kermit 拿著印有 Lipton 的紙杯、杯子靠近嘴邊的那張照片（可有上下文字）。 |
| h03 | 模糊視覺描述 | `白髮老爺爺 坐在電腦前 拿著馬克杯 假笑` | [Hide the Pain Harold](https://knowyourmeme.com/memes/hide-the-pain-harold) | András Arató 的原始圖庫照片：坐在筆電前、手持馬克杯、勉強微笑。 |
| h04 | 模糊視覺描述 | `金髮女人 很困惑 旁邊飄滿數學公式` | [Confused Math Lady](https://knowyourmeme.com/memes/confused-math-lady) | 巴西連續劇女演員（金髮）困惑表情，畫面疊上幾何圖形與數學公式。 |
| h05 | 模糊視覺描述 | `黑人男生 用手指點太陽穴 一臉聰明` | [Roll Safe](https://knowyourmeme.com/memes/roll-safe) | Kayode Ewumi 在短劇中用食指點太陽穴、微笑看鏡頭的截圖（可有上下文字）。 |
| h06 | 指定版本 | `galaxy brain 四格 空白模板` | [Galaxy Brain / Expanding Brain](https://knowyourmeme.com/memes/galaxy-brain) | 四格直式模板：每格左側文字欄空白，右側大腦由小到大、第四格發光；圖上沒有任何填字。 |
| h07 | 指定版本 | `evil kermit 兩格 黑帽 me inside me` | [Evil Kermit](https://knowyourmeme.com/memes/evil-kermit) | Kermit 面對穿黑色斗篷的 Kermit 的那一張照片（可有 Me: / Me inside: 文字）。 |
| h08 | 指定版本 | `我不要你覺得 我要我覺得 梗圖` | 「我不要你覺得，我要我覺得」綜藝節目字幕截圖（明學）（參考頁待補） | 綜藝節目《中餐廳》中黃曉明說這句話時的截圖，畫面字幕就是「我不要你覺得，我要我覺得」原句。 |
| h09 | 指定版本 | `驚訝的皮卡丘 原圖 沒有字` | [Surprised Pikachu](https://knowyourmeme.com/memes/surprised-pikachu) | 寶可夢動畫中皮卡丘張大嘴巴的單張截圖，畫面上沒有任何梗文字。 |
| h10 | 指定版本 | `海綿寶寶 學雞 歪頭 嘲諷 原圖` | [Mocking SpongeBob](https://knowyourmeme.com/memes/mocking-spongebob) | 海綿寶寶動畫截圖：海綿寶寶彎腰、頭往一側歪、雙臂像雞翅膀張開的那一格原圖（可有上下交錯大小寫文字）。 |
| h11 | 跨語言 | `мем лысый мужчина в костюме на фоне растущего графика` | [Stonks](https://knowyourmeme.com/memes/stonks) | 3D 光頭人（Meme Man）穿西裝、側身站在上升的股價圖前，畫面有 STONKS 字樣的那一張。 |
| h12 | 跨語言 | `棺桶ダンス ミーム` | [Coffin Dance / Dancing Pallbearers](https://knowyourmeme.com/memes/coffin-dance-dancing-pallbearers) | 迦納抬棺隊的照片或影片截圖：4–6 名穿黑色西裝（常戴墨鏡）的男性，棺材扛在肩上，全身入鏡、多人同框，正在擺動作或踏步。 |
| h13 | 跨語言 | `perro cheems meme` | [Cheems](https://knowyourmeme.com/memes/cheems) | Cheems（柴犬 Balltze）坐著、表情委屈的那張原圖，或常見的 Cheems 去背頭像。 |
| h14 | 跨語言 | `슬픈 개구리 밈` | [Feels Bad Man / Sad Frog (Pepe)](https://knowyourmeme.com/memes/feels-bad-man-sad-frog) | 「Feels Bad Man」原版：Pepe 青蛙正面半身，眼皮下垂、嘴角向下的悲傷表情，沒有流淚；可有 feels… |
| h15 | 跨語言 | `尷尬 猴子 布偶 眼睛飄走` | [Awkward Look Monkey Puppet](https://knowyourmeme.com/memes/awkward-look-monkey-puppet) | 猴子布偶先看側邊、再把眼睛轉開的兩格截圖（或其中一格的常見單張版）。 |
| h16 | 歧義干擾 | `chad 梗` | [Yes Chad / Nordic Gamer](https://knowyourmeme.com/memes/yes-chad) | 金髮大鬍子男子側臉的黑白線稿（常配 Yes. 文字）。 |
| h17 | 歧義干擾 | `敲鼓的貓` | [Bongo Cat](https://knowyourmeme.com/memes/bongo-cat) | 白色卡通貓雙手拍桌／拍邦哥鼓的簡筆畫。 |
| h18 | 歧義干擾 | `彩虹貓` | [Nyan Cat](https://knowyourmeme.com/memes/nyan-cat) | Nyan Cat 原版像素圖：灰色貓頭、粉紅色吐司餅乾身體，面向右，身後向左拖一道彩虹，深藍色星空背景（靜態圖或 G… |
| h19 | 歧義干擾 | `臭臉貓` | [Grumpy Cat](https://knowyourmeme.com/memes/grumpy-cat) | Grumpy Cat（Tardar Sauce）的真實照片，正面或略側的臉部特寫、嘴角向下，畫面沒有加任何文字或合成… |
| h20 | 歧義干擾 | `蜘蛛人 互相指` | [Spider-Man Pointing at Spider-Man](https://knowyourmeme.com/memes/spider-man-pointing-at-spider-man) | 1967 年動畫版：兩個（只有兩個）卡通蜘蛛人在同一畫面互相指著對方的那一幕截圖；可有或沒有文字標籤。 |

## 鎖定後的實驗設計（A–G 七組，主控 12/11 更新）

| 組 | 候選池 | 排序 |
|---|---|---|
| A | 單查詢（原查詢） | Tavily 原始順位 |
| B | 單查詢 | Java 修正版（Conservative）`P + 0.5 × min(T, V)` |
| C | 雙查詢 RRF（原查詢＋補強查詢） | RRF 融合順位 |
| D | 雙查詢 RRF | Java 修正版 |
| E | 單查詢 | Domain-Aware `(P + λK + μV + M + S) × 雜訊 × 衰減`，λ = 0.4、μ = 0.6 |
| F | 雙查詢 RRF | Domain-Aware（同 E） |
| G | Google Images（外部對照） | Google 原始順位 |

- A–F 共用同一份固定候選池：每題只呼叫一次 Tavily 原查詢、需要時一次補強查詢，存成快照；六組都從這份快照離線計算，不重新搜尋、不重複呼叫 API。
- 每題保存：原查詢、補強查詢、是否觸發 RRF、原查詢候選池、補強查詢候選池、融合結果、來源頁快照。查詢已含梗圖字（例如 h11、h12、h13、h14）時不會觸發 RRF，C／D／F 等同 A／B／E，照實記錄。
- 排序參數全部凍結：RRF 原查詢 0.75、補強查詢 1.6、k = 10；Domain-Aware λ = 0.4、μ = 0.6；不用這份題庫調任何參數或新增規則。
- 計算 A–F 的程式版本以 PR #12 的 commit 為準，報告記下 SHA。
- G 無法放進同一個候選池：由一位組員在無痕視窗手動查詢 Google 圖片，每題一次，和 Tavily 快照同一天；保存前 10 名截圖與圖片網址，不用程式自動抓 Google。G 與 A–F 用同一套判準盲判，但在報告中標明是不同候選池的外部對照。
- 判讀時不顯示圖片來自哪一組或排第幾名。
- 題目經人工確認並鎖定後才可 capture；鎖定後不得依任何搜尋結果增刪或改寫題目。
