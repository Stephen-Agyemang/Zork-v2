package com.mygroup;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Callsign profanity check used before a score reaches the leaderboard.
 * Mirrors frontend/src/utils/profanity.js — keep the two word lists in sync.
 *
 * Words are split into two groups so real names aren't caught by accident:
 *  - STRONG words are blocked anywhere in the callsign, even with separators
 *    in between ("f.u.c.k", "xXfuckXx").
 *  - SHORT words are only blocked as a whole word, because they hide inside
 *    ordinary names (Cassie, Bass, Hancock, Dickens, Ashton). A callsign is
 *    split into words at separators, digits, and camelCase, so "ass_dpu",
 *    "dick123" and "BigDick" are still blocked.
 */
public final class ProfanityFilter {

    private static final List<String> STRONG = List.of(
        "fuck", "f*ck", "fvck", "shit", "sh*t", "bitch", "b*tch", "cunt", "c*nt",
        "pussy", "p*ssy", "nigger", "nigga", "n*gger", "n*gga", "faggot", "f*ggot",
        "bastard", "whore", "wh*re", "slut", "sl*t", "retard", "twat", "wanker",
        "bollocks", "asshole", "dickhead"
    );

    private static final Set<String> SHORT = Set.of(
        "fuk", "sht", "ass", "arse", "dick", "d*ck", "cock", "c*ck", "fag", "piss", "prick"
    );

    private ProfanityFilter() {}

    public static boolean containsProfanity(String text) {
        if (text == null || text.isBlank()) return false;

        String squashed = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9*]", "");
        for (String word : STRONG) {
            if (squashed.contains(word)) return true;
        }

        String spaced = text
                .replaceAll("([a-z])([A-Z])", "$1 $2")         // camelCase -> camel Case
                .replaceAll("([A-Za-z])([0-9])", "$1 $2")      // dick123 -> dick 123
                .replaceAll("([0-9])([A-Za-z])", "$1 $2");     // 123dick -> 123 dick
        return Arrays.stream(spaced.toLowerCase(Locale.ROOT).split("[^a-z*]+"))
                .anyMatch(SHORT::contains);
    }
}
