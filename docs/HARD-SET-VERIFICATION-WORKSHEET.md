# 困難題庫 20 題：參考來源驗證工作單（供組員填寫）

> 狀態：**未鎖定**。這份工作單只列出各題「待驗證的參考頁」；`reference_image_url`、`reference_source_url`、`reference_checked_by` 一律由組員人工確認後填入 `eval/hard-set/draft-v2.json`，雲端 Claude 不代填。
> 來源：`eval/hard-set-draft` 的 `153e0cb`。

## 公平性規則（務必遵守）

1. **不要用題目的查詢字去 Google、Tavily 或 MemeDetective 搜參考圖**；從下表的參考頁或圖片原始出處取得。
2. 修改題目只能因為「題意不清或判準有歧義」，不能因為「搜不到、太難」。
3. 每題確認三件事：參考圖符合 EXACT 判準；來源頁真的是該圖的出處；目標只有一個版本（不唯一就在 PR 留言，由主控決定）。
4. 鎖定後記下 `draft-v2.json` 的 commit SHA 與 SHA-256，才開始 capture。

## 驗證表

| ID | 查詢 | 待驗證參考頁（草稿所列） | EXACT 判準要點 | 參考圖網址 | 來源網址 | 確認人／日期 |
|---|---|---|---|---|---|---|
| h01 | 動漫 戴眼鏡的男生 指著蝴蝶 | https://knowyourmeme.com/memes/is-this-a-pigeon | 1990 年代動畫截圖，戴眼鏡男子指向蝴蝶 | | | |
| h02 | 青蛙布偶 拿杯子喝紅茶 | https://knowyourmeme.com/memes/kermit-sipping-tea-but-thats-none-of-my-business | Kermit 拿 Lipton 紙杯靠近嘴 | | | |
| h03 | 白髮老爺爺 坐在電腦前 拿著馬克杯 假笑 | https://knowyourmeme.com/memes/hide-the-pain-harold | 原始圖庫照片：筆電前、手持馬克杯、勉強微笑 | | | |
| h04 | 金髮女人 很困惑 旁邊飄滿數學公式 | https://knowyourmeme.com/memes/confused-math-lady | 金髮女演員困惑表情疊數學公式 | | | |
| h05 | 黑人男生 用手指點太陽穴 一臉聰明 | https://knowyourmeme.com/memes/roll-safe | 食指點太陽穴、微笑看鏡頭 | | | |
| h06 | galaxy brain 四格 空白模板 | https://knowyourmeme.com/memes/galaxy-brain | 四格直式、文字欄空白、第四格發光 | | | |
| h07 | evil kermit 兩格 黑帽 me inside me | https://knowyourmeme.com/memes/evil-kermit | Kermit 面對黑斗篷 Kermit 的那張 | | | |
| h08 | 我不要你覺得 我要我覺得 梗圖 | **無參考頁，候選題** | 《中餐廳》黃曉明說此句時的截圖，字幕為原句；需確認是否保留，或換成組員提名的台灣梗圖 | | | |
| h09 | 驚訝的皮卡丘 原圖 沒有字 | https://knowyourmeme.com/memes/surprised-pikachu | 動畫截圖單張、無梗文字 | | | |
| h10 | 海綿寶寶 學雞 歪頭 嘲諷 原圖 | https://knowyourmeme.com/memes/mocking-spongebob | 彎腰歪頭、雙臂如雞翅的原圖；候選題，需確認 | | | |
| h11 | мем лысый мужчина в костюме на фоне растущего графика | https://knowyourmeme.com/memes/stonks | Meme Man 西裝站在上升股價圖前，有 STONKS 字樣 | | | |
| h12 | 棺桶ダンス ミーム | https://knowyourmeme.com/memes/coffin-dance-dancing-pallbearers | 4–6 名黑西裝男性、棺材在肩上、全身多人同框 | | | |
| h13 | perro cheems meme | https://knowyourmeme.com/memes/cheems | Cheems 坐著委屈表情原圖或常見去背頭像 | | | |
| h14 | 슬픈 개구리 밈 | https://knowyourmeme.com/memes/feels-bad-man-sad-frog | Feels Bad Man 原版單一版本，其他 Pepe 為 TEMPLATE | | | |
| h15 | 尷尬 猴子 布偶 眼睛飄走 | https://knowyourmeme.com/memes/awkward-look-monkey-puppet | 猴子布偶先看側邊再轉開眼睛 | | | |
| h16 | chad 梗 | https://knowyourmeme.com/memes/yes-chad | 金髮大鬍子男子側臉黑白線稿 | | | |
| h17 | 敲鼓的貓 | https://knowyourmeme.com/memes/bongo-cat | 白色卡通貓拍桌／拍邦哥鼓簡筆畫 | | | |
| h18 | 彩虹貓 | https://knowyourmeme.com/memes/nyan-cat | Nyan Cat 指定構圖（面向、彩虹方向、背景） | | | |
| h19 | 臭臉貓 | https://knowyourmeme.com/memes/grumpy-cat | 只有未加工原照算 EXACT | | | |
| h20 | 蜘蛛人 互相指 | https://knowyourmeme.com/memes/spider-man-pointing-at-spider-man | 只有雙人動畫原版算 EXACT | | | |

## 查詢已含「梗」字的題（不會觸發 RRF，C=A、D=B）

h08、h11、h12、h13、h14 已確認含 meme／梗／ミーム／밈／мем 字樣；其餘題在鎖定時再逐題核對。這些題仍列入 A–G 的全部結果，不得刪除。
