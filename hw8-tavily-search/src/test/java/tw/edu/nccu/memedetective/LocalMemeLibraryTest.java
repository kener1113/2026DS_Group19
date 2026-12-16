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
}
