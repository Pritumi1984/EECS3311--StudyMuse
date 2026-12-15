package com.studymuse.tools;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** F12: tool argument validation and the registry's error handling (no AI involved). */
public class ToolValidationTest {

    // validateArgs never touches the services, so null dependencies are fine here
    private final StudyTool quiz = new GenerateQuizTool(null, null);
    private final StudyTool plan = new CreateStudyPlanTool(null, null, null);

    @Test
    public void quizToolAcceptsValidArguments() {
        assertTrue(quiz.validateArgs(Map.of("topics", List.of("Observer"), "count", 3)));
        assertTrue(quiz.validateArgs(Map.of("topics", List.of("UML"), "difficulty", "hard", "types", List.of("mc", "sa"))));
    }

    @Test
    public void quizToolRejectsMissingTopicsAndBadEnums() {
        assertFalse(quiz.validateArgs(Map.of("count", 3)));
        assertFalse(quiz.validateArgs(Map.of("topics", List.of(), "count", 3)));
        assertFalse(quiz.validateArgs(Map.of("topics", List.of("UML"), "difficulty", "impossible")));
        assertFalse(quiz.validateArgs(Map.of("topics", List.of("UML"), "types", List.of("essay"))));
    }

    @Test
    public void planToolRequiresIsoDateAndPositiveHours() {
        assertTrue(plan.validateArgs(Map.of("examDate", "2026-12-20", "hoursPerDay", 2)));
        assertFalse(plan.validateArgs(Map.of("examDate", "Dec 20", "hoursPerDay", 2)));
        assertFalse(plan.validateArgs(Map.of("examDate", "2026-12-20", "hoursPerDay", 0)));
        assertFalse(plan.validateArgs(Map.of("examDate", "2026-12-20")));
        assertFalse(plan.validateArgs(Map.of("hoursPerDay", 2)));
    }

    @Test
    public void registryTurnsProblemsIntoFailedResultsInsteadOfExceptions() {
        ToolRegistry registry = new ToolRegistry();
        registry.register(new StudyTool() {
            public String getName() { return "boom"; }
            public String getDescription() { return "always fails"; }
            public String getParameters() { return "{}"; }
            public boolean validateArgs(Map<String, Object> args) { return !args.containsKey("bad"); }
            public ToolResult execute(Map<String, Object> args) { throw new IllegalStateException("disk full"); }
        });
        ToolResult unknown = registry.execute("nope", Map.of());
        assertFalse(unknown.success());
        assertTrue(unknown.error().contains("Unknown tool"));

        ToolResult badArgs = registry.execute("boom", Map.of("bad", true));
        assertFalse(badArgs.success());
        assertTrue(badArgs.error().contains("Invalid arguments"));

        ToolResult crash = registry.execute("boom", Map.of());
        assertFalse(crash.success());
        assertTrue(crash.error().contains("disk full"));
    }

    @Test
    public void registryDescribesEveryRegisteredTool() {
        ToolRegistry registry = new ToolRegistry();
        registry.register(quiz);
        registry.register(plan);
        assertEquals(2, registry.describeAll().size());
        assertTrue(registry.describeForPrompt().contains("generate_quiz"));
        assertTrue(registry.describeForPrompt().contains("create_study_plan"));
    }
}
