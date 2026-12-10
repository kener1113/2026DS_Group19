package tw.edu.nccu.memedetective.eval;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

/**
 * 評估資料的檔案格式：
 * <pre>
 * eval/cases.json                       固定案例
 * eval/labels.json                      人工標記 {caseId: {imageUrl: "EXACT" | "TEMPLATE"}}
 * eval/replay/&lt;id&gt;/tavily.json          Tavily 原始回應
 * eval/replay/&lt;id&gt;/pages/index.json     來源頁抓取紀錄（含失敗）
 * eval/replay/&lt;id&gt;/pages/NNN.html       來源頁原始 HTML
 * </pre>
 */
public class EvalStore {
    private final Path dir;
    private final ObjectMapper mapper = new ObjectMapper();

    public EvalStore(Path dir) {
        this.dir = dir;
    }

    public Path dir() { return dir; }

    public Path caseDir(String id) { return dir.resolve("replay").resolve(id); }

    public List<EvalCase> cases() throws IOException {
        JsonNode root = mapper.readTree(Files.readString(dir.resolve("cases.json")));
        List<EvalCase> out = new ArrayList<>();
        for (JsonNode c : root) out.add(new EvalCase(c.path("id").asText(), c.path("query").asText(), c.path("target").asText()));
        return out;
    }

    /** caseId → (正規化 imageUrl → 標記)。沒有 labels.json 時回傳空表。 */
    public Map<String, Map<String, Label>> labels() throws IOException {
        Path p = dir.resolve("labels.json");
        Map<String, Map<String, Label>> out = new HashMap<>();
        if (!Files.exists(p)) return out;
        JsonNode root = mapper.readTree(Files.readString(p));
        for (var e : root.properties()) {
            Map<String, Label> m = new HashMap<>();
            for (var l : e.getValue().properties()) {
                m.put(imageKey(l.getKey()), Label.valueOf(l.getValue().asText().toUpperCase()));
            }
            out.put(e.getKey(), m);
        }
        return out;
    }

    /** 標記以圖片網址為準（同一張圖出現在不同來源頁都算）。 */
    public static String imageKey(String imageUrl) {
        return ImageCandidate.pairKey(imageUrl, "").strip();
    }

    public void saveTavily(String id, JsonNode json) throws IOException {
        Files.createDirectories(caseDir(id));
        Files.writeString(caseDir(id).resolve("tavily.json"), mapper.writerWithDefaultPrettyPrinter().writeValueAsString(json));
    }

    public JsonNode loadTavily(String id) throws IOException {
        return mapper.readTree(Files.readString(caseDir(id).resolve("tavily.json")));
    }

    public boolean hasTavily(String id) {
        return Files.exists(caseDir(id).resolve("tavily.json"));
    }

    public void saveMemeTavily(String id, JsonNode json) throws IOException {
        Files.createDirectories(caseDir(id));
        Files.writeString(caseDir(id).resolve("tavily_meme.json"), mapper.writerWithDefaultPrettyPrinter().writeValueAsString(json));
    }

    public void resetMemeTavily(String id) throws IOException {
        Files.deleteIfExists(caseDir(id).resolve("tavily_meme.json"));
    }

    public JsonNode loadMemeTavily(String id) throws IOException {
        return mapper.readTree(Files.readString(caseDir(id).resolve("tavily_meme.json")));
    }

    public boolean hasMemeTavily(String id) {
        return Files.exists(caseDir(id).resolve("tavily_meme.json"));
    }

    public void savePages(String id, Map<String, HtmlHandler.PageWithHtml> pages) throws IOException {
        Path pd = caseDir(id).resolve("pages");
        Files.createDirectories(pd);
        ObjectNode index = mapper.createObjectNode();
        int i = 0;
        for (var e : pages.entrySet()) {
            FetchedPage p = e.getValue().page();
            ObjectNode n = index.putObject(e.getKey());
            n.put("status", p.status().name());
            n.put("httpStatus", p.httpStatus());
            n.put("finalUrl", p.finalUrl());
            n.put("message", p.message());
            if (p.ok() && e.getValue().html() != null) {
                String file = String.format("%03d.html", ++i);
                Files.writeString(pd.resolve(file), e.getValue().html(), StandardCharsets.UTF_8);
                n.put("file", file);
            }
        }
        Files.writeString(pd.resolve("index.json"), mapper.writerWithDefaultPrettyPrinter().writeValueAsString(index));
    }

    public Map<String, FetchedPage> loadPages(String id) throws IOException {
        Path pd = caseDir(id).resolve("pages");
        Map<String, FetchedPage> out = new LinkedHashMap<>();
        if (!Files.exists(pd.resolve("index.json"))) return out;
        JsonNode index = mapper.readTree(Files.readString(pd.resolve("index.json")));
        for (var e : index.properties()) {
            JsonNode n = e.getValue();
            FetchStatus status = FetchStatus.valueOf(n.path("status").asText());
            if (status == FetchStatus.OK && n.hasNonNull("file")) {
                String html = Files.readString(pd.resolve(n.path("file").asText()), StandardCharsets.UTF_8);
                out.put(e.getKey(), HtmlHandler.fromHtml(e.getKey(), n.path("finalUrl").asText(e.getKey()), n.path("httpStatus").asInt(200), html));
            } else {
                out.put(e.getKey(), FetchedPage.failure(e.getKey(), status, n.path("httpStatus").asInt(0), n.path("message").asText("")));
            }
        }
        return out;
    }

    public void write(String relative, String content) throws IOException {
        Path p = dir.resolve(relative);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content, StandardCharsets.UTF_8);
    }
}
