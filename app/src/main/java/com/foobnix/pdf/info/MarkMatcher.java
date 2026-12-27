package com.foobnix.pdf.info;

import java.util.List;

/**
 * Finds the words of a mark on a page that has been laid out again.
 *
 * Under MuPDF a mark in a reflowable book has only its words to go by. Another font size cuts them
 * into other lines, hyphenates other words and can put half of them on the next page, so the words
 * are compared by their letters alone, a mark that runs over the end of a page is found on both
 * pages, and the letters that stood around it tell it from the same words elsewhere.
 *
 * No Android in here, so it is tested on the JVM.
 */
public final class MarkMatcher {

    /** How many letters on each side of a mark are kept with it. */
    public static final int CONTEXT = 48;

    /** Letters around a mark that have to agree, where the page has that many. */
    private static final int AGREE = 8;

    /**
     * How many letters in a row, a mark's own and those beside it, say that it is this place and
     * not one like it. Fewer are met with again somewhere in any book.
     */
    private static final int ENOUGH = 20;

    private MarkMatcher() {
    }

    /** A text's letters and digits, in lower case: all that survives another layout unchanged. */
    public static String letters(final String text) {
        final StringBuilder out = new StringBuilder();
        if (text != null) {
            for (int i = 0; i < text.length(); i++) {
                final char ch = text.charAt(i);
                if (Character.isLetterOrDigit(ch)) {
                    out.append(Character.toLowerCase(ch));
                }
            }
        }
        return out.toString();
    }

    /** The letters before and after a run of words, kept with the mark: {before, after}. */
    public static String[] context(final List<String> words, final int first, final int last) {
        final StringBuilder before = new StringBuilder();
        for (int i = first - 1; i >= 0 && before.length() < CONTEXT; i--) {
            before.insert(0, letters(words.get(i)));
        }
        final StringBuilder after = new StringBuilder();
        for (int i = last + 1; i < words.size() && after.length() < CONTEXT; i++) {
            after.append(letters(words.get(i)));
        }
        return new String[]{
                before.substring(Math.max(0, before.length() - CONTEXT)),
                after.substring(0, Math.min(CONTEXT, after.length()))};
    }

    /**
     * @param words the page's words, in reading order
     * @return the first and last of them the mark is on, or null when it is not on this page
     */
    public static int[] find(final List<String> words, final String mark, final String before, final String after) {
        final String wanted = letters(mark);
        if (wanted.isEmpty() || words.isEmpty()) {
            return null;
        }
        final StringBuilder all = new StringBuilder();
        final int[] starts = new int[words.size()];
        for (int i = 0; i < words.size(); i++) {
            starts[i] = all.length();
            all.append(letters(words.get(i)));
        }
        final String page = all.toString();
        if (page.isEmpty()) {
            return null;
        }
        final String pre = before == null ? "" : before;
        final String post = after == null ? "" : after;

        // All of it on this page: the place whose surroundings are the most like the mark's own
        int best = -1;
        int bestScore = -1;
        for (int at = page.indexOf(wanted); at >= 0; at = page.indexOf(wanted, at + 1)) {
            final int end = at + wanted.length();
            final int left = sameBefore(page, at, pre);
            final int right = sameAfter(page, end, post);
            final int leftRoom = Math.min(AGREE, Math.min(at, pre.length()));
            final int rightRoom = Math.min(AGREE, Math.min(page.length() - end, post.length()));
            // One side is enough, if it says enough: a footnote number or a word read
            // differently can spoil the other. For a short mark, or at the edge of a page, both
            // sides have to agree.
            final boolean agrees = wanted.length() + Math.max(left, right) >= ENOUGH && Math.max(left, right) >= AGREE
                    || left >= leftRoom && right >= rightRoom;
            if (agrees && left + right > bestScore) {
                best = at;
                bestScore = left + right;
            }
        }
        if (best >= 0) {
            return range(starts, page.length(), best, best + wanted.length());
        }

        // Its beginning at the foot of the page
        for (int n = Math.min(wanted.length() - 1, page.length()); n > 0; n--) {
            final int at = page.length() - n;
            if (page.regionMatches(at, wanted, 0, n)) {
                final int room = Math.min(AGREE, Math.min(at, pre.length()));
                final int same = sameBefore(page, at, pre);
                if (same >= room && n + same >= ENOUGH) {
                    return range(starts, page.length(), at, page.length());
                }
            }
        }
        // Its end at the top
        for (int n = Math.min(wanted.length() - 1, page.length()); n > 0; n--) {
            if (page.regionMatches(0, wanted, wanted.length() - n, n)) {
                final int room = Math.min(AGREE, Math.min(page.length() - n, post.length()));
                final int same = sameAfter(page, n, post);
                if (same >= room && n + same >= ENOUGH) {
                    return range(starts, page.length(), 0, n);
                }
            }
        }
        // Longer than the page
        if (page.length() >= ENOUGH && wanted.contains(page)) {
            return range(starts, page.length(), 0, page.length());
        }
        return null;
    }

    private static int sameBefore(final String page, final int at, final String pre) {
        int n = 0;
        while (n < at && n < pre.length() && page.charAt(at - 1 - n) == pre.charAt(pre.length() - 1 - n)) {
            n++;
        }
        return n;
    }

    private static int sameAfter(final String page, final int end, final String post) {
        int n = 0;
        while (end + n < page.length() && n < post.length() && page.charAt(end + n) == post.charAt(n)) {
            n++;
        }
        return n;
    }

    /** The words the letters from one place up to another belong to. */
    private static int[] range(final int[] starts, final int length, final int from, final int to) {
        int first = -1;
        int last = -1;
        for (int i = 0; i < starts.length; i++) {
            final int end = i + 1 < starts.length ? starts[i + 1] : length;
            if (end > from && starts[i] < to && end > starts[i]) {
                if (first < 0) {
                    first = i;
                }
                last = i;
            }
        }
        return first < 0 ? null : new int[]{first, last};
    }
}
