# Stage 6 second model (formal): Gemini via Antigravity, one new conversation per prompt (2026-12-22)

Same 10 cases, same two prompts as 12/11. S0/S3 reuse the 12/11 snapshots. 9 new live Tavily queries (12/22).
Labels: 12/11 labels + 63 (first Gemini run) + 38 new images blind-labeled by yu; 0 conflicts. Tool: PR #13 commit 5378519.

| Arm | Hit@1 | MRR@10 | Top-5 EXACT/case | Top-5 NO/case | vs S0 first place (better/same/worse/undetermined) |
|---|---|---|---|---|---|
| S0 original + Tavily | 70–80% | .787–.867 | 1.9–2.5 | 0.4–1.0 | — |
| S1 Gemini baseline | 70% | .753–.767 | 2.5–2.8 | 0.9–1.2 | 0/6/2/2 (worse: c01, c10) |
| S2 Gemini search-tips | 70–80% | .770–.883 | 2.6–3.2 | 0.7–1.3 | 0/6/1/3 (worse: c10) |
| S3 Conservative rerank | 60–70% | .723–.817 | 2.4–2.9 | 0.4–0.9 | 0/7/1/2 (worse: c09) |
| S1 gpt-6.2-sol baseline (12/11) | 80–90% | .875–.950 | 2.7–3.8 | 0.2–1.3 | 1/6/0/3 |
| S2 gpt-6.2-sol search-tips (12/11) | 70–80% | .783–.850 | 2.4–3.1 | 0.6–1.3 | 1/6/1/2 |
