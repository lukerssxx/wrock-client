package wrock.ui.clickgui;

import java.util.Locale;

/**
 * Fuzzy matching for the ClickGUI search bar.
 *
 * <p>Every query character must appear in order (a subsequence, case-insensitive). The score
 * rewards consecutive runs, matches at the start of the text or of a CamelCase/word boundary,
 * and short texts, and penalizes gaps. "le" ranks "LightESP" above "HoleESP"; "esp" finds
 * "StorageESP".</p>
 */
public final class FuzzyMatcher {
    private FuzzyMatcher() {
    }

    /** @return a score &gt; 0 if {@code query} fuzzy-matches {@code text}, else 0. Empty query scores 1. */
    public static int score(String query, String text) {
        if (query.isEmpty()) {
            return 1;
        }
        String q = query.toLowerCase(Locale.ROOT).replace(" ", "");
        if (q.isEmpty()) {
            return 1;
        }
        String t = text.toLowerCase(Locale.ROOT);
        int score = 0;
        int ti = 0;
        int prevMatch = -2;
        for (int qi = 0; qi < q.length(); qi++) {
            char c = q.charAt(qi);
            int found = t.indexOf(c, ti);
            if (found < 0) {
                return 0;
            }
            score += 10;
            if (found == prevMatch + 1) {
                score += 15; // consecutive
            }
            if (found == 0) {
                score += 25; // start of text
            } else if (isBoundary(text, found)) {
                score += 18; // word / CamelCase start
            }
            if (prevMatch >= 0) {
                score -= Math.min(10, found - prevMatch - 1); // gap penalty
            }
            prevMatch = found;
            ti = found + 1;
        }
        score -= Math.min(15, text.length() - q.length()); // prefer shorter names
        return Math.max(1, score);
    }

    private static boolean isBoundary(String text, int i) {
        char prev = text.charAt(i - 1);
        char cur = text.charAt(i);
        return !Character.isLetterOrDigit(prev) || (Character.isUpperCase(cur) && Character.isLowerCase(prev));
    }
}
