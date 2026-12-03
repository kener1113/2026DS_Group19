package tw.edu.nccu.memedetective.ranking;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 簡化版 robots.txt 規則（RFC 9309 的子集）。
 *
 * <p>只讀取 {@code User-agent: *} 群組（或名稱含 memedetective 的群組，優先使用），
 * 支援 Allow / Disallow 前綴比對、{@code *} 萬用字元與結尾 {@code $}。
 * 多條規則同時符合時，取最長的規則；長度相同時 Allow 優先。
 */
public final class RobotsRules {
    private record Rule(boolean allow, String pattern) {}

    private final List<Rule> rules;

    private RobotsRules(List<Rule> rules) {
        this.rules = rules;
    }

    public static RobotsRules allowAll() {
        return new RobotsRules(List.of());
    }

    public static RobotsRules parse(String robotsTxt) {
        if (robotsTxt == null) return allowAll();
        List<Rule> star = new ArrayList<>();
        List<Rule> ours = new ArrayList<>();
        boolean inStar = false;
        boolean inOurs = false;
        boolean lastWasAgent = false;
        for (String raw : robotsTxt.split("\\R")) {
            int hash = raw.indexOf('#');
            String line = (hash >= 0 ? raw.substring(0, hash) : raw).strip();
            int colon = line.indexOf(':');
            if (colon <= 0) continue;
            String key = line.substring(0, colon).strip().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).strip();
            if (key.equals("user-agent")) {
                if (!lastWasAgent) {
                    inStar = false;
                    inOurs = false;
                }
                String agent = value.toLowerCase(Locale.ROOT);
                if (agent.equals("*")) inStar = true;
                if (agent.contains("memedetective")) inOurs = true;
                lastWasAgent = true;
                continue;
            }
            lastWasAgent = false;
            if (!key.equals("allow") && !key.equals("disallow")) continue;
            if (value.isEmpty()) continue; // 空的 Disallow 代表全部允許
            Rule r = new Rule(key.equals("allow"), value);
            if (inOurs) ours.add(r);
            if (inStar) star.add(r);
        }
        return new RobotsRules(ours.isEmpty() ? star : ours);
    }

    public boolean allows(URI uri) {
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
        Rule best = null;
        for (Rule r : rules) {
            if (!matches(r.pattern(), path)) continue;
            if (best == null || r.pattern().length() > best.pattern().length()
                    || (r.pattern().length() == best.pattern().length() && r.allow())) {
                best = r;
            }
        }
        return best == null || best.allow();
    }

    static boolean matches(String pattern, String path) {
        boolean anchored = pattern.endsWith("$");
        String p = anchored ? pattern.substring(0, pattern.length() - 1) : pattern;
        return match(p, path, anchored);
    }

    /** 迭代雙指標萬用字元比對（O(|p|·|s|)），避免多個 * 時遞迴回溯造成指數時間。 */
    private static boolean match(String p, String s, boolean anchored) {
        int pi = 0, si = 0, starPi = -1, starSi = 0;
        while (true) {
            if (pi == p.length()) {
                if (!anchored || si == s.length()) return true;
                if (starPi != -1 && starSi < s.length()) {
                    pi = starPi + 1;
                    si = ++starSi;
                    continue;
                }
                return false;
            }
            if (p.charAt(pi) == '*') {
                starPi = pi++;
                starSi = si;
            } else if (si < s.length() && p.charAt(pi) == s.charAt(si)) {
                pi++;
                si++;
            } else if (starPi != -1 && starSi < s.length()) {
                pi = starPi + 1;
                si = ++starSi;
            } else {
                return false;
            }
        }
    }
}
