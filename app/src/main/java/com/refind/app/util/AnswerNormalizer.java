package com.refind.app.util;

import java.util.Locale;

/**
 * Normalizes verification answers the same way on both sides (finder's stored answer and the
 * claimant's attempt) so Firestore rules can compare them with a plain equality check.
 */
public final class AnswerNormalizer {

    private AnswerNormalizer() {
    }

    public static String normalize(String answer) {
        if (answer == null) {
            return "";
        }
        return answer.trim().toLowerCase(Locale.ROOT);
    }
}
