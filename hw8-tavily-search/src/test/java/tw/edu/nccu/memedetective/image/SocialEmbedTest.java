package tw.edu.nccu.memedetective.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SocialEmbedTest {

    @Test
    void convertsInstagramLookasideMediaIdToOfficialEmbed() {
        String url = "https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=3374967279878817457";
        SocialEmbed embed = SocialEmbed.resolve(url, "");
        assertNotNull(embed);
        assertEquals("Instagram", embed.platform());
        assertEquals("C7WStwVvkax", embed.shortcode());
        assertEquals("https://www.instagram.com/p/C7WStwVvkax/", embed.postUrl());
        assertEquals("https://www.instagram.com/p/C7WStwVvkax/embed/", embed.embedUrl());
    }

    @Test
    void convertsThreadsLookasideUrlToOfficialEmbed() {
        String url = "https://lookaside.fbsbx.com/lookaside/crawler/threads/DZrZJzoE5ax/0/image.jpg";
        SocialEmbed embed = SocialEmbed.resolve(url, "");
        assertNotNull(embed);
        assertEquals("Threads", embed.platform());
        assertEquals("DZrZJzoE5ax", embed.shortcode());
        assertEquals("https://www.threads.com/t/DZrZJzoE5ax", embed.postUrl());
        assertEquals("https://www.threads.com/t/DZrZJzoE5ax/embed", embed.embedUrl());
    }

    @Test
    void resolvesDirectCdnImageWhenSourcePageIsInstagramOrThreadsPost() {
        String cdn = "https://scontent.cdninstagram.com/v/t51.2885-15/12345_n.jpg";
        SocialEmbed ig = SocialEmbed.resolve(cdn, "https://www.instagram.com/reel/Dbfyin8wHeG/?igsh=abc");
        assertNotNull(ig);
        assertEquals("Instagram", ig.platform());
        assertEquals("https://www.instagram.com/reel/Dbfyin8wHeG/embed/", ig.embedUrl());

        SocialEmbed th = SocialEmbed.resolve(cdn, "https://www.threads.net/@meme_tw/post/DZrZJzoE5ax?hl=zh-tw");
        assertNotNull(th);
        assertEquals("Threads", th.platform());
        assertEquals("https://www.threads.com/@meme_tw/post/DZrZJzoE5ax/embed", th.embedUrl());
    }

    @Test
    void ignoresNormalNonMetaImagesAndInvalidMediaIds() {
        assertNull(SocialEmbed.resolve("https://i.imgflip.com/1bij.jpg", "https://imgflip.com/memetemplate/doge"));
        assertNull(SocialEmbed.resolve("https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=abc", ""));
        assertNull(SocialEmbed.resolve("https://lookaside.fbsbx.com/lookaside/crawler/media/?media_id=123456789", ""));
    }

    @Test
    void imageCandidateExposesEmbedHelpersWithoutChangingRankSemantics() {
        ImageCandidate c = new ImageCandidate(
                "https://lookaside.fbsbx.com/lookaside/crawler/threads/DZrZJzoE5ax/0/image.jpg",
                "", "", "A funny Threads meme", 1, 0, "meme", ImageCandidate.Origin.TOP_LEVEL);
        assertTrue(c.hasSocialEmbed());
        assertEquals("Threads", c.embedPlatform());
        assertEquals("https://www.threads.com/t/DZrZJzoE5ax/embed", c.embedUrl());
        assertEquals("https://www.threads.com/t/DZrZJzoE5ax", c.embedPostUrl());

        ImageCandidate normal = new ImageCandidate(
                "https://i.imgflip.com/1bij.jpg", "", "", "normal", 2, 0, "meme", ImageCandidate.Origin.TOP_LEVEL);
        assertFalse(normal.hasSocialEmbed());
        assertEquals("", normal.embedUrl());
    }
}
