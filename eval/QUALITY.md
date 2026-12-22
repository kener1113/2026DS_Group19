# 12/11 quality experiment preparation

Formal hard-set capture is gated on approval of a locked case list, its commit SHA, SHA-256 and complete reference image/source/reviewer fields. The draft branch is not a locked list. This exporter has no capture call and only reads existing snapshots.

After lock and budget approval, copy the approved cases JSON to a fresh evaluation directory, record its SHA-256, and use existing capture (no overwrite). Preserve original and secondary Tavily responses, captured-at and pages/index + HTML. If a request fails, keep its failure record and do not treat missing secondary as an equal RRF pool.

From the repository root, with prebuilt JAR and a copy of the locked snapshot:

```sh
jar=hw8-tavily-search/target/memedetective-hw8-1.0.0.jar
env -u TAVILY_API_KEY java -jar "$jar" --spring.main.web-application-type=none \
  --eval.mode=quality --eval.dir=/path/to/copied-locked-snapshots
python3 eval/quality-summary.py /path/to/copied-locked-snapshots
```

The exporter writes quality-order.csv (single Tavily / Conservative / Domain-Aware; dual RRF / Conservative / Domain-Aware) and quality-pools.csv (query, secondary query, pool size and explicit status). Ranking functions correspond to integration/final-candidate-mac c358c87. Domain-Aware calls the production rank method with default lambda 0.4 and mu 0.6, meme-first true. Conservative calls rankConservatively. V comes from Tavily descriptions. Formula and controller are untouched.

Compare within each pool; compare retrieval only for actually captured paired RRF cases. NOT_TRIGGERED means C equals A and D equals B by construction. MISSING_SECONDARY is excluded from dual results. No labels from model descriptions or filenames. UNKNOWN contributes only to upper bounds; determined_cases is per metric and captured_cases and locked_cases are shown. Report all locked cases, including missing snapshots. For formal visual review hide arm/method and rank before adjudication. Freeze labels before interpreting results; use a separate labels copy if further adjudication is needed.
