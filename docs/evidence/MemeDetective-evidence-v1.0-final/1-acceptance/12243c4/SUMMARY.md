# Final main 12243c4: tests and real-API smoke (2026-12-22, live Tavily)

- Unit tests (offline): 172 run, 0 failures, 0 errors (mvn package at 12243c4).
- Local server 127.0.0.1:18095, real Tavily key, local-memes empty, rate limit off (default). Server stopped afterwards.
- eval/live-smoke.sh: 11/11 expected (10x 200, unknown route 404). invalid URL / localhost / 404 page each show the correct failure reason, no score.
- e2e.py: 24/24 HTTP 200; Stage 0 search, Stage 1/3/4 pages, Stage 2/4 sites (71 rows), images in conservative/domain/api for 6 queries
  (zh, en, emoji, kaomoji, ja); XSS query not rendered as script; empty query OK; 400-char query rejected with 「關鍵字請勿超過 300 個字。」
- Render (memedetective.onrender.com): cosmic.js and style.css byte-identical to main 12243c4 (asset version v=20261222).
