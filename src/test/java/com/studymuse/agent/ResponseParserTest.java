package com.studymuse.agent;

import com.studymuse.domain.Answer;
import com.studymuse.domain.Chunk;
import com.studymuse.tools.StudyTool;
import com.studymuse.tools.ToolRegistry;
import com.studymuse.tools.ToolResult;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** F02-F12: validation of LLM output before the application trusts it. */
public class ResponseParserTest {

    private final ResponseParser parser = new ResponseParser();

    @Test
    public void parsesJsonInsideMarkdownFences() {
        Map<String, Object> json = parser.parseJson("Sure!\n```json\n{\"overview\": \"UML\", \"n\": 2}\n```");
        assertEquals("UML", json.get("overview"));
        assertEquals(2L, json.get("n"));
    }

    @Test(expected = ResponseFormatException.class)
    public void replyWithoutJsonIsRejected() {
        parser.parseJson("I cannot help with that.");
    }

    @Test(expected = ResponseFormatException.class)
    public void malformedJsonIsRejected() {
        parser.parseJson("{\"overview\": \"UML\",}");
    }

    @Test(expected = ResponseFormatException.class)
    public void nullReplyIsRejected() {
        parser.parseJson(null);
    }

    @Test
    public void parsesToolCallAction() {
        AgentAction a = parser.parseAction("{\"action\":\"tool_call\",\"tool\":\"generate_quiz\",\"arguments\":{\"topics\":[\"Observer\"]}}");
        assertEquals(ActionType.TOOL_CALL, a.type());
        assertEquals("generate_quiz", a.toolName());
        assertEquals(List.of("Observer"), a.arguments().get("topics"));
    }

    @Test(expected = ResponseFormatException.class)
    public void unknownActionTypeIsRejected() {
        parser.parseAction("{\"action\":\"DELETE_EVERYTHING\"}");
    }

    @Test(expected = ResponseFormatException.class)
    public void finalAnswerWithoutTextIsRejected() {
        parser.parseAction("{\"action\":\"FINAL_ANSWER\",\"text\":\"  \"}");
    }

    @Test
    public void toolCallValidationChecksNameAndArguments() {
        ToolRegistry registry = new ToolRegistry();
        registry.register(new StudyTool() {
            public String getName() { return "echo"; }
            public String getDescription() { return "echo"; }
            public String getParameters() { return "{\"text\": string}"; }
            public boolean validateArgs(Map<String, Object> args) { return args.get("text") instanceof String; }
            public ToolResult execute(Map<String, Object> args) { return ToolResult.ok((String) args.get("text")); }
        });
        assertTrue(parser.validateToolCall(new AgentAction(ActionType.TOOL_CALL, "echo", Map.of("text", "hi"), null, null), registry).valid());
        assertFalse(parser.validateToolCall(new AgentAction(ActionType.TOOL_CALL, "echo", Map.of("text", 5), null, null), registry).valid());
        assertFalse(parser.validateToolCall(new AgentAction(ActionType.TOOL_CALL, "rm", Map.of(), null, null), registry).valid());
        assertFalse(parser.validateToolCall(new AgentAction(ActionType.TOOL_CALL, null, Map.of(), null, null), registry).valid());
    }

    @Test
    public void citationsNotRetrievedAreRemovedAndAnswerMarkedUnverified() {
        List<Chunk> retrieved = List.of(new Chunk("c1", "m", "n", 0, "a"), new Chunk("c2", "m", "n", 1, "b"));
        Answer ok = parser.validateCitations("text", List.of("c1", "c1", "c2"), retrieved);
        assertTrue(ok.isVerified());
        assertEquals(2, ok.getSources().size());

        Answer invented = parser.validateCitations("text", List.of("c1", "c9"), retrieved);
        assertFalse(invented.isVerified());
        assertEquals(1, invented.getSources().size());

        assertFalse(parser.validateCitations("text", List.of(), retrieved).isVerified());
    }
}
