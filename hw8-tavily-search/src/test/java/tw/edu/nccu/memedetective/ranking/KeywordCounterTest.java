package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KeywordCounterTest {
    @Test
    void englishCountsWholeWordsCaseInsensitive() {
        String text = "Cat? cat! A CAT. cats, category, bobcat, cat-like";
        // Cat、cat、CAT、cat-like 的 cat（連字號是邊界）= 4；cats / category / bobcat 不算
        assertEquals(4, KeywordCounter.count(text, "cat"));
    }

    @Test
    void englishPhraseIgnoresExtraWhitespace() {
        assertEquals(2, KeywordCounter.count("This  is\nfine. this is fine!", "this is fine"));
    }

    @Test
    void chineseUsesNonOverlappingSubstring() {
        assertEquals(4, KeywordCounter.count("蛤？蛤蛤 白貓說蛤", "蛤"));
        assertEquals(1, KeywordCounter.count("蛤？蛤蛤 白貓說蛤", "蛤蛤"));
        assertEquals(1, KeywordCounter.count("蛤？蛤蛤 白貓說蛤", "白貓"));
        assertEquals(1, KeywordCounter.count("哈哈哈", "哈哈"));
    }

    @Test
    void fullWidthIsNormalized() {
        assertEquals(2, KeywordCounter.count("ＭＥＭＥ meme", "meme"));
    }

    @Test
    void emptyInputsCountZero() {
        assertEquals(0, KeywordCounter.count("", "cat"));
        assertEquals(0, KeywordCounter.count("cat", " "));
    }
}
