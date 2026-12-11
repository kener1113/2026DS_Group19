# Stage 6 formal comparison

Use the ten existing cases and the archived twenty model queries. Do not generate them again.

Prepare a fresh private eval directory with plan.json (array of id, target, original, baseline, domain). Here the same normalized query maps to one query ID; S0 and S3 share their primary Tavily response. All searches use search_depth basic, max_results 10, include_images and include_image_descriptions; answer and raw content are disabled. Capture raw JSON before fetching original-arm source pages to limit temporal drift. A missing secondary is never treated as a successful RRF trial.

S0 = original query + Tavily, S1 = baseline model query + Tavily, S2 = domain model query + Tavily, S3 = original query + production default Conservative and RRF if triggered. The local meme library is explicitly empty for this web experiment. S3 uses the candidate code's production symbol translation, RRF and Conservative functions. No ranking coefficients are changed.

```bash
jar=hw8-tavily-search/target/memedetective-hw8-1.0.0.jar
# Requires authorized existing Tavily quota. Run only once; successful query snapshots are reused.
java -jar "$jar" --spring.main.web-application-type=none --eval.mode=stage6-capture --eval.dir=/path/to/private-stage6
env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none --eval.mode=stage6-export --eval.dir=/path/to/private-stage6
python3 eval/stage6-report.py /path/to/private-stage6 --sheets
# After visual review, supply case-ID -> image-URL -> EXACT/TEMPLATE/NO/UNKNOWN labels.json.
env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none --eval.mode=stage6-export --eval.dir=/path/to/private-stage6
python3 eval/stage6-report.py /path/to/private-stage6
```

The priority sheets contain the shuffled union of top 10 candidates across arms; full sheets contain all distinct case/URL candidates. Review the actual pixels without arm/rank metadata. Keep UNKNOWN whenever an image has not been inspected or cannot be determined. The output reports per-metric bounds and exact determined denominators, Top 5 EXACT and NO counts per case, and first-EXACT movement against S0. Private raw captures, visual screenshots and model events are not required to be committed. The separate hard-set formal experiment remains gated on its approved lock.
