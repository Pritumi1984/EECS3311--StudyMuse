package com.studymuse.util;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Persistence and LLM parsing both depend on this JSON utility. */
public class JsonTest {

    @Test
    public void roundTripsNestedValues() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "Quiz \"1\"\nline2");
        m.put("count", 3L);
        m.put("score", 0.5);
        m.put("ok", true);
        m.put("none", null);
        m.put("tags", List.of("a", "b"));
        Map<String, Object> back = Json.parseObject(Json.stringify(m));
        assertEquals(m, back);
        assertEquals(m, Json.parseObject(Json.compact(m)));
    }

    @Test
    public void parsesUnicodeEscapes() {
        assertEquals("é", Json.parseObject("{\"s\":\"\\u00e9\"}").get("s"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsTrailingCharacters() {
        Json.parse("{\"a\":1} extra");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnterminatedString() {
        Json.parse("{\"a\":\"oops}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonObjectWhenObjectExpected() {
        Json.parseObject("[1,2]");
    }

    @Test
    public void helpersReturnDefaultsForMissingOrWrongTypes() {
        Map<String, Object> m = Json.parseObject("{\"n\":\"x\",\"list\":5}");
        assertEquals(7, Json.integer(m, "n", 7));
        assertTrue(Json.list(m, "list").isEmpty());
        assertNull(Json.str(m, "missing"));
    }
}
