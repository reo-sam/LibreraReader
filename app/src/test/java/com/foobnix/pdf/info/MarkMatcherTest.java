package com.foobnix.pdf.info;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class MarkMatcherTest {

    private static List<String> words(final String text) {
        return new ArrayList<String>(Arrays.asList(text.split(" ")));
    }

    @Test
    public void aWordHyphenatedDifferentlyIsStillFound() {
        final List<String> page = words("read the cata- logue of ships again");
        assertArrayEquals(new int[]{1, 5}, MarkMatcher.find(page, "the catalogue of ships", "read", "again"));
        assertArrayEquals(new int[]{1, 2},
                MarkMatcher.find(words("the catalogue of ships"), "cata- logue of", "the", "ships"));
    }

    @Test
    public void theRightOneOfTwoAlikeIsFound() {
        final List<String> page = words("so it goes said the first man and so it goes said another one");
        final String[] around = MarkMatcher.context(page, 8, 10);
        assertArrayEquals(new int[]{8, 10}, MarkMatcher.find(page, "so it goes", around[0], around[1]));
    }

    @Test
    public void theSameWordsElsewhereAreNotTheMark() {
        assertNull(MarkMatcher.find(words("other people often say so it goes when they mean little"),
                "so it goes", "nobodywantedtoanswerhim", "andthenhewenthomealone"));
    }

    @Test
    public void aMarkOverTheEndOfAPageIsOnBoth() {
        final String mark = "perfect happiness is the absence of striving for it";
        final String pre = "hewroteinhisbookthat";
        final String post = "andmostreadersnod";
        assertArrayEquals(new int[]{5, 8},
                MarkMatcher.find(words("he wrote in his book perfect happiness is the").subList(0, 9), mark, "hewroteinhisbook", post));
        assertArrayEquals(new int[]{0, 4},
                MarkMatcher.find(words("absence of striving for it and most readers nod"), mark, pre, post));
        assertNull(MarkMatcher.find(words("and most readers nod at this and turn over"), mark, pre, post));
    }

    /** A book cut into pages of one size, marked, and cut again: each mark is on its words and no others. */
    @Test
    public void marksSurviveAnotherLayout() {
        final Random random = new Random(7);
        // Few words, so runs of them repeat all over the book
        final String[] stock = "the a of and to in is that it man way heaven said water great small know not".split(" ");
        final List<String> book = new ArrayList<String>();
        for (int i = 0; i < 6000; i++) {
            book.add(stock[random.nextInt(stock.length)]);
        }
        int lost = 0;
        int wrong = 0;
        int whole = 0;
        for (int round = 0; round < 400; round++) {
            final int size = 150 + random.nextInt(200);
            final int first = random.nextInt(book.size() / size) * size;
            final List<String> page = book.subList(first, Math.min(book.size(), first + size));
            final int from = random.nextInt(page.size() - 1);
            final int to = Math.min(page.size() - 1, from + random.nextInt(40));
            final StringBuilder text = new StringBuilder();
            for (int i = from; i <= to; i++) {
                text.append(page.get(i)).append(' ');
            }
            final String[] around = MarkMatcher.context(page, from, to);
            final int other = 60 + random.nextInt(200);
            final boolean[] marked = new boolean[book.size()];
            for (int start = 0; start < book.size(); start += other) {
                final List<String> again = book.subList(start, Math.min(book.size(), start + other));
                final int[] found = MarkMatcher.find(again, text.toString(), around[0], around[1]);
                for (int i = found == null ? 1 : found[0]; found != null && i <= found[1]; i++) {
                    marked[start + i] = true;
                }
            }
            boolean all = true;
            for (int i = 0; i < marked.length; i++) {
                final boolean should = i >= first + from && i <= first + to;
                if (should && !marked[i]) {
                    all = false;
                    lost++;
                } else if (!should && marked[i]) {
                    wrong++;
                }
            }
            whole += all ? 1 : 0;
        }
        System.out.println("whole " + whole + "/400, words lost " + lost + ", words wrongly marked " + wrong);
        assertEquals("words marked that were not", 0, wrong);
        org.junit.Assert.assertTrue("marks found whole: " + whole, whole >= 380);
        assertNotNull(book);
    }
}
