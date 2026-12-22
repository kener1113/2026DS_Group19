package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tw.edu.nccu.memedetective.image.ImageCandidate;

class LocalMemeLibraryTest {
    @TempDir
    Path dir;

    @Test
    void matchesQueryTermsInFileNameOrDescription() throws Exception {
        Files.write(dir.resolve("郁方.png"), new byte[] {1});
        Files.writeString(dir.resolve("郁方.txt"), "郁方 上課 舉手 拿麥克風 梗圖\n");
        Files.write(dir.resolve("cat.jpg"), new byte[] {1});
        Files.writeString(dir.resolve("cat.txt"), "白貓 蛤 梗圖");
        Files.writeString(dir.resolve("notes.txt"), "郁方");
        LocalMemeLibrary library = new LocalMemeLibrary(dir.toString());

        List<ImageCandidate> hits = library.search(" 郁方  舉手 ");
        assertEquals(1, hits.size());
        ImageCandidate c = hits.get(0);
        assertEquals("/local-memes/%E9%83%81%E6%96%B9.png", c.imageUrl());
        assertEquals("郁方 上課 舉手 拿麥克風 梗圖", c.apiDescription());
        assertEquals(ImageCandidate.Origin.LOCAL_LIBRARY, c.origin());
        assertTrue(!c.hasSource());

        assertEquals(List.of("/local-memes/cat.jpg"), library.search("白貓").stream().map(ImageCandidate::imageUrl).toList());
        assertEquals(List.of(), library.search("郁方 白貓"));
        assertEquals(List.of(), new LocalMemeLibrary(dir.resolve("missing").toString()).search("郁方"));
    }

    @Test
    void removesBlockedImagesAndRenumbersTheRest() throws Exception {
        LocalMemeLibrary library = new LocalMemeLibrary(dir.toString());
        List<ImageCandidate> in = List.of(
                new ImageCandidate("https://megapx-assets.dcard.tw/images/DE062F81-x/1280.png", "", "", "", 1, 0, "q", ImageCandidate.Origin.TOP_LEVEL),
                new ImageCandidate("https://example.com/ok.png", "", "", "", 2, 0, "q", ImageCandidate.Origin.TOP_LEVEL));
        assertEquals(in, library.withoutBlocked(in));
        Files.writeString(dir.resolve("blocked.txt"), "# 註解\n\nmegapx-assets.dcard.tw/images/de062f81\n");
        List<ImageCandidate> out = library.withoutBlocked(in);
        assertEquals(1, out.size());
        assertEquals("https://example.com/ok.png", out.get(0).imageUrl());
        assertEquals(1, out.get(0).apiRank());
    }

    @Test
    void servesOnlyImagesInsideTheLibraryFolder() throws Exception {
        Path inner = Files.createDirectory(dir.resolve("local-memes"));
        Files.write(inner.resolve("a.png"), new byte[] {1});
        Files.write(dir.resolve("secret.png"), new byte[] {1});
        LocalMemeLibrary library = new LocalMemeLibrary(inner.toString());

        assertTrue(library.serve("a.png").getStatusCode().is2xxSuccessful());
        assertEquals(404, library.serve("../secret.png").getStatusCode().value());
        assertEquals(404, library.serve("missing.png").getStatusCode().value());
        assertEquals(404, library.serve("a.txt").getStatusCode().value());
    }

    @Test
    void relatedFileAddsAliasesAndCuratedRelatedSearches() throws Exception {
        Files.write(dir.resolve("郁方_永澤.jpg"), new byte[] {1});
        Files.writeString(dir.resolve("郁方_永澤.txt"), "郁方 永澤 髮型 對比 梗圖");
        Files.write(dir.resolve("cat.jpg"), new byte[] {1});
        Files.writeString(dir.resolve("related.txt"), "# 註解\n郁方, 郁小方、豪門媳婦郁方\n只有一個詞\n");
        LocalMemeLibrary library = new LocalMemeLibrary(dir.toString());

        assertEquals(List.of(List.of("郁方", "郁小方", "豪門媳婦郁方")), library.groups());
        // 別名：查暱稱也找得到同一組圖，描述後面附上別名讓 V 也能命中
        for (String q : List.of("郁小方", "豪門媳婦郁方", "郁方")) {
            List<ImageCandidate> hits = library.search(q);
            assertEquals(1, hits.size(), q);
            assertEquals("郁方 永澤 髮型 對比 梗圖 別名 郁小方 豪門媳婦郁方", hits.get(0).apiDescription());
        }
        assertEquals(List.of(), library.search("郁小方 白貓"));
        // 相關搜尋：同組的其他詞，不重複查詢本身
        assertEquals(List.of("郁小方", "豪門媳婦郁方"), library.relatedFor("郁方"));
        assertEquals(List.of("郁方", "豪門媳婦郁方"), library.relatedFor("郁小方"));
        assertEquals(List.of("郁方", "郁小方", "豪門媳婦郁方"), library.relatedFor("郁方 梗圖"));
        assertEquals(List.of(), library.relatedFor("this is fine"));
        assertEquals(List.of("郁小方", "豪門媳婦郁方"),
                RelatedTerms.curatedFor("郁方").stream().map(RelatedTerms.RelatedSearch::query).toList());
        assertEquals(List.of(), new LocalMemeLibrary(dir.resolve("missing").toString()).relatedFor("郁方"));
    }
}
