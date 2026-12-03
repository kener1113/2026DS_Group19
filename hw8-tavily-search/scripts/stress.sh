#!/usr/bin/env bash
# Demo 前的實機壓力測試：對已啟動的伺服器丟各種怪輸入，列出狀態碼與時間。
# 用法：./scripts/stress.sh [http://localhost:8080]
# 注意：每個查詢都會真的呼叫 Tavily（重複查詢有 15 分鐘快取），全部跑一次約 40 次 API 額度。
BASE="${1:-http://localhost:8080}"
QUERIES=(
  "猫 ミーム" "고양이 밈" "кошка мем" "قطة ميم" "this is fine 🔥🐶" "😂" "%%%"
  "<script>alert(1)</script>" "' OR 1=1 --" "Ｄｏｇｅ" "黑人問號" "zxqvwk不存在的梗12345"
  "$(printf '梗%.0s' $(seq 1 300))"
)
fail=0
printf '%-8s %-6s %-7s %s\n' PATH HTTP SECONDS QUERY
for q in "${QUERIES[@]}"; do
  for path in / /pages /images; do
    out=$(curl -s -o /tmp/md-stress-body.html -w '%{http_code} %{time_total}' -G --data-urlencode "q=$q" "$BASE$path")
    code=${out% *}; t=${out#* }
    note=""
    if [ "$code" != 200 ]; then note="  <-- 非 200"; fail=1; fi
    if grep -q '<script>alert(1)</script>' /tmp/md-stress-body.html; then note="$note  <-- 未跳脫的 script"; fail=1; fi
    if grep -qi 'whitelabel\|exception' /tmp/md-stress-body.html; then note="$note  <-- 錯誤頁"; fail=1; fi
    printf '%-8s %-6s %-7s %.40s%s\n' "$path" "$code" "$t" "$q" "$note"
  done
done
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/no-such-page")
printf '404 頁：%s\n' "$code"; [ "$code" = 404 ] || fail=1
exit $fail
