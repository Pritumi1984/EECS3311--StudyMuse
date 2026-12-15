package com.studymuse.services;

import com.studymuse.domain.ActivityType;
import com.studymuse.domain.StudyDay;
import com.studymuse.domain.StudyPlan;
import com.studymuse.domain.StudySession;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** F10: deterministic checks that every AI-generated study plan must pass. */
public class PlanValidatorTest {

    private final PlanValidator validator = new PlanValidator();
    private final LocalDate first = LocalDate.of(2026, 12, 15);
    private final LocalDate exam = LocalDate.of(2026, 12, 18);

    private static StudySession s(String topic, int minutes) {
        return new StudySession(topic, ActivityType.READ_NOTES, minutes, false);
    }

    private StudyPlan plan(StudyDay... days) {
        return new StudyPlan(exam, 2, "now", List.of(days), List.of(), "ai");
    }

    @Test
    public void validPlanHasNoProblems() {
        StudyPlan p = plan(new StudyDay(first, List.of(s("Observer", 60), s("UML", 60))),
                new StudyDay(first.plusDays(1), List.of(s("Observer", 120))));
        assertTrue(validator.validate(p, 120, first, exam, List.of("Observer", "UML")).isEmpty());
    }

    @Test
    public void dayUsingExactlyTheDailyLimitIsAllowed() {
        StudyPlan p = plan(new StudyDay(first, List.of(s("UML", 120))));
        assertTrue(validator.validate(p, 120, first, exam, List.of("UML")).isEmpty());
    }

    @Test
    public void dayOverTheDailyLimitIsReported() {
        StudyPlan p = plan(new StudyDay(first, List.of(s("UML", 121))));
        List<String> problems = validator.validate(p, 120, first, exam, List.of("UML"));
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("121 minutes"));
    }

    @Test
    public void examDayAndDaysBeforeTodayAreOutOfRange() {
        StudyPlan p = plan(new StudyDay(exam, List.of(s("UML", 30))), new StudyDay(first.minusDays(1), List.of(s("UML", 30))));
        List<String> problems = validator.validate(p, 120, first, exam, List.of("UML"));
        assertEquals(2, problems.size());
        assertTrue(problems.stream().allMatch(m -> m.contains("outside the allowed range")));
    }

    @Test
    public void duplicateDatesAndEmptySessionsAreReported() {
        StudyPlan p = plan(new StudyDay(first, List.of(s("UML", 30))), new StudyDay(first, List.of(s("UML", 0))));
        List<String> problems = validator.validate(p, 120, first, exam, List.of("UML"));
        assertTrue(problems.stream().anyMatch(m -> m.contains("appears more than once")));
        assertTrue(problems.stream().anyMatch(m -> m.contains("no time")));
    }

    @Test
    public void missingRequiredTopicIsReportedCaseInsensitively() {
        StudyPlan p = plan(new StudyDay(first, List.of(s("observer", 60))));
        List<String> problems = validator.validate(p, 120, first, exam, List.of("Observer", "Decorator"));
        assertEquals(List.of("Topic 'Decorator' is missing from the plan."), problems);
    }

    @Test
    public void emptyPlanIsInvalid() {
        assertTrue(validator.validate(plan(), 120, first, exam, List.of()).contains("The plan has no days."));
    }
}
