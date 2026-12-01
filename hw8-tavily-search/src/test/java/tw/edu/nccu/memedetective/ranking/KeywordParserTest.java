package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class KeywordParserTest {
    @Test
    void parsesWeightsAndDefaults() {
        List<Keyword> ks = KeywordParser.parse("cat:2, woman：2、meme\n白貓");
        assertEquals(List.of(new Keyword("cat", 2), new Keyword("woman", 2), new Keyword("meme", 1), new Keyword("白貓", 1)), ks);
    }

    @Test
    void rejectsBadWeights() {
        assertThrows(IllegalArgumentException.class, () -> KeywordParser.parse("cat:abc"));
        assertThrows(IllegalArgumentException.class, () -> KeywordParser.parse("cat:0"));
        assertThrows(IllegalArgumentException.class, () -> KeywordParser.parse("cat:-1"));
    }

    @Test
    void duplicateKeepsLastWeight() {
        assertEquals(List.of(new Keyword("Cat", 3)), KeywordParser.parse("cat:2, Cat:3"));
    }
}
