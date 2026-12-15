package com.studymuse.services;

import com.studymuse.agent.ResponseParser;
import com.studymuse.agent.StructuredLLMCall;
import com.studymuse.domain.Course;
import com.studymuse.domain.GradeResult;
import com.studymuse.domain.QuizResult;
import com.studymuse.domain.Rating;
import com.studymuse.domain.ReviewRecord;
import com.studymuse.domain.WeakTopicReport;
import com.studymuse.llm.LLMClient;
import com.studymuse.llm.MockLLMProvider;
import com.studymuse.persistence.JsonCourseRepository;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** F09: the deterministic statistics behind weak-topic detection (70% threshold, at least 3 attempts). */
public class AnalyticsServiceTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private AnalyticsService analytics;
    private Course course;

    @Before
    public void setUp() throws Exception {
        JsonCourseRepository repo = new JsonCourseRepository(tmp.newFolder("data").toPath());
        course = new Course("c1", "EECS3311");
        repo.saveCourse(course);
        // the offline mock answers the AI diagnosis step, so no network is used
        analytics = new AnalyticsService(new StructuredLLMCall(new LLMClient(new MockLLMProvider()), new ResponseParser()), repo);
    }

    private static GradeResult grade(String topic, double score, boolean pending) {
        return new GradeResult("q", topic, "Question about " + topic, "my answer", "right answer", score, "", pending);
    }

    private void quiz(GradeResult... grades) {
        course.addQuizResult(new QuizResult("r" + course.getQuizResults().size(), "quiz", "Quiz", "2026-12-15T10:00",
                new ArrayList<>(List.of(grades))));
    }

    @Test
    public void fewerThanThreeAttemptsIsNotEnoughData() {
        quiz(grade("Observer", 0, false), grade("Observer", 0, false));
        WeakTopicReport r = analytics.findWeakTopics(course);
        assertTrue(r.weakTopics().isEmpty());
        assertTrue(r.message().startsWith("Not enough data yet"));
    }

    @Test
    public void topicBelowSeventyPercentWithThreeAttemptsIsWeak() {
        quiz(grade("Observer", 1, false), grade("Observer", 0, false), grade("Observer", 0.5, false));
        WeakTopicReport r = analytics.findWeakTopics(course);
        assertEquals(1, r.weakTopics().size());
        assertEquals("Observer", r.weakTopics().get(0).topic());
        assertEquals(0.5, r.weakTopics().get(0).accuracy(), 1e-9);
    }

    @Test
    public void exactlySeventyPercentIsNotWeak() {
        // 7 of 10 correct = 0.70, the threshold itself
        GradeResult[] grades = new GradeResult[10];
        for (int i = 0; i < 10; i++) {
            grades[i] = grade("UML", i < 7 ? 1 : 0, false);
        }
        quiz(grades);
        WeakTopicReport r = analytics.findWeakTopics(course);
        assertTrue(r.weakTopics().isEmpty());
        assertTrue(r.message().startsWith("Great work"));
    }

    @Test
    public void pendingAnswersAreSkippedAndTopicsMatchIgnoringCase() {
        quiz(grade("observer", 0, false), grade("Observer ", 0, false), grade("OBSERVER", 1, true));
        assertTrue(analytics.findWeakTopics(course).message().startsWith("Not enough data yet"));
    }

    @Test
    public void flashcardReviewsCountAsAttempts() {
        course.addReview(new ReviewRecord("k1", "Facade", Rating.AGAIN, "2026-12-14"));
        course.addReview(new ReviewRecord("k2", "Facade", Rating.HARD, "2026-12-14"));
        course.addReview(new ReviewRecord("k3", "Facade", Rating.GOOD, "2026-12-15"));
        WeakTopicReport r = analytics.findWeakTopics(course);
        assertEquals(1, r.weakTopics().size());
        assertEquals(0.5, r.weakTopics().get(0).accuracy(), 1e-9);
    }
}
