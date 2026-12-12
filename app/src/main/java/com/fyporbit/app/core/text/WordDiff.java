package com.fyporbit.app.core.text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Word-level difference between two revisions (longest common subsequence), so the committee sees
 * exactly what the group changed after a remark. Pure Java, unit tested.
 */
public final class WordDiff {

    public enum Kind { SAME, ADDED, REMOVED }

    public static final class Piece {
        public final String text;
        public final Kind kind;

        Piece(String text, Kind kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    /** Above this many words per side the diff falls back to "everything changed" (keeps it fast). */
    static final int MAX_WORDS = 1500;
    private static final Pattern TOKEN = Pattern.compile("\\S+|\\s+");

    private WordDiff() {
    }

    public static List<Piece> diff(String before, String after) {
        List<String> a = tokens(before);
        List<String> b = tokens(after);
        List<Piece> out = new ArrayList<>();
        if (a.size() > MAX_WORDS * 2 || b.size() > MAX_WORDS * 2) {
            if (!before.isEmpty()) out.add(new Piece(before, Kind.REMOVED));
            if (!after.isEmpty()) out.add(new Piece(after, Kind.ADDED));
            return out;
        }
        int n = a.size(), m = b.size();
        int[][] lcs = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                lcs[i][j] = a.get(i).equals(b.get(j)) ? lcs[i + 1][j + 1] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }
        int i = 0, j = 0;
        while (i < n && j < m) {
            if (a.get(i).equals(b.get(j))) {
                add(out, a.get(i), Kind.SAME);
                i++;
                j++;
            } else if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                add(out, a.get(i++), Kind.REMOVED);
            } else {
                add(out, b.get(j++), Kind.ADDED);
            }
        }
        while (i < n) add(out, a.get(i++), Kind.REMOVED);
        while (j < m) add(out, b.get(j++), Kind.ADDED);
        return joinSpaces(out);
    }

    /** "[+the] [+main]" reads better as "[+the main]": absorb a lone space between two pieces of one kind. */
    static List<Piece> joinSpaces(List<Piece> in) {
        List<Piece> out = new ArrayList<>();
        for (int k = 0; k < in.size(); k++) {
            Piece p = in.get(k);
            if (p.kind == Kind.SAME && p.text.trim().isEmpty() && !out.isEmpty() && k + 1 < in.size()) {
                Piece prev = out.get(out.size() - 1);
                Piece next = in.get(k + 1);
                if (prev.kind != Kind.SAME && prev.kind == next.kind) {
                    out.set(out.size() - 1, new Piece(prev.text + p.text + next.text, prev.kind));
                    k++;
                    continue;
                }
            }
            out.add(p);
        }
        return out;
    }

    /** Words added and removed (whitespace not counted). */
    public static int[] counts(List<Piece> pieces) {
        int added = 0, removed = 0;
        for (Piece p : pieces) {
            int words = p.text.trim().isEmpty() ? 0 : p.text.trim().split("\\s+").length;
            if (p.kind == Kind.ADDED) added += words;
            else if (p.kind == Kind.REMOVED) removed += words;
        }
        return new int[]{added, removed};
    }

    static List<String> tokens(String s) {
        if (s == null || s.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(s);
        while (m.find()) out.add(m.group());
        return out;
    }

    /** Joins neighbours of the same kind; a space between two changed words stays inside the change. */
    private static void add(List<Piece> out, String token, Kind kind) {
        if (!out.isEmpty()) {
            Piece last = out.get(out.size() - 1);
            if (last.kind == kind) {
                out.set(out.size() - 1, new Piece(last.text + token, kind));
                return;
            }
        }
        out.add(new Piece(token, kind));
    }
}
