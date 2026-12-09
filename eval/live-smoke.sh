#!/usr/bin/env bash
# Run against a locally started live application. No credentials are passed to curl.
set -eu
base=${BASE_URL:-http://127.0.0.1:18081}
out=${1:-live-evidence}
mkdir -p "$out"
run() {
  name=$1
  route=$2
  shift 2
  curl -sS --max-time 65 -G "$base$route" "$@" -o "$out/$name.html" \
    -w "$name,%{http_code},%{time_total}\n" >"$out/$name.http"
}
run home / &
run search-zh / --data-urlencode 'q=國立政治大學' &
run search-en / --data-urlencode 'q=Java Data Structures' &
run pages /pages --data-urlencode $'urls=https://www.iana.org/domains/reserved\nhttps://example.com/' \
  --data-urlencode 'keywords=example:2,domain' --data-urlencode 'memeFirst=false' &
run sites /sites --data-urlencode 'urls=https://www.iana.org/domains' \
  --data-urlencode 'keywords=domain' --data-urlencode 'memeFirst=false' &
run missing /pages --data-urlencode 'urls=https://example.com/memedetective-sprint-missing' \
  --data-urlencode 'keywords=example' &
run invalid /pages --data-urlencode 'urls=not-a-url' --data-urlencode 'keywords=example' &
run local-denied /pages --data-urlencode 'urls=http://127.0.0.1:18081/' --data-urlencode 'keywords=example' &
run unknown-route /missing-memedetective-sprint &
run images-api /images --data-urlencode 'q=this is fine dog meme' --data-urlencode 'rerank=false' &
wait
run images-rerank /images --data-urlencode 'q=this is fine dog meme' --data-urlencode 'rerank=true'
printf 'check,http_status,elapsed_seconds\n'
cat "$out"/*.http
