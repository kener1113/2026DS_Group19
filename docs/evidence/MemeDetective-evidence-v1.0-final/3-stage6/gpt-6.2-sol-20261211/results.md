# Stage 6 formal experiment · 2026-12-11 (Asia/Taipei)

## Provenance

- Candidate: integration/final-candidate-mac at a19b9edd320739b42a979c8301c13f85e68db45d; experiment implementation e099ee1af3a1acc4490ea96ee73e53057040496d.
- Existing 10 cases, 20 archived model outputs (10 baseline, 10 domain). Model requested through ChatGPT-login Codex CLI: gpt-6.2-sol, reasoning low. CLI does not expose Temperature control. The archived model outputs were reused without regeneration.
- 30 unique Tavily queries, all successful, captured 18:31:18–18:33:00 Taiwan time, 2026-12-11. All arms used basic search, max_results=10, include_images=true, include_image_descriptions=true, include_answer=false, include_raw_content=false.
- S0 original query + Tavily; S1 baseline prompt query + Tavily; S2 domain prompt query + Tavily; S3 original query + default Conservative (with production RRF if triggered). All ten originals already include meme / 梗圖, so no RRF secondary query was triggered; S0 and S3 share the same snapshot and identical candidate multisets. The local meme library was empty. S3 replays the web pipeline and archived source pages. V is Tavily's description, not OCR.
- Raw API ranking entries S0 1,215 / S1 881 / S2 758 / S3 1,215. Across query responses, 2,854 entries. S3 source pages 68/80 successful; 9 HTTP errors, 2 timeouts, 1 network error.
- All 40 case/arm captures available. Blind review: shuffled top-10 URL union; 303 viewed or attempted, 118 EXACT, 76 TEMPLATE, 68 NO, 41 UNKNOWN. Of 2,020 distinct case/URL candidates, 1,758 remain UNKNOWN or unreviewed. No unknown was converted to NO. Source images can change or fail to load. Four arms use shared URL labels within each case.

## Results (n=10)

Intervals are logical lower/upper bounds from visual labels. The figures in parentheses give per-metric determined cases. Each Top-5 count is the average number of ranked entries per case, including repeated URLs if present. Movement compares the first EXACT position against S0 and excludes indeterminate comparisons from improvement claims.

| Arm | Hit@1 | MRR@10 | Top5 EXACT count | Top5 NO count | Top5 EXACT hit | Better / Same / Worse / Uncertain |
|---|---:|---:|---:|---:|---:|---:|
| S0 | 70–80% (9) | .787–.867 (8) | 1.9–2.5 (5) | .4–1.0 (5) | 100% (10) | — |
| S1 | 80–90% (9) | .875–.950 (8) | 2.7–3.8 (4) | .2–1.3 (4) | 100% (10) | 1/6/0/3 |
| S2 | 70–80% (9) | .783–.850 (9) | 2.4–3.1 (6) | .6–1.3 (6) | 90% (10) | 1/6/1/2 |
| S3 | 60–70% (9) | .723–.817 (8) | 2.4–2.9 (5) | .4–.9 (5) | 90–100% (9) | 0/7/1/2 |

S1's MRR lower bound exceeds S0's upper bound in this run. S2 restored This Is Fine to first but lost the confirmed top-10 EXACT for c01. There is no demonstrated advantage of the domain prompt over baseline. S3 moved c09's first EXACT from 1 to 2. This is a fresh capture of the same familiar ten cases and cannot establish generalization. S1/S2 can change the candidate pool. S3's change is ranking alone because none of the ten queries triggered secondary retrieval and the local library was empty.

## Test and scope

150 existing Maven tests passed; 0 failures, errors or skipped. macOS arm64, OpenJDK 21.0.12.1, Maven Wrapper 3.9.9. The eval-only changes port b5acc3a from the earlier integration candidate. No ranking formula, application UI, main, or prior PR changed. The 20-case hard-set remains unexecuted. The complete raw snapshots, blinded review material, browser captures and model events are retained privately in the evidence archive.
