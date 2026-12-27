package com.foobnix.tts;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SpokenTextTest {

    private static final String[] PAGE = {"The cook laid down his knife.", "He said:", "what I care about is the Way;",
            "it goes beyond skill.", "The lord was pleased."};

    @Test
    public void theSentenceIsPutTogetherFromItsParts() {
        final SpokenText spoken = new SpokenText();
        spoken.prepare("b", 3, PAGE, 0, true);
        spoken.started(2);
        assertArrayEquals(new String[]{"The cook laid down his knife.",
                "He said: what I care about is the Way; it goes beyond skill."}, spoken.lines());
        spoken.started(4);
        assertArrayEquals(new String[]{"He said: what I care about is the Way; it goes beyond skill.",
                "The lord was pleased."}, spoken.lines());
    }

    @Test
    public void theFirstSentenceOfAPageHasTheLastOneOfThePageBefore() {
        final SpokenText spoken = new SpokenText();
        spoken.prepare("b", 3, PAGE, 0, true);
        spoken.started(4);
        spoken.prepare("b", 4, new String[]{"Excellent!", "I have learned."}, 0, true);
        assertArrayEquals(new String[]{"The lord was pleased.", "Excellent!"}, spoken.lines());
        // Paused and resumed on the same page
        spoken.prepare("b", 4, new String[]{"Excellent!", "I have learned."}, 0, true);
        assertArrayEquals(new String[]{"The lord was pleased.", "Excellent!"}, spoken.lines());
        // Another place in the book, or another book, has nothing before it
        spoken.prepare("b", 9, new String[]{"Elsewhere."}, 0, true);
        assertArrayEquals(new String[]{"", "Elsewhere."}, spoken.lines());
        spoken.prepare("c", 10, new String[]{"Another book."}, 0, true);
        assertArrayEquals(new String[]{"", "Another book."}, spoken.lines());
    }

    @Test
    public void aWholeParagraphIsReadByTheWordReported() {
        final SpokenText spoken = new SpokenText();
        spoken.prepare("b", 0, new String[]{"One is here. Two is there. Three is gone."}, 0, false);
        assertArrayEquals(new String[]{"", "One is here."}, spoken.lines());
        spoken.word(20);
        assertArrayEquals(new String[]{"One is here.", "Two is there."}, spoken.lines());
        spoken.word(30);
        assertArrayEquals(new String[]{"Two is there.", "Three is gone."}, spoken.lines());
    }

    @Test
    public void aHeadingDoesNotRunIntoTheTextUnderIt() {
        final SpokenText spoken = new SpokenText();
        spoken.prepare("b", 0, new String[]{"Chapter One", "It was late", "and cold.", "***", ""}, 0, true);
        spoken.started(2);
        assertArrayEquals(new String[]{"Chapter One", "It was late and cold."}, spoken.lines());
    }

    @Test
    public void whatIsSaidStaysWithWhoSaidIt() {
        final SpokenText spoken = new SpokenText();
        spoken.prepare("b", 0, new String[]{"He put it away.", "\u201CExcellent!", "\u201D said Lord Wen-hui.",
                "\"Is it?", "\" asked the cook.", "\"It is.", "\"", "\"Good.", "\""}, 0, true);
        spoken.started(1);
        assertArrayEquals(new String[]{"He put it away.", "\u201CExcellent!\u201D said Lord Wen-hui."}, spoken.lines());
        spoken.started(4);
        assertArrayEquals(new String[]{"\u201CExcellent!\u201D said Lord Wen-hui.", "\"Is it?\" asked the cook."}, spoken.lines());
        spoken.started(7);
        assertArrayEquals(new String[]{"\"It is.\"", "\"Good.\""}, spoken.lines());
    }

    @Test
    public void nothingReadGivesNothing() {
        final SpokenText spoken = new SpokenText();
        assertNull(spoken.lines());
        spoken.prepare("b", 0, new String[]{"", " - "}, 0, true);
        assertNull(spoken.lines());
    }
}
