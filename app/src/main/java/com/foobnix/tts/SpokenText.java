package com.foobnix.tts;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which sentence TTS is reading, and the one it read before it, so a bookmark made from the
 * headset keeps the words themselves and not only the page.
 *
 * TTSEngine hands a page to the engine in parts, cut at every ".", ";", ":" and so on, and the
 * engine reports each part as it starts. A part is often less than a sentence, so the parts are
 * put together again up to where the sentence ends. With "read by sentences" off a part is a whole
 * paragraph, or the page: there the engine's word-by-word report, where it gives one, says which
 * sentence of it is being read.
 *
 * No Android in here, so it is tested on the JVM.
 */
public final class SpokenText {

    /** One place in what is read: the part, and where in it a sentence, or a piece of one, begins. */
    private static final class Piece {
        final int part;
        final int from;
        final String text;

        Piece(final int part, final int from, final String text) {
            this.part = part;
            this.from = from;
            this.text = text;
        }
    }

    private static final int MAX = 1200;

    private String book = "";
    private int page = -1;
    private List<Piece> pieces = new ArrayList<Piece>();
    private int part = -1;
    private int offset;
    /** The last sentence of the page before, for a bookmark made on the first one of this page. */
    private String carried = "";

    private static final SpokenText instance = new SpokenText();

    public static SpokenText get() {
        return instance;
    }

    SpokenText() {
    }

    /**
     * A page is about to be read.
     *
     * @param parts     the parts, numbered as they will be reported
     * @param first     the part reading starts from
     * @param sentences whether the parts were cut at the ends of sentences, abbreviations minded
     */
    public synchronized void prepare(final String book, final int page, final String[] parts,
                                     final int first, final boolean sentences) {
        final boolean next = this.book.equals(book) && page == this.page + 1;
        final boolean same = this.book.equals(book) && page == this.page;
        if (next) {
            final String[] now = lines();
            carried = now == null ? "" : now[1];
        } else if (!same) {
            carried = "";
        }
        this.book = book == null ? "" : book;
        this.page = page;
        final List<Piece> result = new ArrayList<Piece>();
        for (int i = 0; i < parts.length; i++) {
            String text = parts[i] == null ? "" : parts[i].trim();
            // Cut at the "!" of “Excellent!” said he, the part after it begins with the quote
            // that closes the one before
            final int close = sentences ? closing(text) : 0;
            if (close > 0 && !result.isEmpty()) {
                final Piece before = result.remove(result.size() - 1);
                result.add(new Piece(before.part, before.from, before.text + text.substring(0, close)));
                text = text.substring(close).trim();
            }
            if (!hasLetters(text)) {
                continue;
            }
            if (sentences) {
                result.add(new Piece(i, 0, text));
                continue;
            }
            final BreakIterator breaks = BreakIterator.getSentenceInstance(Locale.getDefault());
            breaks.setText(text);
            int from = breaks.first();
            for (int to = breaks.next(); to != BreakIterator.DONE; from = to, to = breaks.next()) {
                final String sentence = text.substring(from, to).trim();
                if (hasLetters(sentence)) {
                    result.add(new Piece(i, from, sentence));
                }
            }
        }
        pieces = result;
        part = first;
        offset = 0;
    }

    /** The engine began a part. */
    public synchronized void started(final int part) {
        this.part = part;
        this.offset = 0;
    }

    /** The engine began a word, this far into the part it is reading. */
    public synchronized void word(final int offset) {
        this.offset = Math.max(0, offset);
    }

    /** Whether this is the page last read. */
    public synchronized boolean isOn(final String book, final int page) {
        return this.page == page && this.book.equals(book);
    }

    /** @return {the sentence before, the sentence being read}, or null when nothing was read. */
    public synchronized String[] lines() {
        int at = -1;
        for (int i = 0; i < pieces.size(); i++) {
            final Piece piece = pieces.get(i);
            if (piece.part < part || piece.part == part && piece.from <= offset) {
                at = i;
            }
        }
        if (at < 0) {
            if (pieces.isEmpty()) {
                return null;
            }
            at = 0;
        }
        final int start = startOf(at);
        final String now = join(start, endOf(at));
        final String before = start > 0 ? join(startOf(start - 1), start - 1) : carried;
        return new String[]{before, now};
    }

    private int startOf(int at) {
        int length = pieces.get(at).text.length();
        while (at > 0 && goesOn(at - 1) && length < MAX) {
            at--;
            length += pieces.get(at).text.length();
        }
        return at;
    }

    private int endOf(int at) {
        int length = pieces.get(at).text.length();
        while (at + 1 < pieces.size() && goesOn(at) && length < MAX) {
            at++;
            length += pieces.get(at).text.length();
        }
        return at;
    }

    /**
     * Whether the sentence runs on from this piece into the next: it stopped at a mark that does
     * not end one, or at none, and what follows does not begin like a sentence of its own.
     */
    private boolean goesOn(final int at) {
        final String text = pieces.get(at).text;
        int i = text.length() - 1;
        while (i > 0 && "\"'\u201D\u2019\u00BB)]".indexOf(text.charAt(i)) >= 0) {
            i--;
        }
        final char last = text.charAt(i);
        if (";:,\u2013\u2014-".indexOf(last) >= 0) {
            return true;
        }
        // “Excellent!” said he: whatever it stopped at, a small letter is not a beginning
        final String next = pieces.get(at + 1).text;
        for (int j = 0; j < next.length(); j++) {
            if (Character.isLetterOrDigit(next.charAt(j))) {
                return Character.isLowerCase(next.charAt(j));
            }
        }
        return false;
    }

    /** How many closing quotes and brackets a part begins with; a straight one closes before a space. */
    private static int closing(final String text) {
        int n = 0;
        while (n < text.length() && "\u201D\u2019\u00BB)]\"'".indexOf(text.charAt(n)) >= 0) {
            n++;
        }
        final boolean straight = n > 0 && "\"'".indexOf(text.charAt(n - 1)) >= 0;
        return straight && n < text.length() && !Character.isWhitespace(text.charAt(n)) ? 0 : n;
    }

    private String join(final int from, final int to) {
        final StringBuilder out = new StringBuilder();
        for (int i = from; i <= to; i++) {
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(pieces.get(i).text);
        }
        return out.toString().replaceAll("\\s+", " ").trim();
    }

    private static boolean hasLetters(final String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetterOrDigit(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
