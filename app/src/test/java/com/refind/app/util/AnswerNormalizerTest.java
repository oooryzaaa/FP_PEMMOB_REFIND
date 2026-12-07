package com.refind.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AnswerNormalizerTest {

    @Test
    public void trimsAndLowercases() {
        assertEquals("stiker kucing", AnswerNormalizer.normalize("  Stiker KUCING \n"));
    }

    @Test
    public void nullBecomesEmpty() {
        assertEquals("", AnswerNormalizer.normalize(null));
    }

    @Test
    public void usesRootLocale() {
        // Turkish locale would turn "I" into dotless "ı"; rules lower() does not.
        assertEquals("id", AnswerNormalizer.normalize("ID"));
    }
}
