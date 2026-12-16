package tw.edu.nccu.memedetective;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class TavilySearchService {
 private final String key;
 private final boolean enabled;
 private final HttpClient client;
 private final ObjectMapper mapper = new ObjectMapper();
 @org.springframework.beans.factory.annotation.Autowired
 public TavilySearchService(@Value("${tavily.apiKey:}") String key, @Value("${tavily.enabled:true}") boolean enabled) {
  this(key, enabled, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
 }
 TavilySearchService(String key, boolean enabled, HttpClient client) {
  this.key = key; this.enabled = enabled; this.client = client;
 }
 private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TavilySearchService.class);
 private DemoCache demo = DemoCache.off();
 @org.springframework.beans.factory.annotation.Autowired(required = false)
 public void setDemoCache(DemoCache demo) { this.demo = demo; }
 /** 僅回報後端是否已具備 API 金鑰且啟用搜尋（絕不暴露金鑰內容給前端）。 */
 public boolean isApiConfigured() { return enabled && key != null && !key.isBlank(); }
 public record Result(String title, String url, String content) {}
 public List<Result> search(String query) {
  return search(query, 8, List.of());
 }
 public List<Result> search(String query, int maxResults, List<String> excludeDomains) {
  Map<String, Object> payload = new LinkedHashMap<>();
  payload.put("query", query);
  payload.put("search_depth", "basic");
  payload.put("max_results", maxResults);
  payload.put("include_answer", false);
  payload.put("include_raw_content", false);
  if (excludeDomains != null && !excludeDomains.isEmpty()) {
   payload.put("exclude_domains", excludeDomains.stream().sorted().toList());
  }
  var root = post(payload);
  List<Result> results = new ArrayList<>();
  Set<String> seenUrls = new HashSet<>();
  for (var item : root.path("results")) {
   String url = item.path("url").asText("");
   // Tavily 偶爾回傳同一個網址多次（實測：萌娘百科 ×3），只留第一筆
   if (safeUrl(url) && seenUrls.add(tw.edu.nccu.memedetective.ranking.SiteExplorer.normalize(url))) results.add(new Result(item.path("title").asText("未命名網頁"), url, item.path("content").asText("沒有摘要")));
  }
  return results;
 }

 /**
  * 圖片搜尋（include_images + 描述）。候選來源有兩種，順位依序為：
  * <ol>
  *   <li>頂層 images：Tavily 的圖片搜尋結果，與查詢最相關，但沒有來源頁。若同一張圖也出現在某筆結果網頁的 images，
  *       就用那筆結果當來源頁；否則來源頁記為 Missing。</li>
  *   <li>每筆結果網頁的 images：有來源頁，但常含 logo、頭像等雜訊，由後續 Ranking 處理，不在這裡猜測刪除。</li>
  * </ol>
  * 實測（2026/12/02）：「白貓 蛤 七彩背景 梗圖」只有頂層圖片，社群網站結果的 images 全為空。
  */
 public ImageSearchResult searchImages(String query, int maxResults) {
  return parseImages(query, imageSearchJson(query, maxResults));
 }

 /** 呼叫 Tavily 圖片搜尋並回傳原始 JSON（評估實驗存檔用）。 */
 public tools.jackson.databind.JsonNode imageSearchJson(String query, int maxResults) {
  return post(Map.of("query", query, "search_depth", "basic", "max_results", maxResults,
      "include_answer", false, "include_raw_content", false,
      "include_images", true, "include_image_descriptions", true));
 }

 /** 解析 Tavily 回應（即時或存檔重播共用）。 */
 public static ImageSearchResult parseImages(String query, tools.jackson.databind.JsonNode root) {
  record PageImage(String imageUrl, String description, String pageUrl, String pageTitle, int resultRank) {}
  List<PageImage> pageImages = new ArrayList<>();
  List<ImageSearchResult.ResultPage> resultPages = new ArrayList<>();
  Map<String, PageImage> firstPageOf = new HashMap<>();
  int resultRank = 0;
  int skippedUnsafe = 0;
  int resultsWithImages = 0;
  for (var item : root.path("results")) {
   String pageUrl = item.path("url").asText("");
   if (!safeUrl(pageUrl)) continue;
   resultRank++;
   String pageTitle = item.path("title").asText("未命名網頁");
   resultPages.add(new ImageSearchResult.ResultPage(pageUrl, pageTitle, resultRank));
   boolean any = false;
   for (var img : item.path("images")) {
    String imageUrl = img.isTextual() ? img.asText() : img.path("url").asText("");
    String description = img.isTextual() ? "" : img.path("description").asText("");
    if (!safeUrl(imageUrl)) { skippedUnsafe++; continue; }
    PageImage pi = new PageImage(imageUrl, description, pageUrl, pageTitle, resultRank);
    pageImages.add(pi);
    firstPageOf.putIfAbsent(ImageCandidate.pairKey(imageUrl, ""), pi);
    any = true;
   }
   if (any) resultsWithImages++;
  }
  List<ImageCandidate> candidates = new ArrayList<>();
  Set<String> seen = new HashSet<>();
  int topLevel = 0;
  for (var img : root.path("images")) {
   String imageUrl = img.isTextual() ? img.asText() : img.path("url").asText("");
   String description = img.isTextual() ? "" : img.path("description").asText("");
   if (!safeUrl(imageUrl)) { skippedUnsafe++; continue; }
   topLevel++;
   PageImage onPage = firstPageOf.get(ImageCandidate.pairKey(imageUrl, ""));
   String src = "", title = "", how = "";
   int rank = 0;
   if (onPage != null) {
    src = onPage.pageUrl(); title = onPage.pageTitle(); rank = onPage.resultRank(); how = "同一張圖也列在這個結果網頁";
   } else {
    var byId = matchById(imageUrl, resultPages);
    if (byId != null) {
     src = byId.url(); title = byId.title(); rank = byId.rank(); how = "圖片網址中的貼文 ID 與這個結果網址相同";
    }
   }
   if (!seen.add(ImageCandidate.pairKey(imageUrl, src))) continue;
   candidates.add(new ImageCandidate(imageUrl, src, title, description,
       candidates.size() + 1, rank, query, ImageCandidate.Origin.TOP_LEVEL, how));
  }
  for (PageImage pi : pageImages) {
   if (!seen.add(ImageCandidate.pairKey(pi.imageUrl(), pi.pageUrl()))) continue;
   candidates.add(new ImageCandidate(pi.imageUrl(), pi.pageUrl(), pi.pageTitle(), pi.description(),
       candidates.size() + 1, pi.resultRank(), query, ImageCandidate.Origin.RESULT_PAGE));
  }
  return new ImageSearchResult(query, List.copyOf(candidates), resultRank, resultsWithImages, topLevel, skippedUnsafe, resultPages);
 }

 private static final java.util.regex.Pattern ID_TOKEN = java.util.regex.Pattern.compile("[A-Za-z0-9_-]{8,}");

 /**
  * 社群網站的縮圖網址常帶有貼文 ID（TikTok 的 itemId、Threads 的貼文代碼、Facebook 的 media_id / fbid），
  * 若同一個 ID 出現在某個結果網頁的網址路徑或查詢參數值中，就以那頁為來源。ID 必須含數字，避免 maxresdefault 這類一般字誤配。
  */
 static ImageSearchResult.ResultPage matchById(String imageUrl, List<ImageSearchResult.ResultPage> pages) {
  var m = ID_TOKEN.matcher(imageUrl);
  while (m.find()) {
   String token = m.group();
   if (!token.matches(".*\\d.*")) continue;
   for (var page : pages) {
    URI uri;
    try { uri = URI.create(page.url()); } catch (IllegalArgumentException e) { continue; }
    String path = uri.getRawPath();
    if (path != null && java.util.Arrays.asList(path.split("/")).contains(token)) return page;
    String query = uri.getRawQuery();
    if (query != null && queryHasValue(query, token)) return page;
   }
  }
  return null;
 }

 private static boolean queryHasValue(String rawQuery, String token) {
  for (String pair : rawQuery.split("&")) {
   int eq = pair.indexOf('=');
   if (eq > 0 && eq + 1 < pair.length() && token.equals(pair.substring(eq + 1))) {
    return true;
   }
  }
  return false;
 }

 private tools.jackson.databind.JsonNode post(Map<String, Object> payload) {
  // 快取鍵用排序後的參數，確保同一個查詢每次都對到同一個檔案；Key 不在 payload 裡
  String cacheKey = new java.util.TreeMap<>(payload).toString();
  if (demo.replay()) {
   var cached = demo.get("tavily", cacheKey);
   if (cached.isEmpty()) throw new SearchException("Demo 重播模式：這個查詢沒有存檔（只能用彩排時跑過的查詢）。");
   return mapper.readTree(cached.get());
  }
  var hit = recent.get(cacheKey);
  if (hit != null) return hit;
  // 同一個查詢同時有多個請求時只呼叫 Tavily 一次，其他請求等同一個結果（實測：30 個同時的 doge 各呼叫一次）
  var mine = new java.util.concurrent.CompletableFuture<tools.jackson.databind.JsonNode>();
  var running = inFlight.putIfAbsent(cacheKey, mine);
  if (running != null) {
   try { return running.join(); }
   catch (java.util.concurrent.CompletionException e) {
    if (e.getCause() instanceof SearchException se) throw se;
    throw new SearchException("搜尋連線逾時或回應異常，請檢查網路後重試。");
   }
  }
  try {
   var root = postLive(payload);
   recent.put(cacheKey, root);
   if (demo.record()) demo.put("tavily", cacheKey, root.toString());
   mine.complete(root);
   return root;
  } catch (RuntimeException e) {
   mine.completeExceptionally(e);
   throw e;
  } finally {
   inFlight.remove(cacheKey, mine);
  }
 }
 private final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<tools.jackson.databind.JsonNode>> inFlight = new java.util.concurrent.ConcurrentHashMap<>();

 /**
  * 最近查詢的快取（LRU，最多 200 筆、15 分鐘）：同學連按、重新整理或很多人搜同一個詞時，
  * 不重複呼叫 Tavily，省額度也比較快。只快取成功的回應。
  */
 static final class RecentCache {
  private final tw.edu.nccu.memedetective.ranking.TtlLruCache<String, tools.jackson.databind.JsonNode> delegate;
  RecentCache(int max, long ttlMillis, java.util.function.LongSupplier clock) {
   this.delegate = new tw.edu.nccu.memedetective.ranking.TtlLruCache<>(max, ttlMillis, clock);
  }
  tools.jackson.databind.JsonNode get(String key) { return delegate.get(key); }
  void put(String key, tools.jackson.databind.JsonNode value) { delegate.put(key, value); }
  int size() { return delegate.size(); }
 }
 private final RecentCache recent = new RecentCache(200, 15 * 60 * 1000L, System::currentTimeMillis);

 private tools.jackson.databind.JsonNode postLive(Map<String, Object> payload) {
  if (!enabled) throw new SearchException("搜尋服務目前未啟用。");
  if (key.isBlank()) throw new SearchException("尚未設定 API 金鑰。請在啟動前設定 TAVILY_API_KEY 環境變數。");
  try {
   var body = mapper.writeValueAsString(payload);
   var request = HttpRequest.newBuilder(URI.create("https://api.tavily.com/search"))
       .timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + key)
       .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
   var response = client.send(request, HttpResponse.BodyHandlers.ofString());
   int status = response.statusCode();
   if (status == 401 || status == 403) throw new SearchException("API 金鑰無效或無權限，請檢查 Tavily Dashboard。");
   if (status == 429 || status == 432 || status == 433) throw new SearchException("搜尋次數或額度已達限制，請稍後重試或檢查 Tavily 額度。");
   if (status == 400 || status == 422) {
    log.warn("Tavily 拒絕這個查詢（HTTP {}）", status);
    throw new SearchException("搜尋引擎無法處理這個查詢（例如只有符號或表情符號），請換個關鍵字。", true);
   }
   if (status != 200) {
    log.warn("Tavily 回應 HTTP {}", status);
    throw new SearchException("搜尋服務暫時無法使用，請稍後重試。", true);
   }
   var root = mapper.readTree(response.body());
   if (!root.path("results").isArray()) throw new SearchException("搜尋服務回傳格式異常，請稍後重試。", true);
   return root;
  } catch (SearchException e) { throw e;
  } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new SearchException("搜尋已中斷，請重試。", true);
  } catch (Exception e) { throw new SearchException("搜尋連線逾時或回應異常，請檢查網路後重試。", true); }
 }
 static boolean safeUrl(String url) {
  try { var uri = URI.create(url); return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) && uri.getHost() != null && uri.getUserInfo() == null; }
  catch (IllegalArgumentException e) { return false; }
 }
 public static class SearchException extends RuntimeException {
  private final boolean retryable;
  public SearchException(String message) { this(message, false); }
  public SearchException(String message, boolean retryable) { super(message); this.retryable = retryable; }
  /** 是否屬於可降級重試的錯誤（例如查詢語法 400 或暫時性連線逾時）；未設定金鑰、401/403、429 額度滿皆為 false。 */
  public boolean isRetryable() { return retryable; }
 }
}
