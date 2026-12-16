# Ranking failure analysis replay

Use the exact evidence ZIP from the earlier sprint. The `fixed/` and `rrf/` directories already contain the candidate captures and the source-page snapshots. Work in copies. For the frozen comparison, apply the separately delivered fixed and RRF label files before running either arm. No API key is needed.

```bash
mkdir -p replay-work
unzip /path/to/memedetective-evidence.zip -d replay-work
cp /path/to/labels.json replay-work/fixed/labels.json
cp /path/to/rrf-labels.json replay-work/rrf/labels.json
(cd hw8-tavily-search && env -u TAVILY_API_KEY ./mvnw clean test package)
jar=hw8-tavily-search/target/memedetective-hw8-1.0.0.jar
for mode in review trace compare; do
  env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none \
    --eval.mode="$mode" --eval.dir=replay-work/fixed
done
env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none \
  --eval.mode=review --eval.dir=replay-work/rrf
python3 eval/ranking-analysis.py replay-work/fixed/comparison-order.csv \
  replay-work/rrf/review-order.csv replay-work/fixed/ranking-trace.json replay-work/report
python3 eval/ranking-review.py replay-work/fixed replay-work/rrf replay-work/report/review.html
```

`review` replays legacy methods; `compare` writes a different CSV with the added experimental method. `trace` exports scoring details of legacy K+V. The experimental method is evaluated in replay without changing what the site serves. If source fields can only be tied by filename, the experiment does not trust the match. A verified image URL (including the documented alternate image URLs) and agreement between candidate-local alt/caption evidence and the Tavily description can add at most 0.5 to P. In the absence of agreement the candidate's score is P. No separate domain boost, noise penalty or diversity decay is used in this arm. This safeguard can still admit correlated or misleading text.

`metrics.csv` reports captured cases, cases with exact values for each specific metric, and logical lower/upper bounds over all captured cases. A `0` in first_confirmed_exact indicates no reviewed EXACT. `failure-analysis.csv` compares the known first K+V EXACT against each overtaker and includes the original first confirmed EXACT when it is a different row. The pair counterfactual neutralizes one factor with all other score terms fixed. It is a diagnostic, with no new ranking or recalculation of diversity.

The development set was the odd fixed IDs and the procedural holdout was the even fixed IDs. An earlier sprint had already reported all ten cases. Treat this split as an engineering check, not an independent generalization estimate. Preserve the frozen label files if evaluating revisions and export newly adjudicated labels separately.
