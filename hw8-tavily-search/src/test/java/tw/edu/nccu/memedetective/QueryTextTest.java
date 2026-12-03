package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class QueryTextTest {
    @Test
    void cleansControlAndInvisibleOnlyInput() {
        assertEquals("", QueryText.clean(null));
        assertEquals("", QueryText.clean("\u0000"));
        assertEquals("", QueryText.clean("​​"));
        assertEquals("", QueryText.clean(" ﻿\t"));
        assertEquals("a b", QueryText.clean("a\u0000b"));
        assertEquals("👨‍👩‍👧", QueryText.clean(" 👨‍👩‍👧 "));   // emoji 內的 ZWJ 保留
        assertEquals("猫 ミーム", QueryText.clean("猫 ミーム\n"));
        assertEquals("Doge", QueryText.clean("Ｄｏｇｅ"));
        assertEquals(java.util.List.of("梗".repeat(30)), PageRankingController.keywordsFromQuery("梗".repeat(300)));
    }
}
