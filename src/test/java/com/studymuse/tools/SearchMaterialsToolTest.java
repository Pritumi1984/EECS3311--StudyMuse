package com.studymuse.tools;

import com.studymuse.documents.SearchIndex;
import com.studymuse.domain.Chunk;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SearchMaterialsToolTest {
    @Test
    public void returnsRelevantTextBeyondTheOldSixHundredCharacterLimit() {
        String text = "background ".repeat(70) + "The Decorator pattern adds behavior to an object.";
        SearchIndex index = new SearchIndex();
        index.add("course", List.of(new Chunk("notes-c0", "notes", "notes.txt", 0, text)));

        ToolResult result = new SearchMaterialsTool(index).execute(Map.of("courseId", "course", "query", "Decorator"));

        assertTrue(result.data().contains("The Decorator pattern adds behavior to an object."));
    }

    @Test
    public void capsReturnedChunkAtFourThousandCharacters() {
        String text = "Decorator ".repeat(500);
        SearchIndex index = new SearchIndex();
        index.add("course", List.of(new Chunk("notes-c0", "notes", "notes.txt", 0, text)));

        ToolResult result = new SearchMaterialsTool(index).execute(Map.of("courseId", "course", "query", "Decorator"));

        String prefix = "[notes-c0] (notes.txt, chunk 1) ";
        assertEquals(prefix + text.substring(0, 4000) + "\n", result.data());
    }
}
