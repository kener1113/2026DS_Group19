package tw.edu.nccu.memedetective.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;
import tw.edu.nccu.memedetective.ranking.ImageContext;

class ImageRankerTest {
    private static ImageCandidate top(int rank, String url, String desc, String q) {
        return new ImageCandidate(url, "", "", desc, rank, 0, q, ImageCandidate.Origin.TOP_LEVEL);
    }

    private static ImageCandidate onPage(int rank, String url, String page, String title, String desc, String q) {
        return new ImageCandidate(url, page, title, desc, rank, 1, q, ImageCandidate.Origin.RESULT_PAGE);
    }

    private static HtmlHandler failingPages() {
        HtmlHandler h = mock(HtmlHandler.class);
        when(h.fetch(anyString())).thenAnswer(i -> FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "HTTP 403"));
        return h;
    }

    /** 2026/12/02 在 yu 的 Mac 實測「白貓 蛤 七彩背景 梗圖」時 Tavily 回傳的前 5 張頂層圖片描述（原文）。 */
    static ImageSearchResult huhCatLive() {
        String q = "白貓 蛤 七彩背景 梗圖";
        List<ImageCandidate> cs = new ArrayList<>(List.of(
                top(1, "https://dailyview.test/2023-12/a2bb7f8d-0c1e.jpg", "A white cat on a patterned rug looks up with a confused huh? expression", q),
                top(2, "https://memeprod.test/user-wtf/1704459837506.jpg", "一隻表情驚訝的白貓站在七彩閃耀的背景前，頭頂上浮現著大大的「蛤」字。", q),
                top(3, "https://memeprod.test/user-gif-post/1731985722745.gif", "A white cat with a distinctive black patch on its head is sitting", q),
                top(4, "https://i.ytimg.test/vi/JIok3l7c-KM/maxresdefault.jpg", "一隻白貓坐在室內地毯上，頭頂有黑色毛髮形成類似「蛤」字的造型，表情呆萌，背景雖非七彩但整體構圖符合網路梗", q),
                top(5, "https://memeprod.test/user-gif-post/1752466271070.gif", "A white cat with a black patch on its head stands against a wall", q)));
        for (int i = 6; i <= 8; i++) {
            cs.add(onPage(i, "https://forum.test/img/" + i + ".jpg", "https://forum.test/post", "白貓梗圖討論串", "", q));
        }
        return new ImageSearchResult(q, cs, 8, 1, 5, 0);
    }

    @Test
    void conservativeRankingRequiresDescriptionAndMatchingImageContext() {
        String query = "penguin";
        String source = "https://example.test/article";
        String image = "https://cdn.test/penguin-photo.jpg";
        String first = "https://cdn.test/first.jpg";
        var candidates = List.of(top(1, first, query, query), onPage(2, image, source, query, query, query));
        var search = new ImageSearchResult(query, candidates, 2, 1, 1, 0);

        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetch(source)).thenReturn(HtmlHandler.fromHtml(source, source, 200,
                "<img src='https://other.test/penguin-photo.jpg' alt='penguin'>"));
        var ranker = new ImageRanker(html);
        assertEquals(first, ranker.rankConservatively(search).images().get(0).candidate().imageUrl());

        when(html.fetch(source)).thenReturn(HtmlHandler.fromHtml(source, source, 200,
                "<img src='" + image + "' alt='penguin'>"));
        var ranked = ranker.rankConservatively(search).images().get(0);
        assertEquals(image, ranked.candidate().imageUrl());
        assertEquals(ranked.p() + 0.5, ranked.finalScore(), 1e-9);
    }

    @Test
    void conservativeRankingKeepsDescribedLocalLibraryImagesAboveVerifiedWebImages() {
        String query = "penguin";
        String source = "https://example.test/article";
        String web = "https://cdn.test/penguin-photo.jpg";
        var local = new ImageCandidate("/local-memes/penguin.png", "", "", "penguin", 2, 0, query,
                ImageCandidate.Origin.LOCAL_LIBRARY, "本機梗圖庫");
        var candidates = List.of(top(1, "https://cdn.test/first.jpg", query, query), local,
                onPage(3, web, source, query, query, query));
        var search = new ImageSearchResult(query, candidates, 3, 1, 2, 0);
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetch(source)).thenReturn(HtmlHandler.fromHtml(source, source, 200,
                "<img src='" + web + "' alt='penguin'>"));
        var images = new ImageRanker(html).rankConservatively(search).images();
        RankedImage localRanked = images.stream().filter(i -> i.candidate().origin() == ImageCandidate.Origin.LOCAL_LIBRARY).findFirst().orElseThrow();
        RankedImage webRanked = images.stream().filter(i -> i.candidate().imageUrl().equals(web)).findFirst().orElseThrow();
        assertEquals(localRanked.p() + 0.5, localRanked.finalScore(), 1e-9);
        assertTrue(localRanked.newRank() < webRanked.newRank(), "local=" + localRanked.newRank() + " web=" + webRanked.newRank());
    }

    @Test
    void sitePlaceholderImagesArePenalizedButSimilarMemeNamesAreNot() {
        assertEquals(ImageRanker.NOISE_PENALTY, ImageRanker.nonContentPenalty(
                top(1, "https://star.setn.com/content/images/DefaultImage.png", "", "x")).factor(), 1e-9);
        assertEquals(ImageRanker.NOISE_PENALTY, ImageRanker.nonContentPenalty(
                top(1, "https://cdn.test/assets/no-image.jpg", "", "x")).factor(), 1e-9);
        assertEquals(1.0, ImageRanker.nonContentPenalty(
                top(1, "https://cdn.test/memes/default-dance-meme.png", "", "x")).factor(), 1e-9);
    }

    @Test
    void huhCatTargetMovesFromSecondToFirst() {
        ImageRanking r = new ImageRanker(failingPages()).rank(huhCatLive(), ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU);
        RankedImage first = r.images().get(0);
        assertEquals("https://memeprod.test/user-wtf/1704459837506.jpg", first.candidate().imageUrl());
        assertEquals(2, first.baseRank());
        assertTrue(first.v() > 0.6, "V=" + first.v());
        // 平衡預設權重（λ=0.4、μ=0.6）下，原第 1 名不會再被第 4 名的否定語反例「背景雖非七彩」反超
        RankedImage oldFirst = r.images().stream().filter(i -> i.baseRank() == 1).findFirst().orElseThrow();
        assertEquals(2, oldFirst.newRank());
        assertEquals("https://i.ytimg.test/vi/JIok3l7c-KM/maxresdefault.jpg", r.images().get(2).candidate().imageUrl());
    }

    @Test
    void conceptsMergeTranslationsSplitCompoundsAndCarryIdf() {
        ImageRanking r = new ImageRanker(failingPages()).rank(huhCatLive(), 1, 1);
        assertEquals(List.of("白貓", "蛤", "七彩", "背景", "梗圖"), r.terms().stream().map(QueryTerm::term).toList());
        QueryTerm cat = r.terms().get(0);
        assertEquals(List.of("white cat"), cat.variants());
        assertEquals(1.0, cat.baseWeight());
        // 白貓概念（白貓 或 white cat）出現在 #1～#5 的描述與 #6～#8 的來源頁標題 = 8/8
        assertEquals(Math.log(1 + 8.0 / 8), cat.idf(), 1e-9);
        QueryTerm rainbow = r.terms().get(2);
        assertEquals(Math.log(1 + 8.0 / 2), rainbow.idf(), 1e-9); // 七彩：#2、#4
        // 只靠英文翻譯命中時打 0.5 折，並標示（譯）
        RankedImage oldFirst = r.images().stream().filter(i -> i.baseRank() == 1).findFirst().orElseThrow();
        Evidence d = oldFirst.evidence().stream().filter(e -> e.field() == EvidenceField.DESCRIPTION).findFirst().orElseThrow();
        assertEquals(List.of("白貓（譯）", "蛤（譯）"), d.matchedTerms());
    }

    @Test
    void relatedTermsBecomeHalfWeightConcepts() {
        List<QueryTerm> t = QueryExpander.expand("this is fine meme");
        assertEquals(List.of("fine", "meme", "dog", "fire"), t.stream().map(QueryTerm::term).toList());
        assertEquals(0.5, t.get(2).baseWeight());
        assertEquals("fine", t.get(2).expandedFrom());
        assertEquals(List.of("梗圖"), t.get(1).variants());
    }

    @Test
    void noiseRulesFromLiveRun() {
        ImageCandidate kymMain = new ImageCandidate("https://i.kym-cdn.com/entries/icons/original/000/018/012/this_is_fine.jpeg",
                "", "", "", 1, 0, "q", ImageCandidate.Origin.TOP_LEVEL);
        ImageCandidate noface = new ImageCandidate("https://avatar2.bahamut.com.tw/noface_s.png", "", "", "", 1, 0, "q", ImageCandidate.Origin.TOP_LEVEL);
        ImageCandidate nsfw = new ImageCandidate("https://a.kym-cdn.com/assets/image-covers/nsfw-small-abc.png", "", "", "", 1, 0, "q", ImageCandidate.Origin.TOP_LEVEL);
        ImageCandidate uiIcon = new ImageCandidate("https://x.test/static/icons/menu-icon.png", "", "", "", 1, 0, "q", ImageCandidate.Origin.TOP_LEVEL);
        ImageCandidate dicebear = new ImageCandidate("https://api.dicebear.com/9.x/bottts/png?seed=419133", "", "", "", 1, 0, "q", ImageCandidate.Origin.TOP_LEVEL);
        assertEquals("", ImageRanker.noiseReason(kymMain, java.util.Map.of(), null));
        assertTrue(ImageRanker.noiseReason(noface, java.util.Map.of(), null).contains("noface"));
        assertTrue(ImageRanker.noiseReason(nsfw, java.util.Map.of(), null).contains("nsfw"));
        assertTrue(ImageRanker.noiseReason(uiIcon, java.util.Map.of(), null).contains("icon"));
        assertTrue(ImageRanker.noiseReason(dicebear, java.util.Map.of(), null).contains("dicebear.com"));
    }

    @Test
    void missingEvidenceIsRecordedWithReasonAndNotScored() {
        ImageRanking r = new ImageRanker(failingPages()).rank(huhCatLive(), 1, 1);
        RankedImage target = r.images().get(0);
        Evidence title = target.evidence().stream().filter(e -> e.field() == EvidenceField.TITLE).findFirst().orElseThrow();
        assertFalse(title.present());
        assertEquals("沒有來源頁", title.missingReason());
        RankedImage forum = r.images().stream().filter(i -> i.baseRank() == 6).findFirst().orElseThrow();
        Evidence alt = forum.evidence().stream().filter(e -> e.field() == EvidenceField.ALT).findFirst().orElseThrow();
        assertEquals("來源頁抓取失敗：網站回傳錯誤狀態碼", alt.missingReason());
        Evidence desc = forum.evidence().stream().filter(e -> e.field() == EvidenceField.DESCRIPTION).findFirst().orElseThrow();
        assertEquals("Tavily 未提供描述", desc.missingReason());
        assertEquals(1, r.sourcePagesFailed());
    }

    @Test
    void altCaptionAndNearbyTextComeFromTheSourcePage() {
        String q = "this is fine";
        HtmlHandler h = mock(HtmlHandler.class);
        when(h.fetch("https://kym.test/fine")).thenReturn(new FetchedPage("https://kym.test/fine", "https://kym.test/fine",
                FetchStatus.OK, 200, "This Is Fine", "", "", List.of(), List.of(
                        new ImageContext("https://cdn.kym.test/original/this_is_fine.jpeg", "this is fine dog", "", "The original comic", "", 600, 400),
                        new ImageContext("https://cdn.kym.test/logo.svg", "", "", "", "", 0, 0),
                        new ImageContext("https://cdn.kym.test/u/44.png", "Unknown user", "", "", "", 44, 44))));
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://cdn.kym.test/logo.svg", "https://kym.test/fine", "This Is Fine | KYM", "", q),
                onPage(2, "https://cdn.kym.test/u/44.png", "https://kym.test/fine", "This Is Fine | KYM", "", q),
                onPage(3, "https://i.kym-cdn.test/entries/this_is_fine.jpeg", "https://kym.test/fine", "This Is Fine | KYM", "", q),
                onPage(4, "https://imgflip.test/imgflip_logo.png", "https://kym.test/fine", "This Is Fine | KYM", "Imgflip Logo", q),
                onPage(5, "https://miro.medium.test/v2/resize:fill:88:88/abc.jpg", "https://kym.test/fine", "This Is Fine | KYM", "Christopher Skelly", q));
        ImageRanking r = new ImageRanker(h).rank(new ImageSearchResult(q, cs, 1, 1, 0, 0), 1, 1);

        RankedImage best = r.images().get(0);
        assertEquals(3, best.baseRank()); // 真正的 This is fine 圖從 #3 升到 #1
        Evidence alt = best.evidence().stream().filter(e -> e.field() == EvidenceField.ALT).findFirst().orElseThrow();
        assertEquals("this is fine dog", alt.text()); // 以檔名比對到頁面上不同 CDN 網址的同一張圖
        Evidence nearby = best.evidence().stream().filter(e -> e.field() == EvidenceField.NEARBY).findFirst().orElseThrow();
        assertEquals("圖片附近沒有文字", nearby.missingReason());
        assertFalse(best.isNoise());

        List<String> reasons = r.images().stream().filter(RankedImage::isNoise).map(RankedImage::noiseReason).toList();
        assertEquals(4, reasons.size(), reasons.toString());
        assertTrue(reasons.stream().anyMatch(s -> s.contains("logo")));
        assertTrue(reasons.stream().anyMatch(s -> s.contains("88×88")));
        assertTrue(r.images().stream().filter(RankedImage::isNoise).allMatch(i -> i.newRank() > 1));
    }

    @Test
    void filenameAndExpansionHelpers() {
        assertEquals("this is fine", ImageRanker.filenameText("https://x.test/a/this-is-fine.png"));
        assertEquals("", ImageRanker.filenameText("https://x.test/a/1704459837506.jpg"));
        assertEquals("白貓 蛤", ImageRanker.filenameText("https://x.test/%E7%99%BD%E8%B2%93_%E8%9B%A4.jpg"));
        List<QueryTerm> t = QueryExpander.expand("白貓 蛤 七彩背景 梗圖");
        assertEquals(5, t.size()); // 七彩背景拆成七彩、背景；翻譯不另成概念
    }

    @Test
    void memeBoostLiftsMemeSiteAndFeatureAbovePlainPhotoAndPenalizesStockOrBanner() {
        String q = "cat";
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://photo.test/cat.jpg", "https://news.test/cat", "Cute cat", "A cat sitting", q),
                onPage(2, "https://i.imgflip.com/cat_meme.jpg", "https://imgflip.com/memetemplate/cat", "Cat meme template", "A cat meme with caption", q),
                onPage(3, "https://image.shutterstock.com/cat.jpg", "https://shutterstock.com/cat", "Cat stock", "A cat photo", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 3, 3, 0, 0), 1, 1);

        RankedImage first = r.images().get(0);
        assertEquals("https://i.imgflip.com/cat_meme.jpg", first.candidate().imageUrl());
        assertTrue(first.hasMemeBoost());
        assertTrue(first.memeReason().contains("imgflip.com"));

        RankedImage stock = r.images().stream().filter(i -> i.candidate().imageUrl().contains("shutterstock")).findFirst().orElseThrow();
        assertTrue(stock.isNoise());
        assertTrue(stock.noiseReason().contains("商業浮水印圖庫"));

        ImageContext banner = new ImageContext("https://x.test/b.jpg", "", "", "", "", 900, 120);
        assertTrue(ImageRanker.noiseReason(cs.get(0), java.util.Map.of(), banner).contains("長寬比"));
    }

    @Test
    void memeQueryAndRrfFusionPrioritizeMemeCandidates() {
        assertEquals("白貓 蛤 梗圖", ImageRanker.memeQueryFor("白貓 蛤"));
        assertEquals("this is fine meme", ImageRanker.memeQueryFor("this is fine"));
        assertEquals("", ImageRanker.memeQueryFor("白貓 蛤 梗圖"));
        assertEquals("", ImageRanker.memeQueryFor("doge meme"));

        ImageSearchResult orig = new ImageSearchResult("doge", List.of(
                top(1, "https://news.test/shiba.jpg", "A real shiba dog", "doge"),
                top(2, "https://imgflip.com/doge.jpg", "Doge meme", "doge")), 2, 0, 2, 0);
        ImageSearchResult meme = new ImageSearchResult("doge meme", List.of(
                top(1, "https://imgflip.com/doge.jpg", "Doge meme", "doge meme"),
                top(2, "https://kym-cdn.com/doge2.jpg", "Classic doge template", "doge meme")), 2, 0, 2, 0);
        ImageSearchResult fused = ImageRanker.fuseRrf("doge", orig, meme);
        assertEquals(3, fused.candidates().size());
        assertEquals("https://imgflip.com/doge.jpg", fused.candidates().get(0).imageUrl());
    }

    @Test
    void chineseDictionaryPagesArePenalizedBelowMemesForIdiomsAndSingleChars() {
        String q = "血流成河";
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://dict.idioms.moe.edu.tw/img/card.png", "https://dict.idioms.moe.edu.tw/idiomView.jsp?ID=1", "血流成河 - 教育部成語典", "血流成河釋義與例句", q),
                onPage(2, "https://www.moedict.tw/share.png", "https://www.moedict.tw/蛤", "蛤 - 萌典", "部首虫，筆順示範", q),
                onPage(3, "https://example.test/idiom.png", "https://example.test/post", "漸行漸遠成語辭典釋義與造句", "成語造句說明", q),
                top(4, "https://memeprod.ap-south-1.linodeobjects.com/user-meme/12345.jpg", "血流成河 梗圖", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 4, 3, 1, 0), 1, 1);

        RankedImage first = r.images().get(0);
        assertEquals("https://memeprod.ap-south-1.linodeobjects.com/user-meme/12345.jpg", first.candidate().imageUrl());
        assertTrue(first.hasMemeBoost());
        assertEquals(3, r.images().stream().filter(RankedImage::isNoise).count());
        assertTrue(r.images().stream().filter(RankedImage::isNoise).allMatch(i -> i.noiseReason().contains("字典")));
    }

    @Test
    void conservativeCountsTheTavilyDescriptionEvenWhenDomainModeDropsItAsDuplicate() {
        // Domain-Aware 模式把「和網頁 alt 一字不差的描述」視為重複、不計 V；修正版沿用固定池驗證過的定義照原文計 V，證據清單也照實顯示
        String q = "two buttons";
        String source = "https://site.test/post";
        String image = "https://site.test/two-buttons.jpg";
        String alt = "two buttons sweating guy";
        var search = new ImageSearchResult(q, List.of(onPage(1, image, source, "Two Buttons", alt, q)), 1, 1, 0, 0);
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetch(source)).thenReturn(HtmlHandler.fromHtml(source, source, 200, "<img src='" + image + "' alt='" + alt + "'>"));
        var ranker = new ImageRanker(html);

        RankedImage domain = ranker.rank(search, ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU).images().get(0);
        assertEquals(0.0, domain.v(), 1e-9);
        RankedImage conservative = ranker.rankConservatively(search).images().get(0);
        assertEquals(1.0, conservative.v(), 1e-9);
        assertEquals(conservative.p() + 0.5, conservative.finalScore(), 1e-9);
        Evidence desc = conservative.evidence().stream().filter(e -> e.field() == EvidenceField.DESCRIPTION).findFirst().orElseThrow();
        assertTrue(desc.present());
        assertEquals(1.0, desc.coverage(), 1e-9);
    }

    @Test
    void generatedAvatarsArePenalizedInBothModes() {
        // 實測「蛤貓」：dicebear 依亂數種子畫的機器人頭像排在第 2 名
        String q = "蛤貓";
        List<ImageCandidate> cs = List.of(
                top(1, "https://memeprod.ap-south-1.linodeobjects.com/user-template/1.png", "蛤貓", q),
                top(2, "https://api.dicebear.com/9.x/bottts/png?seed=110899", "", q),
                top(3, "https://cdn.test/cat.jpg", "", q));
        var search = new ImageSearchResult(q, cs, 3, 0, 3, 0);
        for (ImageRanking r : List.of(new ImageRanker(failingPages()).rankConservatively(search),
                new ImageRanker(failingPages()).rank(search, 1, 1))) {
            RankedImage avatar = r.images().stream().filter(i -> i.candidate().imageUrl().contains("dicebear")).findFirst().orElseThrow();
            assertEquals(ImageRanker.NOISE_PENALTY, avatar.noisePenalty(), 1e-9);
            assertTrue(avatar.noiseReason().contains("dicebear.com"));
            assertEquals(3, avatar.newRank());
        }
    }

    @Test
    void queryWordInImageUrlIsNotTreatedAsInterfaceIcon() {
        // eval c09：查 two buttons 時，網址含 button 的正確模板原本被當按鈕圖示 ×0.25，從第 1 名掉到第 19 名
        String q = "two buttons meme sweating";
        List<ImageCandidate> cs = List.of(
                top(1, "https://cdn-useast1.kapwing.com/static/templates/two-buttons-meme-template-full-a8336bc4.webp",
                        "two buttons meme sweating", q),
                top(2, "https://cdn.test/artwork/sweating-guy.jpg", "two buttons sweating", q),
                top(3, "https://cdn.test/ui/button-submit.png", "a button", "cat meme"));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 3, 0, 3, 0), 1, 1);
        RankedImage template = r.images().stream().filter(i -> i.candidate().imageUrl().contains("kapwing")).findFirst().orElseThrow();
        assertEquals(1.0, template.noisePenalty(), 1e-9);
        assertEquals(1, template.newRank());
        // 查詢沒提到 button 時，同樣的規則仍會擋下真正的按鈕圖示
        var other = ImageRanker.noisePenalty(cs.get(2), java.util.Map.of(), null, true, "cat meme");
        assertEquals(ImageRanker.NOISE_PENALTY, other.factor(), 1e-9);
    }

    @Test
    void imageOnNewsCdnWithoutNewsSourcePageIsNotPenalized() {
        // eval c06：Tavily 頂層圖片放在 nownews 的 CDN、沒有來源頁，原本只憑圖片網域 ×0.45 從第 1 名掉到第 46 名
        String q = "黑人問號 梗圖";
        String desc = "A black man with a fade haircut and goatee ... surrounded by question marks.";
        var exact = new ImageCandidate("https://media.nownews.com/nn_media/thumbnail/2023/10/1697610780985-490c32a5a81b48eeb4f71a042a84a14f-576x576.webp",
                "", "", desc, 1, 0, q, ImageCandidate.Origin.TOP_LEVEL);
        assertEquals(1.0, ImageRanker.noisePenalty(exact, java.util.Map.of(EvidenceField.DESCRIPTION, desc), null, true, q).factor(), 1e-9);
        // 來源頁是新聞報導、且沒有梗圖特徵的配圖照舊降權
        var story = new ImageCandidate("https://udn.com/photo/1.jpg", "https://udn.com/news/story/1", "網嘆都是同齡人 新聞報導",
                "", 2, 1, q, ImageCandidate.Origin.RESULT_PAGE);
        assertEquals(tw.edu.nccu.memedetective.ranking.SitePolicy.NEWS_PENALTY,
                ImageRanker.noisePenalty(story, java.util.Map.of(EvidenceField.TITLE, "網嘆都是同齡人 新聞報導"), null, true, q).factor(), 1e-9);
    }

    @Test
    void novelAndVideoThumbnailsArePenalizedBelowMemes() {
        String q = "都是同齡人";
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://qidian.com/cover/1.jpg", "https://www.qidian.com/book/1", "都是同齡人 第12章 小說連載", "都是同齡人小說封面", q),
                onPage(2, "https://i.ytimg.com/vi/abc12345/hqdefault.jpg", "https://www.youtube.com/watch?v=abc12345", "都是同齡人 精華剪輯", "都是同齡人影片", q),
                onPage(3, "https://udn.com/photo/1.jpg", "https://udn.com/news/story/1", "網嘆都是同齡人 新聞報導", "都是同齡人新聞", q),
                top(4, "https://memeprod.ap-south-1.linodeobjects.com/user-meme/999.jpg", "都是同齡人 梗圖", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 4, 3, 1, 0), 1, 1);

        assertEquals("https://memeprod.ap-south-1.linodeobjects.com/user-meme/999.jpg", r.images().get(0).candidate().imageUrl());
        RankedImage novel = r.images().stream().filter(i -> i.candidate().imageUrl().contains("qidian")).findFirst().orElseThrow();
        RankedImage video = r.images().stream().filter(i -> i.candidate().imageUrl().contains("ytimg")).findFirst().orElseThrow();
        RankedImage news = r.images().stream().filter(i -> i.candidate().imageUrl().contains("udn")).findFirst().orElseThrow();
        assertEquals(tw.edu.nccu.memedetective.ranking.SitePolicy.NOVEL_PENALTY, novel.noisePenalty(), 1e-6);
        assertEquals(tw.edu.nccu.memedetective.ranking.SitePolicy.VIDEO_PENALTY, video.noisePenalty(), 1e-6);
        assertEquals(tw.edu.nccu.memedetective.ranking.SitePolicy.NEWS_PENALTY, news.noisePenalty(), 1e-6);
    }

    @Test
    void trackingPixelsArePenalizedAsNoise() {
        String q = "this is fine dog fire";
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://sb.scorecardresearch.com/p?c1=2&c2=17519299", "https://www.inverse.com/article/1", "This is Fine dog on fire", "This is Fine dog fire", q),
                onPage(2, "https://www.facebook.com/tr?id=1&ev=PageView", "https://www.inverse.com/article/1", "This is Fine dog on fire", "This is Fine dog fire", q),
                top(3, "https://i.kym-cdn.com/photos/images/original/000/001/this-is-fine.jpg", "this is fine dog fire meme", q),
                onPage(4, "https://cdn.example.test/p/this-is-fine.png", "https://example.test/post", "This is Fine dog", "This is Fine dog fire", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 4, 3, 1, 0), 1, 1);

        List<RankedImage> noise = r.images().stream().filter(RankedImage::isNoise).toList();
        assertEquals(2, noise.size());
        assertTrue(noise.stream().allMatch(i -> i.noiseReason().contains("追蹤像素")));
        assertTrue(r.images().stream().filter(i -> i.candidate().imageUrl().contains("/p/this-is-fine")).noneMatch(RankedImage::isNoise));
        assertTrue(r.images().indexOf(noise.get(0)) >= 2);
    }

    @Test
    void expiredInstagramCdnUrlsArePenalizedAsNoise() {
        String q = "this is fine dog fire";
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://scontent.cdninstagram.com/v/t51.2885-15/1_n.jpg?stp=dst-jpg&oh=00_AY&oe=68D79D21", "https://www.instagram.com/popular/this-is-fine", "This is Fine dog fire", "This is Fine dog fire", q),
                onPage(2, "https://scontent.cdninstagram.com/v/t51.2885-15/2_n.jpg?stp=dst-jpg&oh=00_AY&oe=FFFFFFFF", "https://www.instagram.com/popular/this-is-fine", "This is Fine dog fire", "This is Fine dog fire", q),
                top(3, "https://i.kym-cdn.com/photos/images/original/000/001/this-is-fine.jpg", "this is fine dog fire meme", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 3, 2, 1, 0), 1, 1);

        RankedImage expired = r.images().stream().filter(i -> i.candidate().imageUrl().contains("oe=68D79D21")).findFirst().orElseThrow();
        RankedImage valid = r.images().stream().filter(i -> i.candidate().imageUrl().contains("oe=FFFFFFFF")).findFirst().orElseThrow();
        assertTrue(expired.isNoise());
        assertTrue(expired.noiseReason().contains("過期"));
        assertTrue(!valid.isNoise());
    }

    @Test
    void nameMeaningEncyclopediaMovieDbAndSiteChromeArePenalized() {
        String q = "郁方";
        List<ImageCandidate> cs = List.of(
                onPage(1, "https://www.mzi8.com/rundata/mzi8/772/fa74369b", "https://mzi8.com/ceshi/mz_1.html", "郁方的含义- 郁方名字的寓意-名字吧", "郁方", q),
                onPage(2, "https://www.newton.com.tw/img/d/e8d/abc.jpg", "https://newton.com.tw/wiki/1", "郁方:演藝經歷,主要作品_中文百科全書", "郁方", q),
                onPage(3, "https://image.tmdb.org/t/p/w500/7fX.jpg", "https://www.themoviedb.org/person/1637223", "郁方 — The Movie Database (TMDB)", "郁方", q),
                onPage(4, "https://www.mirrordaily.news/images-next/default-image.png", "https://example.test/tag/1", "郁方 - 鏡報", "郁方", q),
                onPage(5, "https://static.example.test/web/layout/img/index.jpg", "https://example.test/tag/2", "郁方相關新聞", "郁方", q),
                top(6, "https://memeprod.ap-south-1.linodeobjects.com/user-meme/777.jpg", "郁方 梗圖", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 6, 5, 1, 0), 1, 1);

        assertEquals("https://memeprod.ap-south-1.linodeobjects.com/user-meme/777.jpg", r.images().get(0).candidate().imageUrl());
        assertEquals(5, r.images().stream().filter(RankedImage::isNoise).count());
    }

    @Test
    void localLibraryCandidatesAreFusedByRrfAndScoredWithTheSameFormula() {
        String q = "郁方";
        ImageSearchResult web = new ImageSearchResult(q, List.of(
                top(1, "https://example.test/a.jpg", "郁方 出席活動", q),
                onPage(2, "https://www.mzi8.com/rundata/1.png", "https://mzi8.com/ceshi/mz_1.html", "郁方名字的寓意", "郁方", q),
                top(3, "https://example.test/b.jpg", "", q)), 3, 1, 2, 0);
        ImageCandidate local = new ImageCandidate("/local-memes/%E9%83%81%E6%96%B9.png", "", "", "郁方 上課 舉手 梗圖",
                1, 0, q, ImageCandidate.Origin.LOCAL_LIBRARY, "本機梗圖庫");

        ImageSearchResult fused = ImageRanker.fuseLocal(q, web, List.of(local));
        assertEquals(4, fused.candidates().size());
        assertEquals(ImageCandidate.Origin.LOCAL_LIBRARY, fused.candidates().get(0).origin());
        assertEquals(1, fused.candidates().get(0).apiRank());
        assertEquals("https://example.test/a.jpg", fused.candidates().get(1).imageUrl());
        assertEquals(2, fused.candidates().get(1).apiRank());

        // 整合 main 後的 Domain-Aware 公式（K 用完整分母 9、多了首名錨點 S）不保證本機圖排第 1，這裡只驗證它用同一套公式計分
        RankedImage r = new ImageRanker(failingPages()).rank(fused, 1, 1).images().stream()
                .filter(i -> i.candidate().origin() == ImageCandidate.Origin.LOCAL_LIBRARY).findFirst().orElseThrow();
        assertEquals(1.0, r.v(), 1e-9);
        assertTrue(r.hasMemeBoost());
        double expected = (r.p() + r.k() + r.v() + r.memeBoost() + r.anchorBoost()) * r.noisePenalty() * r.diversityDecay();
        assertEquals(expected, r.finalScore(), 1e-9);
        assertTrue(r.evidence().stream().filter(e -> !e.present()).allMatch(e -> e.missingReason().contains("本機圖片")));
        assertEquals(web, ImageRanker.fuseLocal(q, web, List.of()));
    }

    @Test
    void cjkParticleStemVariantMatchesMemeWithoutParticle() {
        List<QueryTerm> terms = QueryExpander.expand("發瘋啦 嚴厲斥責");
        QueryTerm first = terms.get(0);
        assertEquals("發瘋啦", first.term());
        assertTrue(first.variants().contains("發瘋"), "「發瘋啦」應自動產生去語氣詞變體「發瘋」");
        assertEquals(QueryExpander.EXPANSION_WEIGHT, ImageRanker.matchLevel("超負荷 發瘋 嚴厲斥責 梗圖", first), 1e-6);
    }

    @Test
    void genreTermHasLowerWeightAndUnrelatedMemeGetsNoBoost() {
        String q = "國立政治大學 梗圖";
        List<QueryTerm> terms = QueryExpander.expand(q);
        assertEquals(1.0, terms.get(0).baseWeight(), 1e-6);
        assertEquals(QueryExpander.GENRE_WEIGHT, terms.get(1).baseWeight(), 1e-6);
        assertTrue(terms.get(0).variants().contains("政大"));

        List<ImageCandidate> cs = List.of(
                top(1, "https://memeprod.ap-south-1.linodeobjects.com/user-meme/unrelated.jpg", "A hilarious random meme template", q),
                top(2, "https://memeprod.ap-south-1.linodeobjects.com/user-meme/nccu.jpg", "政大下雨 梗圖", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(new ImageSearchResult(q, cs, 2, 0, 2, 0), 1, 1);

        RankedImage first = r.images().get(0);
        RankedImage second = r.images().get(1);
        assertEquals("https://memeprod.ap-south-1.linodeobjects.com/user-meme/nccu.jpg", first.candidate().imageUrl());
        assertTrue(first.hasMemeBoost(), "命中主題詞的梗圖應獲得 M 加分");
        assertFalse(second.hasMemeBoost(), "完全未命中主題詞的無關梗圖不應獲得 M 加分");
    }

    @Test
    void unverifiedPageTitleCannotInflateKOrOvertakeTopLevelTarget() {
        String q = "doge meme";
        List<ImageCandidate> cs = List.of(
                top(1, "https://upload.wikimedia.org/wikipedia/en/5/5f/Original_Doge_meme.jpg", "Original doge meme", q),
                onPage(15, "https://assets.example.test/files/123456.jpg", "https://blog.example.test/post/1",
                        "Doge Meme Origin Collection", "doge meme collection", q),
                onPage(20, "http://b.scorecardresearch.com/p?c1=2&c2=12345", "https://knowyourmeme.com/memes/doge",
                        "Doge Meme", "", q));
        ImageRanking r = new ImageRanker(failingPages()).rank(
                new ImageSearchResult(q, cs, 3, 2, 1, 0), ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU);

        // API #1 無來源頁原圖必須守住第 1 名，不被後排未驗證網頁標題反超
        assertEquals(1, r.images().get(0).baseRank());

        // 來源頁抓不到時，頁面層級 TITLE 採完整分母 9 並折半（<= 1.5 / 9），絕不膨脹為 1.0
        RankedImage unverified = r.images().stream().filter(i -> i.baseRank() == 15).findFirst().orElseThrow();
        assertTrue(unverified.k() <= (3.0 * ImageRanker.UNVERIFIED_TITLE_FACTOR) / EvidenceField.kWeightSum() + 1e-9,
                "未驗證標題 K 不應超過 1.5/9，實際=" + unverified.k());

        // 未在來源頁 DOM 找到的第三方追蹤像素，不得憑來源頁網址或標題拿到 M 加分
        RankedImage tracker = r.images().stream().filter(i -> i.baseRank() == 20).findFirst().orElseThrow();
        assertFalse(tracker.hasMemeBoost(), "未於 DOM 驗證的追蹤像素不得繼承來源頁梗圖加分：" + tracker.memeReason());
    }

    @Test
    void duplicateDescriptionMatchingWebpageFieldIsNotDoubleCountedInV() {
        String q = "黑人問號 梗圖";
        HtmlHandler h = mock(HtmlHandler.class);
        when(h.fetch("https://news.example.test/article/1")).thenReturn(new FetchedPage(
                "https://news.example.test/article/1", "https://news.example.test/article/1",
                FetchStatus.OK, 200, "黑人問號 梗圖爆紅", "", "", List.of(), List.of(
                        new ImageContext("https://news.example.test/assets/400S.jpg",
                                "黑人問號 梗圖主角尼克楊", "", "", "黑人問號 梗圖主角尼克楊", 400, 400))));
        List<ImageCandidate> cs = List.of(
                top(1, "https://media.nownews.com/nn_media/thumbnail/2023/10/1697610780985.webp", "", q),
                onPage(8, "https://news.example.test/assets/400S.jpg", "https://news.example.test/article/1",
                        "黑人問號 梗圖爆紅", "黑人問號 梗圖主角尼克楊", q));
        ImageRanking r = new ImageRanker(h).rank(
                new ImageSearchResult(q, cs, 2, 1, 1, 0), ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU);

        // API #1 無來源頁且無描述原圖守住第 1 名，不被「DESCRIPTION 直接複製 ALT」的後排新聞佔位圖反超
        assertEquals(1, r.images().get(0).baseRank());
        RankedImage dup = r.images().stream().filter(i -> i.baseRank() == 8).findFirst().orElseThrow();
        assertEquals(0.0, dup.v(), 1e-9, "與網頁 alt 完全相同的 DESCRIPTION 不應重複計入 V");
        Evidence desc = dup.evidence().stream().filter(e -> e.field() == EvidenceField.DESCRIPTION).findFirst().orElseThrow();
        assertFalse(desc.present());
        assertTrue(desc.missingReason().contains("重複"), desc.missingReason());
    }

    @Test
    void queryWordInUrlAndTopLevelNewsCdnAreNotFalselyPenalized() {
        String q = "two buttons meme";
        ImageCandidate twoButtons = top(1, "https://cdn-useast1.kapwing.com/static/templates/two-buttons-meme-template-full.webp",
                "two buttons sweating meme", q);
        assertEquals(1.0, ImageRanker.noisePenalty(twoButtons, java.util.Map.of(), null, true, q).factor(), 1e-9,
                "查詢詞包含 button 時，不應把 two-buttons-meme 誤判為介面按鈕圖示");

        ImageCandidate topNewsCdn = top(1, "https://media.nownews.com/nn_media/thumbnail/2023/10/1697610780985.webp",
                "confused man with question marks", "黑人問號 梗圖");
        assertEquals(1.0, ImageRanker.noisePenalty(topNewsCdn, java.util.Map.of(), null, true, "黑人問號 梗圖").factor(), 1e-9,
                "無來源頁的頂層圖片不應僅因託管於新聞 CDN 就被降權");
    }

    @Test
    void camelCaseFilenamesAreSplitWithoutAdmittingRandomCdnIds() {
        assertEquals("Woman Yelling At A Cat meme",
                ImageRanker.filenameText("https://upload.wikimedia.org/wikipedia/en/1/1f/WomanYellingAtACat_meme.jpg"));
        assertEquals("Success Kid",
                ImageRanker.filenameText("https://upload.wikimedia.org/wikipedia/en/f/ff/SuccessKid.jpg"));
        assertEquals("drake hotline bling meme template full",
                ImageRanker.filenameText("https://cdn-useast1.kapwing.com/static/templates/drake-hotline-bling-meme-template-XhUViWiPzALbbZs2-full.jpg"));
    }

    @Test
    void tradAndSimpChineseFoldMatchesCrossScriptMemeDescriptions() {
        List<QueryTerm> tradTerms = QueryExpander.expand("熊貓頭 崩潰");
        assertEquals(QueryExpander.EXPANSION_WEIGHT, ImageRanker.matchLevel("熊猫头 崩溃 表情包", tradTerms.get(0)), 1e-6);
        assertEquals(QueryExpander.EXPANSION_WEIGHT, ImageRanker.matchLevel("熊猫头 崩溃 表情包", tradTerms.get(1)), 1e-6);

        List<QueryTerm> simpTerms = QueryExpander.expand("清明上河图");
        assertEquals(QueryExpander.EXPANSION_WEIGHT, ImageRanker.matchLevel("清明上河圖 梗圖", simpTerms.get(0)), 1e-6);
    }

    @Test
    void top1AnchorSimilarityBoostsSiblingMemeWithoutOvertakingTop1OrBoostingNoise() {
        String q = "清明上河圖";
        List<ImageCandidate> cs = List.of(
                // #1 錨點圖：清明上河圖古畫梗圖
                top(1, "https://cdn.test/anchor.jpg",
                        "Ancient Chinese painting Qingming scroll depicted as a funny man in traditional robe meme", q),
                // #2 與 #1 主題無關的漫威圖（原始順位高於 #4，但與 #1 相似度極低）
                top(2, "https://cdn.test/marvel.jpg",
                        "Captain America and Marvel superheroes standing in a modern city", q),
                // #3 硬性雜訊 logo（就算描述和 #1 一模一樣也不得拿到 S 加分）
                top(3, "https://cdn.test/site_logo.png",
                        "Ancient Chinese painting Qingming scroll depicted as a funny man in traditional robe meme", q),
                // #4 同風格古畫迷因（原始順位較後，但與 #1 高度相似 → 應拿到 S 加分並超車 #2，但絕不反超 #1）
                top(4, "https://cdn.test/sibling.jpg",
                        "Ancient Chinese painting Qingming scroll showing a man in traditional robe sitting", q));

        ImageRanking r = new ImageRanker(failingPages()).rank(
                new ImageSearchResult(q, cs, 4, 0, 4, 0), ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU);

        // #1 固定維持首位，自己不加減 S
        RankedImage first = r.images().get(0);
        assertEquals("https://cdn.test/anchor.jpg", first.candidate().imageUrl());
        assertFalse(first.hasAnchorAdjustment());

        // 同風格古畫圖拿到首名相似度加分，從 #4 升到 #2 超車無關漫威圖，且嚴格低於 #1
        RankedImage second = r.images().get(1);
        assertEquals("https://cdn.test/sibling.jpg", second.candidate().imageUrl());
        assertTrue(second.hasAnchorBoost(), "與 #1 高度相似的非雜訊圖應獲得 S 加分");
        assertTrue(second.anchorSimilarity() > 0.5, "sim=" + second.anchorSimilarity());
        assertTrue(second.finalScore() < first.finalScore(), "相似度加分絕不可反超第 1 名");

        // 與 #1 顯著不符的漫威圖應獲得負向 S 扣分，且扣分後保持大於 0（不歸零）
        RankedImage marvel = r.images().stream().filter(i -> i.candidate().imageUrl().contains("marvel")).findFirst().orElseThrow();
        assertTrue(marvel.hasAnchorPenalty(), "與 #1 明顯不符的候選應受到 S 扣分，實際 S=" + marvel.anchorBoost());
        assertTrue(marvel.anchorBoost() < -0.18, "不符首名應有顯著扣分，實際 S=" + marvel.anchorBoost());
        assertTrue(marvel.finalScore() > 0.0, "溫和比例扣分不應把正常候選直接扣成 0");

        // 雜訊 logo 絕不給 S 加減分
        RankedImage logo = r.images().stream().filter(i -> i.candidate().imageUrl().contains("site_logo")).findFirst().orElseThrow();
        assertTrue(logo.isNoise());
        assertFalse(logo.hasAnchorAdjustment());

        // 公式左右完全相等（含正加分與負扣分）
        for (RankedImage img : r.images()) {
            double expected = (img.p() + r.lambda() * img.k() + r.mu() * img.v() + img.memeBoost() + img.anchorBoost())
                    * img.noisePenalty() * img.diversityDecay();
            assertEquals(expected, img.finalScore(), 1e-9);
        }
    }

    @Test
    void top1AnchorPenaltyDoesNotPenalizeMissingTextAndDiscountsUnverifiedTitle() {
        String q = "cat meme";
        List<ImageCandidate> cs = List.of(
                top(1, "https://cdn.test/cat-anchor.jpg", "A white cat looking shocked with wide eyes meme", q),
                top(2, "https://cdn.test/1704459837506.jpg", "", q),
                onPage(3, "https://cdn.test/999888777.png", "https://forum.test/cat-meme", "White cat looking shocked meme", "", q),
                top(4, "https://cdn.test/unrelated-car.jpg", "A red sports car driving on a highway at sunset", q));

        ImageRanking r = new ImageRanker(failingPages()).rank(
                new ImageSearchResult(q, cs, 4, 1, 3, 0), ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU);

        // 完全無文字證據（Missing）的候選不應被盲目扣分
        RankedImage missingText = r.images().stream().filter(i -> i.candidate().imageUrl().contains("1704459837506")).findFirst().orElseThrow();
        assertFalse(missingText.hasAnchorAdjustment(), "Missing 文字證據不應加減 S");

        // 完全不相關的跑車圖應被溫和扣分且不會歸零，掉到無文字圖之後
        RankedImage car = r.images().stream().filter(i -> i.candidate().imageUrl().contains("unrelated-car")).findFirst().orElseThrow();
        assertTrue(car.hasAnchorPenalty(), "完全不符首名的跑車圖應扣分");
        assertTrue(car.anchorBoost() <= -0.12, "跑車圖應有明確扣分，實際=" + car.anchorBoost());
        assertTrue(car.finalScore() > 0.0, "扣分後不應歸零");
        assertTrue(car.newRank() > missingText.newRank(), "不符首名的跑車圖應被壓低");

        // 僅靠未驗證網頁標題的附圖，相似度應打折（不會拿到高加分）
        RankedImage titleOnly = r.images().stream().filter(i -> i.candidate().imageUrl().contains("999888777")).findFirst().orElseThrow();
        assertTrue(titleOnly.anchorSimilarity() <= 0.5, "未驗證標題相似度應折半，實際=" + titleOnly.anchorSimilarity());
    }

    @Test
    void crossScriptChineseMemesAreNotPenalizedByEnglishTop1AndShortFilenameIsNotInflated() {
        String q = "蜘蛛人";
        List<ImageCandidate> cs = List.of(
                // #1 英文 Tavily 描述（QueryExpander 無「蜘蛛人」翻譯，anchorConcepts 為空）
                top(1, "https://cdn.test/spiderman-garage.jpg",
                        "Six Spider-Man figures stand in a circle in a garage pointing at each other in a humorous meme", q),
                // #2 只有 2 字英文檔名的維基百科普通照片（不應因短檔名膨脹成 40%+ 相似度而拿高加分）
                onPage(5, "https://upload.wikimedia.org/Spider-Man.jpg", "https://wiki.test/spider", "蜘蛛人", "", q),
                // #3 真正中文蜘蛛人梗圖（跨語系不可與英文 #1 直接字面比對，絕不可被誤扣分）
                onPage(3, "https://memeprod.ap-south-1.linodeobjects.com/user-template/abc123456.png",
                        "https://memes.tw/wtf?template=9397", "20張超好笑【三蜘蛛人】梗圖！", "", q));

        ImageRanking r = new ImageRanker(failingPages()).rank(
                new ImageSearchResult(q, cs, 3, 2, 1, 0), ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU);

        RankedImage zhMeme = r.images().stream().filter(i -> i.candidate().imageUrl().contains("memeprod")).findFirst().orElseThrow();
        assertFalse(zhMeme.hasAnchorPenalty(), "中文梗圖面對英文 #1 絕不可被跨語系誤扣，實際 S=" + zhMeme.anchorBoost());

        RankedImage wikiShortName = r.images().stream().filter(i -> i.candidate().imageUrl().contains("Spider-Man.jpg")).findFirst().orElseThrow();
        assertFalse(wikiShortName.hasAnchorBoost(), "僅 2 字短檔名不應因餘弦膨脹獲得 +S 加分，sim=" + wikiShortName.anchorSimilarity());
        assertTrue(zhMeme.newRank() < wikiShortName.newRank(), "真正中文蜘蛛人梗圖應排在維基普通照片前面");
    }
}
