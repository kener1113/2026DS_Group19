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
    void convertsFacebookLookasideMediaIdToOfficialEmbed() {
        String url = "https://lookaside.fbsbx.com/lookaside/crawler/media/?media_id=10161452839471234";
        SocialEmbed embed = SocialEmbed.resolve(url, "");
        assertNotNull(embed);
        assertEquals("Facebook", embed.platform());
        assertEquals("10161452839471234", embed.shortcode());
        assertEquals("https://www.facebook.com/photo/?fbid=10161452839471234", embed.postUrl());
        assertEquals(
                "https://www.facebook.com/plugins/post.php?href=https%3A%2F%2Fwww.facebook.com%2Fphoto%2F%3Ffbid%3D10161452839471234&show_text=false&width=350",
                embed.embedUrl());
    }

    @Test
    void resolvesFacebookPostPhotoPermalinkAndVideoUrls() {
        String cdn = "https://scontent-tpe1-1.xx.fbcdn.net/v/t39.30808-6/12345_n.jpg?_nc_cat=100";

        SocialEmbed post = SocialEmbed.resolve(cdn,
                "https://www.facebook.com/doctordots/posts/origin-of-the-famous-woman-yelling-at-a-cat-meme/1726264045849391?__cft__[0]=abc");
        assertNotNull(post);
        assertEquals("Facebook", post.platform());
        assertEquals("1726264045849391", post.shortcode());
        assertEquals("https://www.facebook.com/doctordots/posts/origin-of-the-famous-woman-yelling-at-a-cat-meme/1726264045849391", post.postUrl());
        assertTrue(post.embedUrl().startsWith("https://www.facebook.com/plugins/post.php?href="));

        SocialEmbed photo = SocialEmbed.resolve(cdn,
                "https://m.facebook.com/photo.php?fbid=1234567890123&set=a.555666&locale=zh_TW");
        assertNotNull(photo);
        assertEquals("Facebook", photo.platform());
        assertEquals("https://www.facebook.com/photo/?fbid=1234567890123&set=a.555666", photo.postUrl());
        assertTrue(photo.embedUrl().startsWith("https://www.facebook.com/plugins/post.php?href="));

        SocialEmbed permalink = SocialEmbed.resolve(cdn,
                "https://m.facebook.com/story.php?story_fbid=pfbid02AbCdEf123456&id=1000123456789");
        assertNotNull(permalink);
        assertEquals("Facebook", permalink.platform());
        assertEquals("https://www.facebook.com/permalink.php?story_fbid=pfbid02AbCdEf123456&id=1000123456789", permalink.postUrl());

        SocialEmbed groupPost = SocialEmbed.resolve(cdn,
                "https://www.facebook.com/groups/memetw/posts/9876543210123/");
        assertNotNull(groupPost);
        assertEquals("Facebook", groupPost.platform());
        assertEquals("https://www.facebook.com/groups/memetw/posts/9876543210123", groupPost.postUrl());

        SocialEmbed video = SocialEmbed.resolve(cdn,
                "https://www.facebook.com/ETtodayBOBA/videos/doge-meme/428158391714598/");
        assertNotNull(video);
        assertEquals("Facebook", video.platform());
        assertEquals("428158391714598", video.shortcode());
        assertTrue(video.embedUrl().startsWith("https://www.facebook.com/plugins/video.php?href="));
    }

    @Test
    void ignoresNormalNonMetaImagesAndInvalidMediaIds() {
        assertNull(SocialEmbed.resolve("https://i.imgflip.com/1bij.jpg", "https://imgflip.com/memetemplate/doge"));
        assertNull(SocialEmbed.resolve("https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=abc", ""));
        assertNull(SocialEmbed.resolve("https://lookaside.fbsbx.com/lookaside/crawler/media/?media_id=abc", ""));
        assertNull(SocialEmbed.resolve("https://graph.facebook.com/1639114566146180/picture", "https://www.ettoday.net/news/123"));
        assertNull(SocialEmbed.resolve("https://scontent.xx.fbcdn.net/v/123_n.jpg", "https://www.facebook.com/memes.tw/"));
        assertNull(SocialEmbed.resolve("https://scontent.xx.fbcdn.net/v/123_n.jpg", "https://www.facebook.com/memes.tw/photos/all"));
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
