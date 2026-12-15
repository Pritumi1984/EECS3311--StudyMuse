package com.studymuse.services;

import com.studymuse.domain.Flashcard;
import com.studymuse.domain.Rating;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** F06: SM-2 spaced-repetition rules (deterministic, no AI). */
public class SpacedRepetitionSchedulerTest {

    private final SpacedRepetitionScheduler scheduler = new SpacedRepetitionScheduler();
    private final LocalDate today = LocalDate.of(2026, 12, 15);
    private Flashcard card;

    @Before
    public void setUp() {
        card = new Flashcard("c1", "What is a Facade?", "One simple entry point to a subsystem", "Facade");
    }

    @Test
    public void againResetsCardToTomorrow() {
        LocalDate next = scheduler.nextReview(card, Rating.AGAIN, today);
        assertEquals(today.plusDays(1), next);
        assertEquals(0, card.getRepetitions());
        assertEquals(1, card.getIntervalDays());
    }

    @Test
    public void goodFollowsOneThenSixDays() {
        assertEquals(today.plusDays(1), scheduler.nextReview(card, Rating.GOOD, today));
        assertEquals(today.plusDays(6), scheduler.nextReview(card, Rating.GOOD, today));
        assertEquals(2, card.getRepetitions());
    }

    @Test
    public void thirdGoodReviewMultipliesIntervalByEase() {
        scheduler.nextReview(card, Rating.GOOD, today);
        scheduler.nextReview(card, Rating.GOOD, today);
        double ease = card.getEaseFactor();
        LocalDate next = scheduler.nextReview(card, Rating.GOOD, today);
        assertEquals(today.plusDays(Math.round(6 * ease)), next);
    }

    @Test
    public void easyOnNewCardGivesThreeDays() {
        assertEquals(today.plusDays(3), scheduler.nextReview(card, Rating.EASY, today));
    }

    @Test
    public void hardShortensTheInterval() {
        scheduler.nextReview(card, Rating.GOOD, today);           // 1 day
        LocalDate next = scheduler.nextReview(card, Rating.HARD, today); // 6 * 0.8 = 5 days
        assertEquals(today.plusDays(5), next);
    }

    @Test
    public void easeFactorNeverDropsBelowMinimum() {
        for (int i = 0; i < 20; i++) {
            scheduler.nextReview(card, Rating.AGAIN, today);
        }
        assertEquals(SpacedRepetitionScheduler.MIN_EASE, card.getEaseFactor(), 1e-9);
    }

    @Test
    public void dueOnlyOnOrAfterNextReviewDate() {
        scheduler.nextReview(card, Rating.GOOD, today);
        assertFalse(card.isDue(today));
        assertTrue(card.isDue(today.plusDays(1)));
        assertTrue(card.isDue(today.plusDays(10)));
    }

    @Test
    public void ratingParseAcceptsNumbersAndNames() {
        assertEquals(Rating.AGAIN, Rating.parse("1"));
        assertEquals(Rating.EASY, Rating.parse("easy"));
        assertEquals(Rating.GOOD, Rating.parse(" Good "));
    }

    @Test(expected = IllegalArgumentException.class)
    public void ratingParseRejectsUnknownValue() {
        Rating.parse("7");
    }
}
