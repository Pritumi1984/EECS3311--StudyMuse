package com.studymuse.grading;

import com.studymuse.domain.GradeResult;
import com.studymuse.domain.Question;
import com.studymuse.domain.QuestionType;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/** F08: deterministic grading of multiple-choice answers (Strategy pattern). */
public class MultipleChoiceGraderTest {

    private final GradingStrategy grader = new MultipleChoiceGrader();
    private final Question q = new Question("q1", "Which pattern wraps an object to add behaviour?",
            QuestionType.MULTIPLE_CHOICE, List.of("Facade", "Decorator", "Singleton", "Builder"), "Decorator", "Decorator");

    @Test
    public void correctOptionTextScoresOne() {
        GradeResult r = grader.grade(q, "Decorator");
        assertEquals(1.0, r.getScore(), 0.0);
        assertFalse(r.isPending());
    }

    @Test
    public void letterAnswersAreResolvedToOptionText() {
        assertEquals(1.0, grader.grade(q, "B").getScore(), 0.0);
        assertEquals(1.0, grader.grade(q, "b)").getScore(), 0.0);
        assertEquals(1.0, grader.grade(q, " b. ").getScore(), 0.0);
    }

    @Test
    public void matchingIgnoresCase() {
        assertEquals(1.0, grader.grade(q, "decorator").getScore(), 0.0);
    }

    @Test
    public void wrongOptionScoresZero() {
        GradeResult r = grader.grade(q, "A");
        assertEquals(0.0, r.getScore(), 0.0);
        assertEquals("Facade", r.getStudentAnswer());
    }

    @Test
    public void letterOutsideTheOptionsIsNotResolved() {
        assertEquals("E", MultipleChoiceGrader.resolve("E", q.getOptions()));
        assertEquals(0.0, grader.grade(q, "E").getScore(), 0.0);
    }

    @Test
    public void blankAnswerScoresZero() {
        assertEquals(0.0, grader.grade(q, "   ").getScore(), 0.0);
    }
}
