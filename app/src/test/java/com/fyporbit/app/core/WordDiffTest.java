package com.fyporbit.app.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import com.fyporbit.app.core.text.WordDiff;

import org.junit.Test;

import java.util.List;

/** What the committee sees between revision 1 and 2. */
public class WordDiffTest {

    private static String render(List<WordDiff.Piece> ps) {
        StringBuilder b = new StringBuilder();
        for (WordDiff.Piece p : ps) {
            if (p.kind == WordDiff.Kind.ADDED) b.append("[+").append(p.text).append("]");
            else if (p.kind == WordDiff.Kind.REMOVED) b.append("[-").append(p.text).append("]");
            else b.append(p.text);
        }
        return b.toString();
    }

    @Test
    public void marksAddedAndRemovedWords() {
        List<WordDiff.Piece> d = WordDiff.diff("Indoor navigation for every campus block",
                "Indoor navigation for the main campus block with QR");
        assertEquals("Indoor navigation for [-every][+the main ]campus block[+ with QR]", render(d));
        assertArrayEquals(new int[]{4, 1}, WordDiff.counts(d));
    }

    @Test
    public void identicalAndEmptyTexts() {
        assertEquals("same text", render(WordDiff.diff("same text", "same text")));
        assertEquals("[+new]", render(WordDiff.diff("", "new")));
        assertArrayEquals(new int[]{0, 0}, WordDiff.counts(WordDiff.diff("a b", "a b")));
    }
}
