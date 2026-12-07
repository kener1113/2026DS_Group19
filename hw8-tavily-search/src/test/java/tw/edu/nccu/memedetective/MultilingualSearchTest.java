package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import tw.edu.nccu.memedetective.image.*;
import tw.edu.nccu.memedetective.ranking.*;

class MultilingualSearchTest {

    @Test
    void keywordCounterUnicodeBoundariesPreventNonAsciiFalsePositives() {
        // 歐語／俄語／阿拉伯語字詞邊界防護
        assertEquals(1, KeywordCounter.count("un café drôle en été", "été"));
        assertEquals(0, KeywordCounter.count("répété sans arrêt", "été"));
        assertEquals(0, KeywordCounter.count("das ist bärenstark", "bär"));
        assertEquals(0, KeywordCounter.count("überhaupt nicht lustig", "über"));
        assertEquals(1, KeywordCounter.count("смешной кот мем", "кот"));
        assertEquals(0, KeywordCounter.count("страница которая работает", "кот"));
        assertEquals(0, KeywordCounter.count("интересные мемуары автора", "мем"));
        assertEquals(0, KeywordCounter.count("محطة القطار السريع", "قط"));
        // 阿拉伯文母音符號（harakat）自動正規化
        assertEquals(1, KeywordCounter.count("مِيم قِطّ مُضْحِك", "قط"));
        // 韓文黏著助詞保留命中，但單字 짤 不誤中三字以上詞幹 짤막한
        assertEquals(1, KeywordCounter.count("고양이가 너무 웃겨요", "고양이"));
        assertEquals(1, KeywordCounter.count("귀여운 고양이 짤방", "짤"));
        assertEquals(0, KeywordCounter.count("짤막한 뉴스 요약", "짤"));
    }

    @Test
    void autoKeywordsFromQueryHandlesColonsPunctuationAndGenreWeight() {
        List<Keyword> reZero = PageRankingController.autoKeywordsFromQuery("Re:Zero meme", true);
        assertEquals(2, reZero.size());
        assertEquals("Re:Zero", reZero.get(0).term());
        assertEquals(1.0, reZero.get(0).weight(), 1e-6);
        assertEquals("meme", reZero.get(1).term());
        assertEquals(QueryExpander.GENRE_WEIGHT, reZero.get(1).weight(), 1e-6);

        List<Keyword> timeQ = PageRankingController.autoKeywordsFromQuery("10:30 meme", true);
        assertEquals("10:30", timeQ.get(0).term());
        assertEquals(1.0, timeQ.get(0).weight(), 1e-6);

        assertEquals(List.of("cat", "dog"), PageRankingController.keywordsFromQuery("what?! (cat) dog."));
    }

    @Test
    void sitePolicyScriptAwareMemeQueryAndMultilingualFilters() {
        // 依腳本選擇在地補強詞：日文含漢字補 ミーム，絕不誤補繁中「梗圖」
        assertEquals("猫 面白い ミーム", SitePolicy.memeQueryFor("猫 面白い"));
        assertEquals("進撃の巨人 ミーム", SitePolicy.memeQueryFor("進撃の巨人"));
        assertEquals("ねこ おもしろ ミーム", SitePolicy.memeQueryFor("ねこ おもしろ"));
        assertEquals("고양이 웃긴 밈", SitePolicy.memeQueryFor("고양이 웃긴"));
        assertEquals("кот смешной мем", SitePolicy.memeQueryFor("кот смешной"));
        assertEquals("白貓 蛤 梗圖", SitePolicy.memeQueryFor("白貓 蛤"));
        assertEquals("distracted boyfriend meme", SitePolicy.memeQueryFor("distracted boyfriend"));
        // 各語系已有梗圖詞不再重複補字
        assertEquals("", SitePolicy.memeQueryFor("猫 ネタ画像"));
        assertEquals("", SitePolicy.memeQueryFor("고양이 짤"));
        assertEquals("", SitePolicy.memeQueryFor("고양이 짤방"));
        assertEquals("", SitePolicy.memeQueryFor("кот мем"));

        // 多語系字典／小說／電商去背 AI 站降權
        assertTrue(SitePolicy.nonMemePagePenalty("https://www.dictionary.com/browse/fine", "Fine Definition").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://kotobank.jp/word/猫", "猫とは - コトバンク 辞書").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://dic.naver.com/entry/고양이", "고양이 - 국어사전").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://www.larousse.fr/dictionnaires/francais/chat", "Dictionnaire").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://dle.rae.es/gato", "Diccionario RAE").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://www.redbubble.com/i/bath-mat/cat-meme", "Cat Meme Bath Mat").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://www.amazon.com/dp/B001", "Perro sorprendido").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://www.pngegg.com/es/png-cat", "Gato gracioso png").applied());
        assertTrue(SitePolicy.nonMemePagePenalty("https://www.seaart.ai/article/cat", "고양이 짤 프롬프트").applied());

        // 多語系在地梗圖站正向加權
        assertFalse(SitePolicy.memePageReason("https://bokete.jp/boke/1", "猫ミーム ネタ画像").isEmpty());
        assertFalse(SitePolicy.memePageReason("https://www.fmkorea.com/1", "고양이 짤방").isEmpty());
        assertFalse(SitePolicy.memePageReason("https://pikabu.ru/story/1", "Смешной кот мем").isEmpty());
    }

    @Test
    void queryExpanderMultilingualStopwordsGenreAndMixedScriptSegmentation() {
        List<QueryTerm> ja = QueryExpander.expand("猫ミーム面白い");
        assertEquals(List.of("猫", "ミーム", "面白い"), ja.stream().map(QueryTerm::term).toList());
        assertEquals(QueryExpander.GENRE_WEIGHT, ja.get(1).baseWeight(), 1e-6);
        assertTrue(ja.get(0).variants().contains("cat"));

        List<QueryTerm> ko = QueryExpander.expand("고양이 는 짤");
        assertEquals(List.of("고양이", "짤"), ko.stream().map(QueryTerm::term).toList());
        assertEquals(QueryExpander.GENRE_WEIGHT, ko.get(1).baseWeight(), 1e-6);
        assertTrue(ko.get(0).variants().contains("cat"));

        List<QueryTerm> fr = QueryExpander.expand("le chat de la maison meme");
        assertEquals(List.of("chat", "maison", "meme"), fr.stream().map(QueryTerm::term).toList());
    }

    @Test
    void relatedTermExtractorSupportsMultilingualScriptsAndFiltersSocialUi() {
        // 日文假名
        var ja = RelatedTermExtractor.extract(
                List.of(new RelatedTermExtractor.Doc("ja1.jp", "猫 ミーム ハッピー ダンス あるある"),
                        new RelatedTermExtractor.Doc("ja2.jp", "猫 ミーム ハッピー ダンス あるある facebook twitter")),
                List.of(new RelatedTermExtractor.Doc("jr.jp", "天気 予報")),
                List.of("猫"), 10).stream().map(RelatedTermExtractor.RelatedTerm::term).toList();
        assertTrue(ja.containsAll(List.of("ミーム", "ハッピー", "ダンス", "あるある")), ja.toString());
        assertFalse(ja.contains("facebook") || ja.contains("twitter"), ja.toString());

        // 韓文
        var ko = RelatedTermExtractor.extract(
                List.of(new RelatedTermExtractor.Doc("ko1.kr", "고양이 귀여운 짤방 리액션 sns"),
                        new RelatedTermExtractor.Doc("ko2.kr", "고양이 귀여운 짤방 리액션 sns")),
                List.of(), List.of("고양이"), 10).stream().map(RelatedTermExtractor.RelatedTerm::term).toList();
        assertTrue(ko.containsAll(List.of("귀여운", "짤방", "리액션")), ko.toString());
        assertFalse(ko.contains("sns"), ko.toString());

        // 法文帶重音（不可切出亂碼 dr / caf）
        var fr = RelatedTermExtractor.extract(
                List.of(new RelatedTermExtractor.Doc("fr1.fr", "chat drôle humour rire le la les pour"),
                        new RelatedTermExtractor.Doc("fr2.fr", "chat drôle rire humour le la les pour")),
                List.of(), List.of("chat"), 10).stream().map(RelatedTermExtractor.RelatedTerm::term).toList();
        assertTrue(fr.contains("drôle") && fr.contains("humour") && fr.contains("rire"), fr.toString());
        assertFalse(fr.contains("dr") || fr.contains("le") || fr.contains("pour"), fr.toString());

        // 俄文西里爾
        var ru = RelatedTermExtractor.extract(
                List.of(new RelatedTermExtractor.Doc("ru1.ru", "кот кошка котик смешной pinterest"),
                        new RelatedTermExtractor.Doc("ru2.ru", "кот кошка котик смешной pinterest")),
                List.of(), List.of("кот"), 10).stream().map(RelatedTermExtractor.RelatedTerm::term).toList();
        assertTrue(ru.containsAll(List.of("кошка", "котик", "смешной")), ru.toString());
        assertFalse(ru.contains("pinterest"), ru.toString());
    }

    @Test
    void imageRankerMultilingualMatchingDiversityAndShopPenalty() {
        HtmlHandler offline = mock(HtmlHandler.class);
        when(offline.fetch(any())).thenAnswer(i -> FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "403"));
        ImageRanker ranker = new ImageRanker(offline);

        // 英文複數 cats 匹配單數 cat、字典降權、同頁防洗版
        String q = "cats crying meme";
        List<ImageCandidate> cs = List.of(
                new ImageCandidate("https://img.dictionary.com/cats-crying.jpg", "https://www.dictionary.com/browse/crying",
                        "Cats Crying Definition", "Dictionary illustration of cats crying", 1, 1, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://blog.test/1.jpg", "https://blog.test/same", "Daily pet blog", "cats photo", 2, 2, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://blog.test/2.jpg", "https://blog.test/same", "Daily pet blog", "cats photo", 3, 2, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://i.imgflip.com/crying-cat-meme.jpg", "https://imgflip.com/memegenerator/crying-cat",
                        "Crying Cat Meme Template", "Sad white cat crying meme template", 4, 3, q, ImageCandidate.Origin.RESULT_PAGE));
        ImageRanking ranking = ranker.rank(new ImageSearchResult(q, cs, 4, 4, 0, 0), 1, 1);
        assertEquals("https://i.imgflip.com/crying-cat-meme.jpg", ranking.images().get(0).candidate().imageUrl());

        // 同來源頁第 2 張應比第 1 張低分（防洗版衰減）
        RankedImage b1 = ranking.images().stream().filter(i -> i.candidate().imageUrl().endsWith("/1.jpg")).findFirst().orElseThrow();
        RankedImage b2 = ranking.images().stream().filter(i -> i.candidate().imageUrl().endsWith("/2.jpg")).findFirst().orElseThrow();
        assertTrue(b1.finalScore() > b2.finalScore(), "同來源頁第 2 張應套用多樣性衰減");

        // 俄文真梗圖打敗子字串假陽性回憶錄
        String ruQ = "кот мем";
        List<ImageCandidate> ruCs = List.of(
                new ImageCandidate("https://bookblog.ru/cover.jpg", "https://bookblog.ru/memoir",
                        "История которая вошла в мемуары", "Книга которая описывает мемуары", 1, 1, ruQ, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://cs.pikabu.ru/%D0%BA%D0%BE%D1%82_%D0%BC%D0%B5%D0%BC.jpg", "https://pikabu.ru/story/9",
                        "Смешной кот мем", "Удивлённый кот мем", 4, 2, ruQ, ImageCandidate.Origin.RESULT_PAGE));
        ImageRanking ruRanking = ranker.rank(new ImageSearchResult(ruQ, ruCs, 2, 2, 0, 0), 1, 1);
        assertTrue(ruRanking.images().get(0).candidate().sourcePageUrl().contains("pikabu.ru"));
        // 俄文檔名應成功被擷取，TikTok ~tplv 隨機亂碼檔名應被排除
        Evidence fnEv = ruRanking.images().get(0).evidence().stream()
                .filter(e -> e.field() == EvidenceField.FILENAME).findFirst().orElseThrow();
        assertTrue(fnEv.present() && fnEv.text().contains("кот"));
        ImageRanking tiktokRank = ranker.rank(new ImageSearchResult("dog", List.of(
                new ImageCandidate("https://p16-sign.tiktokcdn.com/oULUCyLAQNXXjieAeAfhLYv5jxqtM~tplv-tiktokx-origin.jpeg",
                        "", "", "scared dog meme", 1, 0, "dog", ImageCandidate.Origin.TOP_LEVEL)), 1, 0, 1, 0), 1, 1);
        Evidence tiktokFn = tiktokRank.images().get(0).evidence().stream()
                .filter(e -> e.field() == EvidenceField.FILENAME).findFirst().orElseThrow();
        assertFalse(tiktokFn.present(), "TikTok 隨機 CDN ID + ~tplv 後綴應視為不可讀檔名");

        // fuseRrf 應合併保留兩邊的 resultPages
        ImageSearchResult r1 = new ImageSearchResult("q", List.of(), 1, 0, 0, 0,
                List.of(new ImageSearchResult.ResultPage("https://a.test/", "A", 1)));
        ImageSearchResult r2 = new ImageSearchResult("q meme", List.of(
                new ImageCandidate("https://i.test/1.jpg", "https://b.test/", "B", "", 1, 1, "q meme", ImageCandidate.Origin.RESULT_PAGE)),
                1, 1, 0, 0, List.of(new ImageSearchResult.ResultPage("https://b.test/", "B", 1)));
        ImageSearchResult r1NonEmpty = new ImageSearchResult("q", List.of(
                new ImageCandidate("https://i.test/0.jpg", "https://a.test/", "A", "", 1, 1, "q", ImageCandidate.Origin.RESULT_PAGE)),
                1, 1, 0, 0, r1.resultPages());
        ImageSearchResult fused = ImageRanker.fuseRrf("q", r1NonEmpty, r2);
        assertEquals(2, fused.resultPages().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void htmlHandlerSniffsMetaCharsetAndExtractsSrcsetAndContentLinksFirst() throws Exception {
        byte[] sjis = "<html><head><meta charset=\"Shift_JIS\"><title>猫ミーム</title></head><body>面白い猫ミーム</body></html>"
                .getBytes(Charset.forName("Shift_JIS"));
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> resp = mock(HttpResponse.class);
        when(resp.statusCode()).thenReturn(200);
        when(resp.body()).thenReturn(new ByteArrayInputStream(sjis));
        when(resp.headers()).thenReturn(HttpHeaders.of(Map.of("Content-Type", List.of("text/html")), (a, b) -> true));
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) resp);

        var ctor = HtmlHandler.class.getDeclaredConstructor(HttpClient.class, java.util.function.Predicate.class);
        ctor.setAccessible(true);
        HtmlHandler handler = ctor.newInstance(c, (java.util.function.Predicate<java.net.URI>) u -> true);
        FetchedPage page = handler.fetch("https://ja.example.jp/sjis");
        assertTrue(page.ok());
        assertEquals("猫ミーム", page.title());
        assertEquals(2, KeywordCounter.count(page.text(), "ミーム"));

        // srcset 索引 + <a> 外層文字
        var doc = Jsoup.parse(
                "<nav><a href='/login'>Login</a></nav><main><a href='/cat-meme'>Cat</a>"
                        + "<div class='card'><a href='/post/1'><img src='/blank.gif' srcset='/real-cat.jpg 800w'></a><h3>Crying Cat Meme</h3></div></main>",
                "https://example.test/");
        List<String> links = HtmlHandler.extractLinks(doc);
        assertEquals("https://example.test/cat-meme", links.get(0), "正文連結應排在 nav 連結前面");
        List<ImageContext> imgs = HtmlHandler.extractImages(doc);
        assertEquals(1, imgs.size());
        assertTrue(imgs.get(0).extraSrcs().contains("https://example.test/real-cat.jpg"));
        assertTrue(imgs.get(0).nearby().contains("Crying Cat Meme"));
    }

    @Test
    void rankingEngineBlocksZeroTopicMemePortalStuffing() {
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetch("https://knowyourmeme.com/memes")).thenReturn(new FetchedPage(
                "https://knowyourmeme.com/memes", "https://knowyourmeme.com/memes", FetchStatus.OK, 200,
                "Popular Memes | Know Your Meme", "meme ".repeat(30), ""));
        when(html.fetch("https://catblog.test/crying")).thenReturn(new FetchedPage(
                "https://catblog.test/crying", "https://catblog.test/crying", FetchStatus.OK, 200,
                "Crying Cat Origin", "cat cat cat meme meme", ""));
        List<PageNode> ranked = new RankingEngine(html).rankPages(
                List.of("https://knowyourmeme.com/memes", "https://catblog.test/crying"),
                List.of(new Keyword("cat", 1), new Keyword("meme", 1)), true);
        assertEquals("https://catblog.test/crying", ranked.get(0).getUrl(), "命中主題詞的網頁應排在零主題詞刷分的梗圖站前面");
    }

    @Test
    void siteExplorerPrioritizesContentLinksOverNavBoilerplate() {
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetchRobotsTxt(any())).thenReturn("");
        List<String> rootLinks = new java.util.ArrayList<>();
        for (int i = 1; i <= 10; i++) rootLinks.add("https://s.test/nav-" + i);
        rootLinks.add("https://s.test/cat-meme-1");
        rootLinks.add("https://s.test/cat-meme-2");
        when(html.fetch(any())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            if (u.equals("https://s.test/")) return new FetchedPage(u, u, FetchStatus.OK, 200, "Home", "cat", "", rootLinks);
            if (u.contains("/cat-meme-")) return new FetchedPage(u, u, FetchStatus.OK, 200, "Cat", "cat cat cat", "", List.of());
            return new FetchedPage(u, u, FetchStatus.OK, 200, "Nav", "terms login", "", List.of());
        });
        PageTree tree = new SiteExplorer(html).explore("https://s.test/", List.of(new Keyword("cat", 1)), SiteExplorer.Limits.DEFAULT);
        long contentVisited = tree.getBfsOrder().stream().filter(n -> n.getUrl().contains("/cat-meme-")).count();
        assertEquals(2, contentVisited, "應優先探索關鍵字正文頁，而非被前 10 個 nav 連結餓死");
        assertTrue(tree.getChildAverage() > 0);
    }
}
