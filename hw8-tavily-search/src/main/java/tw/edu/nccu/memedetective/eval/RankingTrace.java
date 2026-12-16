package tw.edu.nccu.memedetective.eval;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;
import tw.edu.nccu.memedetective.image.ImageRanker;
import tw.edu.nccu.memedetective.image.RankedImage;
import tw.edu.nccu.memedetective.ranking.FetchedPage;

/** Export replayed scoring evidence without contacting the upstream services. */
final class RankingTrace {
    private RankingTrace() {}

    record Row(String caseId, int inputPosition, String sourceStatus, RankedImage scores) {}

    static void write(EvalStore store) throws IOException {
        EvaluationRunner runner = new EvaluationRunner(store);
        List<Row> trace = new ArrayList<>();
        for (EvalCase c : store.cases()) {
            if (!store.hasTavily(c.id())) continue;
            var search = runner.replay(c);
            Map<String, FetchedPage> pages = store.loadPages(c.id());
            var ranker = new ImageRanker(new ReplayHtmlHandler(pages));
            var ranking = ranker.rank(search, 1.0, 1.0);
            for (RankedImage image : ranking.images()) {
                var candidate = image.candidate();
                var source = pages.get(candidate.sourcePageUrl());
                String status = source != null ? source.status().name()
                        : candidate.hasSource() ? "NOT_IN_SNAPSHOT" : "NO_SOURCE";
                trace.add(new Row(c.id(), search.candidates().indexOf(candidate) + 1, status, image));
            }
        }
        store.write("ranking-trace.json", new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(trace));
    }
}
