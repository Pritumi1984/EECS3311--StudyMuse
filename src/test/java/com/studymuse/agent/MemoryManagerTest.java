package com.studymuse.agent;

import com.studymuse.domain.Course;
import com.studymuse.persistence.JsonCourseRepository;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** F12: agent memory (exam-date extraction, remembered facts, persistence across restarts). */
public class MemoryManagerTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final LocalDate today = LocalDate.of(2026, 12, 15);

    @Test
    public void extractsIsoExamDate() {
        assertEquals("2027-01-20", MemoryManager.extractExamDate("My exam is on 2027-01-20", today));
    }

    @Test
    public void extractsMonthDayWithOrdinalSuffix() {
        assertEquals("2026-12-18", MemoryManager.extractExamDate("the exam is December 18th", today));
        assertEquals("2026-12-20", MemoryManager.extractExamDate("Exam: Dec 20", today));
    }

    @Test
    public void pastMonthDayRollsToNextYear() {
        assertEquals("2027-11-03", MemoryManager.extractExamDate("my exam is Nov 3rd", today));
    }

    @Test
    public void invalidOrMissingDateGivesNull() {
        assertNull(MemoryManager.extractExamDate("my exam is Feb 30", today));
        assertNull(MemoryManager.extractExamDate("quiz me on Observer", today));
    }

    @Test
    public void factsAndChatHistoryPersistAcrossRestarts() throws Exception {
        JsonCourseRepository repo = new JsonCourseRepository(tmp.newFolder("data").toPath());
        repo.saveCourse(new Course("c1", "EECS3311"));
        MemoryManager memory = new MemoryManager(repo);
        memory.rememberFact("c1", "goal", "A+");
        memory.addMessage("c1", MemoryManager.message("user", "My exam is on 2027-01-20"));

        MemoryManager afterRestart = new MemoryManager(repo);
        assertEquals("A+", afterRestart.facts("c1").get("goal"));
        assertEquals("2027-01-20", afterRestart.facts("c1").values().stream()
                .filter(v -> v.equals("2027-01-20")).findFirst().orElse(null));
        assertEquals(1, afterRestart.history("c1").recent(10).size());
        assertTrue(afterRestart.getRelevantContext("c1", "plan").contains("A+"));
    }
}
