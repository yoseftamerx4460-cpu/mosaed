package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TaskClockTest {

    @Test public void ninetySecondsOfOurOwnWorkIsTheLimit() {
        assertFalse(TaskClock.expired(0, 89_000, 0));
        assertTrue(TaskClock.expired(0, 91_000, 0));
    }

    @Test public void timeHeSpendsConfirmingDoesNotCount() {
        // 80s of work, then 60s of him deciding: still inside the cap.
        assertFalse(TaskClock.expired(0, 140_000, 60_000));
        // 100s of work is over the line even with a confirmation in the middle.
        assertTrue(TaskClock.expired(0, 160_000, 60_000));
    }

    @Test public void remainingNeverGoesNegative() {
        assertEquals(0, TaskClock.remaining(0, 200_000, 0));
        assertEquals(90_000, TaskClock.remaining(0, 0, 0));
    }

    @Test public void theBudgetMatchesWhatTheDocsPromise() {
        assertEquals(60, ScreenBudget.MAX_NODES);
        assertEquals(3500, ScreenBudget.MAX_CHARS);
        assertTrue(ScreenBudget.fits(0, 0, 100));
        assertFalse(ScreenBudget.fits(60, 0, 10));
        assertFalse(ScreenBudget.fits(1, 3499, 10));
    }
}
