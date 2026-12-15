package com.studymuse.agent;

import com.studymuse.domain.Course;
import com.studymuse.llm.LLMClient;
import com.studymuse.llm.LLMProvider;
import com.studymuse.llm.LLMResponse;
import com.studymuse.llm.Prompt;
import com.studymuse.persistence.JsonCourseRepository;
import com.studymuse.tools.StudyTool;
import com.studymuse.tools.ToolRegistry;
import com.studymuse.tools.ToolResult;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AgentContextPromptTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void fiveThousandCharacterToolResultReachesTheNextPromptUntruncated() throws Exception {
        String toolResult = "BEGIN-" + "x".repeat(4989) + "-END!";
        List<Prompt> prompts = new ArrayList<>();
        LLMProvider provider = new LLMProvider() {
            private int call;
            @Override public LLMResponse send(Prompt prompt) {
                prompts.add(prompt);
                String reply = call++ == 0
                        ? "{\"action\":\"TOOL_CALL\",\"tool\":\"long_result\",\"arguments\":{}}"
                        : "{\"action\":\"FINAL_ANSWER\",\"text\":\"done\"}";
                return new LLMResponse(reply, 0, 0, "test");
            }
            @Override public String getName() { return "test"; }
        };

        JsonCourseRepository repository = new JsonCourseRepository(tmp.newFolder("data").toPath());
        repository.saveCourse(new Course("c1", "Test"));
        MemoryManager memory = new MemoryManager(repository);
        ToolRegistry tools = new ToolRegistry();
        tools.register(new StudyTool() {
            @Override public String getName() { return "long_result"; }
            @Override public String getDescription() { return "returns a long result"; }
            @Override public String getParameters() { return "{}"; }
            @Override public boolean validateArgs(Map<String, Object> args) { return true; }
            @Override public ToolResult execute(Map<String, Object> args) { return ToolResult.ok(toolResult); }
        });

        new AgentPlanner(new LLMClient(provider), tools, memory, new ResponseParser(), 3).run("c1", "run tool");

        assertEquals(2, prompts.size());
        assertTrue(prompts.get(1).fullText().contains(toolResult));
    }
}
