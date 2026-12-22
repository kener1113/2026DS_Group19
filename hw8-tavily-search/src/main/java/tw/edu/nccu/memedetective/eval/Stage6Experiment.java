package tw.edu.nccu.memedetective.eval;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.ObjectMapper;
import tw.edu.nccu.memedetective.LocalMemeLibrary;
import tw.edu.nccu.memedetective.QueryText;
import tw.edu.nccu.memedetective.TavilySearchService;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.image.ImageRanker;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;
import tw.edu.nccu.memedetective.ranking.QueryTerms;

/** Stage 6: share identical live queries, then replay all arms without network access. */
final class Stage6Experiment {
    private final EvalStore store;
    private final ObjectMapper mapper = new ObjectMapper();
    private final List<Case> cases = new ArrayList<>();
    private final Map<String, String> keys = new LinkedHashMap<>();

    record Case(String id, String target, String original, String baseline, String domain) {}
    record QuerySnapshot(String id, String query, String status, String startedAt, String completedAt,
                         int candidates, String error) {}
    record Arm(String caseId, String arm, String queryId, String secondaryId, String status,
               int candidates, int localCandidates) {}

    Stage6Experiment(EvalStore store) throws IOException {
        this.store = store;
        for (var node : mapper.readTree(Files.readString(store.dir().resolve("plan.json")))) {
            var c = new Case(node.path("id").asText(), node.path("target").asText(),
                    node.path("original").asText(), node.path("baseline").asText(), node.path("domain").asText());
            cases.add(c);
            key(searchQuery(c.original()));
            key(searchQuery(c.baseline()));
            key(searchQuery(c.domain()));
            String second = secondary(c.original());
            if (!second.isEmpty()) key(second);
        }
    }

    private String key(String query) {
        return keys.computeIfAbsent(query, q -> "q%02d".formatted(keys.size() + 1));
    }

    private static String searchQuery(String query) {
        return QueryTerms.translateSymbols(QueryText.clean(query)).searchQuery();
    }

    private static String secondary(String query) {
        String second = ImageRanker.memeQueryFor(QueryText.clean(query));
        return second.length() <= 300 ? second : "";
    }

    private void write(String path, Object value) throws IOException {
        store.write(path, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(value));
    }

    void capture(TavilySearchService tavily, HtmlHandler html) throws IOException {
        // Capture every query before crawling source pages, minimizing drift across arms.
        write("query-map.json", keys);
        for (var entry : keys.entrySet()) {
            String query = entry.getKey(), id = entry.getValue();
            if (store.hasTavily(id)) continue;
            String started = Instant.now().toString();
            try {
                var raw = tavily.imageSearchJson(query, EvaluationRunner.MAX_RESULTS);
                store.saveTavily(id, raw);
                int n = TavilySearchService.parseImages(query, raw).candidates().size();
                write("replay/" + id + "/capture.json",
                        new QuerySnapshot(id, query, "OK", started, Instant.now().toString(), n, ""));
                System.out.println(id + ": " + n + " candidates");
            } catch (TavilySearchService.SearchException e) {
                write("replay/" + id + "/capture.json",
                        new QuerySnapshot(id, query, "ERROR", started, Instant.now().toString(), 0, e.getMessage()));
                System.out.println(id + ": capture failed");
                if (!e.isRetryable()) return; // quota/auth errors: stop without retrying paid calls.
            }
        }
        Map<String, HtmlHandler.PageWithHtml> fetched = new LinkedHashMap<>();
        for (Case c : cases) {
            String original = key(searchQuery(c.original()));
            String second = secondary(c.original());
            if (!store.hasTavily(original) ||
                    (!second.isEmpty() && !store.hasTavily(key(second)))) continue;
            if (Files.exists(store.caseDir(c.id()).resolve("pages/index.json"))) continue;
            ImageSearchResult pool = fullPool(c);
            Set<String> urls = new LinkedHashSet<>();
            for (ImageCandidate candidate : pool.candidates()) {
                if (candidate.hasSource() && urls.size() < 10) urls.add(candidate.sourcePageUrl());
            }
            Map<String, HtmlHandler.PageWithHtml> pages = new LinkedHashMap<>();
            for (String url : urls) {
                if (!fetched.containsKey(url)) fetched.put(url, html.fetchWithHtml(url));
                pages.put(url, fetched.get(url));
            }
            store.savePages(c.id(), pages);
            store.write("replay/" + c.id() + "/pages-captured-at.txt", Instant.now().toString() + "\n");
            System.out.println(c.id() + ": source pages " + pages.size());
        }
    }

    private ImageSearchResult replay(String query) throws IOException {
        return TavilySearchService.parseImages(query, store.loadTavily(key(query)));
    }

    private ImageSearchResult fullPool(Case c) throws IOException {
        String query = QueryText.clean(c.original());
        var original = replay(searchQuery(query));
        String second = secondary(query);
        if (!second.isEmpty()) {
            var extra = replay(second);
            if (!extra.candidates().isEmpty()) original = ImageRanker.fuseRrf(query, original, extra);
        }
        if (!query.equals(original.query())) {
            original = new ImageSearchResult(query, original.candidates(), original.resultCount(),
                    original.resultsWithImages(), original.topLevelImages(), original.skippedUnsafeUrls(),
                    original.resultPages());
        }
        return original;
    }

    void export(LocalMemeLibrary local) throws IOException {
        var manifest = new ArrayList<Arm>();
        var csv = new StringBuilder("case,arm,rank,image_url,label\n");
        var labels = store.labels();
        for (Case c : cases) {
            var lab = labels.getOrDefault(c.id(), Map.of());
            String[] queries = {searchQuery(c.original()), searchQuery(c.baseline()), searchQuery(c.domain())};
            for (int i = 0; i < queries.length; i++) {
                String qid = key(queries[i]), arm = "S" + i;
                if (!store.hasTavily(qid)) {
                    manifest.add(new Arm(c.id(), arm, qid, "", "MISSING", 0, 0));
                    continue;
                }
                var images = replay(queries[i]).candidates();
                rows(csv, c.id(), arm, images, lab);
                manifest.add(new Arm(c.id(), arm, qid, "", "OK", images.size(), 0));
            }
            String primary = key(queries[0]), secondary = secondary(c.original());
            String extra = secondary.isEmpty() ? "" : key(secondary);
            if (!store.hasTavily(primary) || (!extra.isEmpty() && !store.hasTavily(extra))
                    || !Files.exists(store.caseDir(c.id()).resolve("pages/index.json"))) {
                manifest.add(new Arm(c.id(), "S3", primary, extra, "MISSING", 0, 0));
                continue;
            }
            var pool = fullPool(c);
            var localCandidates = local.search(QueryText.clean(c.original()));
            // No local images may be silently inserted into the web-only experiment.
            if (!localCandidates.isEmpty()) throw new IllegalStateException("Stage 6 requires an empty, documented local library");
            var ranker = new ImageRanker(new ReplayHtmlHandler(store.loadPages(c.id())));
            var images = ranker.rankConservatively(pool).images().stream().map(r -> r.candidate()).toList();
            rows(csv, c.id(), "S3", images, lab);
            manifest.add(new Arm(c.id(), "S3", primary, extra, "OK", images.size(), 0));
        }
        store.write("stage6-order.csv", csv.toString());
        write("stage6-arms.json", manifest);
    }

    private static void rows(StringBuilder out, String id, String arm, List<ImageCandidate> candidates,
                             Map<String, Label> labels) {
        int rank = 0;
        for (var candidate : candidates) {
            String url = candidate.imageUrl();
            var label = labels.getOrDefault(EvalStore.imageKey(url), Label.UNKNOWN);
            out.append(id).append(',').append(arm).append(',').append(++rank).append(',')
                    .append('"').append(url.replace("\"", "\"\"")).append('"').append(',').append(label).append('\n');
        }
    }
}
