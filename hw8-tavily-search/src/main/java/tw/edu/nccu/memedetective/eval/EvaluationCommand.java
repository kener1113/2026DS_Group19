package tw.edu.nccu.memedetective.eval;

import java.nio.file.Path;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tw.edu.nccu.memedetective.TavilySearchService;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

/**
 * 命令列入口（不啟動網站）：
 * <pre>
 * java -jar target/memedetective-hw8-1.0.0.jar --spring.main.web-application-type=none --eval.mode=capture  --eval.dir=../eval
 * java -jar target/memedetective-hw8-1.0.0.jar --spring.main.web-application-type=none --eval.mode=sheets   --eval.dir=../eval
 * java -jar target/memedetective-hw8-1.0.0.jar --spring.main.web-application-type=none --eval.mode=evaluate --eval.dir=../eval
 * </pre>
 * capture 需要 TAVILY_API_KEY；已有存檔的案例會略過，加 --eval.overwrite=true 才重抓。
 */
@Component
@ConditionalOnProperty("eval.mode")
public class EvaluationCommand implements ApplicationRunner {
    private final TavilySearchService tavily;
    private final HtmlHandler html;

    public EvaluationCommand(TavilySearchService tavily, HtmlHandler html) {
        this.tavily = tavily;
        this.html = html;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String mode = args.getOptionValues("eval.mode").get(0);
        Path dir = Path.of(args.containsOption("eval.dir") ? args.getOptionValues("eval.dir").get(0) : "eval");
        boolean overwrite = args.containsOption("eval.overwrite") && Boolean.parseBoolean(args.getOptionValues("eval.overwrite").get(0));
        EvaluationRunner runner = new EvaluationRunner(new EvalStore(dir));
        switch (mode) {
            case "capture" -> runner.capture(tavily, html, overwrite).forEach(System.out::println);
            case "sheets" -> runner.sheets().forEach(System.out::println);
            case "review" -> runner.exportReviewOrder();
            case "compare" -> runner.exportReviewOrder(true);
            case "stage6-capture" -> new Stage6Experiment(new EvalStore(dir)).capture(tavily, html);
            case "stage6-export" -> new Stage6Experiment(new EvalStore(dir))
                    .export(new tw.edu.nccu.memedetective.LocalMemeLibrary(dir.resolve("empty-local-library").toString()));
            case "quality" -> runner.exportQualityOrder();
            case "trace" -> RankingTrace.write(new EvalStore(dir));

            case "evaluate" -> System.out.println(runner.evaluate());
            default -> throw new IllegalArgumentException("eval.mode 必須是 capture、sheets、review、compare、quality、trace 或 evaluate");
        }
    }
}
