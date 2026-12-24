# Fixed-pool replay on 12243c4 (= v1.0-final) — type: REPLAY (offline, no Tavily key)

- Date: 2026-12-22. Jar: built from 12243c4 (final-main worktree). Key unset (env -u TAVILY_API_KEY), --local-memes.dir=/nonexistent.
- Snapshot: memedetective-evidence.zip from the 12/8 Codex sprint (SHA256SUMS all OK); locked labels from ranking-followup/labels.json and rrf-labels.json (same files as the 3c58b70 / 7c1b13c runs).
- Steps: eval.mode review, trace, compare on fixed/; review on rrf/; eval/ranking-analysis.py (12243c4 version).
- Result: metrics.csv, per-case.csv and failure-analysis.csv are byte-identical to ../7c1b13c-report.
  PR #15's placeholder-image penalty fires in the K+V trace but changes no metric or per-case rank for API, Revised (default) or Domain-Aware on this pool.
- Side check: the same pipeline with the 5378519 tool jar (PR #13 branch) gives identical API and Revised metrics; Domain-Aware differs because that branch predates later Domain-Aware changes. Not used in the report.
