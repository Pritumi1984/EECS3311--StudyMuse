package com.studymuse.integration;

import com.studymuse.agent.AgentPlanner;
import com.studymuse.agent.AgentResponse;
import com.studymuse.agent.MemoryManager;
import com.studymuse.agent.ResponseParser;
import com.studymuse.domain.Course;
import com.studymuse.llm.LLMClient;
import com.studymuse.llm.MockLLMProvider;
import com.studymuse.persistence.JsonCourseRepository;
import com.studymuse.tools.StudyTool;
import com.studymuse.tools.ToolRegistry;
import com.studymuse.tools.ToolResult;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * F12 integration: AgentPlanner + ResponseParser + ToolRegistry + MemoryManager with scripted LLM replies,
 * so the agent loop's control logic is tested deterministically.
 */
public class AgentPlannerIntegrationTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private MockLLMProvider mock;
    private MemoryManager memory;
    private ToolRegistry tools;
    private final List<Map<String, Object>> calls = new ArrayList<>();

    @Before
    public void setUp() throws Exception {
        JsonCourseRepository repo = new JsonCourseRepository(tmp.newFolder("data").toPath());
        repo.saveCourse(new Course("c1", "EECS3311"));
        memory = new MemoryManager(repo);
        mock = new MockLLMProvider();
        tools = new ToolRegistry();
        tools.register(new StudyTool() {
            public String getName() { return "get_progress"; }
            public String getDescription() { return "progress"; }
            public String getParameters() { return "{}"; }
            public boolean validateArgs(Map<String, Object> args) { return true; }
            public ToolResult execute(Map<String, Object> args) {
                calls.add(args);
                return ToolResult.ok("2 quizzes, average 75%");
            }
        });
    }

    private AgentPlanner planner(int maxSteps) {
        return new AgentPlanner(new LLMClient(mock), tools, memory, new ResponseParser(), maxSteps);
    }

    @Test
    public void toolCallThenFinalAnswer() {
        mock.enqueue("{\"action\":\"TOOL_CALL\",\"tool\":\"get_progress\",\"arguments\":{}}");
        mock.enqueue("{\"action\":\"FINAL_ANSWER\",\"text\":\"You took 2 quizzes.\"}");
        AgentResponse r = planner(10).run("c1", "How am I doing?");
        assertEquals("FINAL_ANSWER", r.outcome());
        assertEquals("You took 2 quizzes.", r.answer());
        assertEquals(1, r.steps().size());
        assertTrue(r.steps().get(0).result().success());
    }

    @Test
    public void courseIdIsAlwaysInjectedByTheApplication() {
        mock.enqueue("{\"action\":\"TOOL_CALL\",\"tool\":\"get_progress\",\"arguments\":{\"courseId\":\"someone-else\"}}");
        mock.enqueue("{\"action\":\"FINAL_ANSWER\",\"text\":\"done\"}");
        planner(10).run("c1", "progress");
        assertEquals("c1", calls.get(0).get("courseId"));
    }

    @Test
    public void invalidRepliesAndUnknownToolsAreFedBackNotExecuted() {
        mock.enqueue("this is not JSON");
        mock.enqueue("{\"action\":\"TOOL_CALL\",\"tool\":\"delete_everything\"}");
        mock.enqueue("{\"action\":\"FINAL_ANSWER\",\"text\":\"Sorry, here is what I can do.\"}");
        AgentResponse r = planner(10).run("c1", "do something");
        assertEquals("FINAL_ANSWER", r.outcome());
        assertEquals(2, r.steps().size());
        assertFalse(r.steps().get(0).result().success());
        assertFalse(r.steps().get(1).result().success());
        assertTrue(calls.isEmpty());
    }

    @Test
    public void clarifyingQuestionEndsTheRun() {
        mock.enqueue("{\"action\":\"ASK_CLARIFICATION\",\"text\":\"When is your exam?\"}");
        AgentResponse r = planner(10).run("c1", "Make me a study plan");
        assertEquals("ASK_CLARIFICATION", r.outcome());
        assertTrue(r.steps().isEmpty());
    }

    @Test
    public void stopsAtTheStepLimit() {
        for (int i = 0; i < 3; i++) {
            mock.enqueue("{\"action\":\"TOOL_CALL\",\"tool\":\"get_progress\",\"arguments\":{}}");
        }
        AgentResponse r = planner(3).run("c1", "loop");
        assertTrue(r.stoppedAtLimit());
        assertEquals("STEP_LIMIT", r.outcome());
        assertEquals(3, r.steps().size());
    }

    @Test
    public void rememberedFactsAndConversationAreSaved() {
        mock.enqueue("{\"action\":\"FINAL_ANSWER\",\"text\":\"Noted.\",\"remember\":{\"exam date\":\"2027-01-20\"}}");
        planner(10).run("c1", "My exam is on 2027-01-20");
        assertEquals("2027-01-20", memory.facts("c1").get("exam date"));
        assertEquals(2, memory.history("c1").recent(10).size()); // user + assistant
    }

    @Test
    public void jsonOutputListsToolCallsForAutomatedTests() {
        mock.enqueue("{\"action\":\"TOOL_CALL\",\"tool\":\"get_progress\",\"arguments\":{}}");
        mock.enqueue("{\"action\":\"FINAL_ANSWER\",\"text\":\"ok\"}");
        Map<String, Object> json = planner(10).run("c1", "progress").toJsonMap();
        assertEquals(List.of("get_progress"), json.get("toolsUsed"));
        assertEquals("FINAL_ANSWER", json.get("outcome"));
    }
}
