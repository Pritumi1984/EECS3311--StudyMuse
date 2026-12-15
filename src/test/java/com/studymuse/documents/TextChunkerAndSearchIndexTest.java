package com.studymuse.documents;

import com.studymuse.domain.Chunk;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** F01/F03: splitting materials into chunks and TF-IDF retrieval (deterministic part of grounded answers). */
public class TextChunkerAndSearchIndexTest {

    private static String words(int n, String word) {
        return (word + " ").repeat(n).trim();
    }

    @Test
    public void splitsIntoChunksOfAtMostChunkSizeWords() {
        List<Chunk> chunks = new TextChunker(500).split("m1", "notes.txt", words(1201, "uml"));
        assertEquals(3, chunks.size());
        assertEquals(500, TextChunker.countWords(chunks.get(0).getText()));
        assertEquals(201, TextChunker.countWords(chunks.get(2).getText()));
        assertEquals("m1-c2", chunks.get(2).getId());
        assertEquals("notes.txt", chunks.get(2).getSourceName());
    }

    @Test
    public void exactlyOneChunkSizeGivesOneChunk() {
        assertEquals(1, new TextChunker(500).split("m1", "a.txt", words(500, "x")).size());
    }

    @Test
    public void emptyOrBlankTextGivesNoChunks() {
        assertTrue(new TextChunker().split("m1", "a.txt", "").isEmpty());
        assertTrue(new TextChunker().split("m1", "a.txt", "   \n\t ").isEmpty());
        assertEquals(0, TextChunker.countWords("  "));
    }

    @Test
    public void searchRanksTheMostRelevantChunkFirst() {
        SearchIndex index = new SearchIndex();
        index.add("c1", List.of(
                new Chunk("a", "m", "n.txt", 0, "The Observer pattern notifies observers when the subject changes."),
                new Chunk("b", "m", "n.txt", 1, "A sequence diagram shows messages between objects over time."),
                new Chunk("c", "m", "n.txt", 2, "UML class diagrams show classes and associations.")));
        List<Chunk> hits = index.search("c1", "How does a sequence diagram show messages?", 5);
        assertEquals("b", hits.get(0).getId());
    }

    @Test
    public void searchRespectsKAndCourseBoundaries() {
        SearchIndex index = new SearchIndex();
        index.add("c1", List.of(new Chunk("a", "m", "n", 0, "observer subject"), new Chunk("b", "m", "n", 1, "observer list")));
        index.add("c2", List.of(new Chunk("z", "m2", "n", 0, "observer elsewhere")));
        assertEquals(1, index.search("c1", "observer", 1).size());
        assertTrue(index.search("c1", "observer", 5).stream().noneMatch(c -> c.getId().equals("z")));
    }

    @Test
    public void searchWithNoMatchingTermsReturnsNothing() {
        SearchIndex index = new SearchIndex();
        index.add("c1", List.of(new Chunk("a", "m", "n", 0, "UML diagrams")));
        assertTrue(index.search("c1", "World Cup 2022", 5).isEmpty());
        assertTrue(index.search("unknown-course", "UML", 5).isEmpty());
    }

    @Test
    public void removedMaterialIsNoLongerFound() {
        SearchIndex index = new SearchIndex();
        index.add("c1", List.of(new Chunk("a", "m1", "n", 0, "decorator wraps objects")));
        index.removeMaterial("c1", "m1");
        assertTrue(index.search("c1", "decorator", 5).isEmpty());
    }
}
