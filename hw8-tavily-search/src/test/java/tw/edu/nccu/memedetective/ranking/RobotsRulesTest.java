package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import org.junit.jupiter.api.Test;

class RobotsRulesTest {
    private static boolean allows(RobotsRules r, String path) {
        return r.allows(URI.create("https://example.com" + path));
    }

    @Test
    void starGroupPrefixAndLongestMatch() {
        RobotsRules r = RobotsRules.parse("""
                User-agent: Googlebot
                Disallow: /

                User-agent: *
                Disallow: /search
                Disallow: /private/
                Allow: /private/public
                Disallow: /*.json$
                """);
        assertTrue(allows(r, "/memes/this-is-fine"));
        assertFalse(allows(r, "/search?q=cat"));
        assertFalse(allows(r, "/private/x"));
        assertTrue(allows(r, "/private/public/page"));
        assertFalse(allows(r, "/api/data.json"));
        assertTrue(allows(r, "/api/data.json?x=1"));
    }

    @Test
    void ourGroupWinsAndSharedAgentLines() {
        RobotsRules r = RobotsRules.parse("""
                User-agent: *
                Disallow: /

                User-agent: foo
                User-agent: MemeDetective
                Disallow: /admin
                """);
        assertTrue(allows(r, "/memes"));
        assertFalse(allows(r, "/admin/x"));
    }

    @Test
    void missingOrEmptyAllowsAll() {
        assertTrue(allows(RobotsRules.parse(null), "/anything"));
        assertTrue(allows(RobotsRules.parse("User-agent: *\nDisallow:\n"), "/anything"));
    }

    @Test
    void manyWildcardsDoNotBacktrackExponentially() {
        RobotsRules r = RobotsRules.parse("User-agent: *\nDisallow: /*a*a*a*a*a*a*a*a*a*a*b$\n");
        assertTrue(allows(r, "/" + "a".repeat(60) + "c"));
        assertFalse(allows(r, "/" + "a".repeat(60) + "b"));
    }
}
