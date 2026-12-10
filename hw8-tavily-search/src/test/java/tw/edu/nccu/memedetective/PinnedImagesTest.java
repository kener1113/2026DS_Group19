package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PinnedImagesTest {
    @TempDir
    Path dir;

    @Test
    void findsImagesWhoseFileNameEqualsTheQuery() throws Exception {
        Files.write(dir.resolve("郁方.png"), new byte[] {1});
        Files.write(dir.resolve("郁方_2.jpg"), new byte[] {1});
        Files.write(dir.resolve("郁方老師.png"), new byte[] {1});
        Files.write(dir.resolve("郁方.txt"), new byte[] {1});
        PinnedImages pinned = new PinnedImages(dir.toString());

        assertEquals(List.of("郁方.png", "郁方_2.jpg"), pinned.find(" 郁方 "));
        assertEquals(List.of(), pinned.find("郁"));
        assertEquals(List.of(), new PinnedImages(dir.resolve("missing").toString()).find("郁方"));
    }

    @Test
    void servesOnlyImagesInsideThePinnedFolder() throws Exception {
        Path inner = Files.createDirectory(dir.resolve("pinned"));
        Files.write(inner.resolve("a.png"), new byte[] {1});
        Files.write(dir.resolve("secret.png"), new byte[] {1});
        PinnedImages pinned = new PinnedImages(inner.toString());

        assertTrue(pinned.serve("a.png").getStatusCode().is2xxSuccessful());
        assertEquals(404, pinned.serve("../secret.png").getStatusCode().value());
        assertEquals(404, pinned.serve("missing.png").getStatusCode().value());
        assertEquals(404, pinned.serve("a.txt").getStatusCode().value());
    }
}
