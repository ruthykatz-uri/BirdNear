package com.yourname.birdnear.data.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.local.SightingSource;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** server/test/game.test.js checks the same things on the iPhone page. */
public class GameTest {

    /** Day 20000 since 1970 divides by 4, so its third goal is a new place. */
    private static final LocalDate DAY = LocalDate.ofEpochDay(20_000);
    private static final ZoneId ZONE = ZoneOffset.UTC;

    @Test
    public void nobodyStartsWithPoints() {
        Game.State state = play(DAY);
        assertEquals(0, state.points());
        assertEquals(1, state.level());
        assertEquals(0, state.stage());
        assertEquals(100, state.pointsToNextLevel());
        assertEquals(0, state.percentOfLevel());
        assertEquals(3, state.goals().size());
        assertEquals(0, state.goalsDone());
    }

    @Test
    public void theFirstBirdBringsPointsForItselfThePlaceAndTheGoals() {
        Game.Reward reward = Game.reward(List.of(), find("hoopoe", 0, 32.1, 34.8), ZONE);
        // New kind, new place, and two goals: one bird, and a bird in a new place.
        assertEquals(100 + 30 + 20 + 20, reward.points());
        assertTrue(reward.isNewKind());
        assertTrue(reward.isNewPlace());
        assertTrue(reward.isNewLevel());
        assertEquals(List.of(Game.Task.ONE_BIRD, Game.Task.NEW_PLACE), reward.goals());
        assertEquals(List.of(Badge.FIRST_BIRD), reward.badges());
        assertEquals(2, reward.after().level());
        assertEquals(1, reward.after().stage());
    }

    @Test
    public void theSameBirdAgainOnTheSameDayBringsNothing() {
        Find first = find("hoopoe", 0, 32.1, 34.8);
        Game.Reward again = Game.reward(List.of(first), find("hoopoe", 0, 32.1, 34.8), ZONE);
        assertEquals(0, again.points());
        assertFalse(again.isNewKind());
        assertTrue(again.goals().isEmpty());
        assertTrue(again.badges().isEmpty());
    }

    @Test
    public void aKnownBirdOnAnotherDayBringsALittle() {
        Find first = find("hoopoe", 0, null, null);
        // Day 20001 asks for a kind the user has already.
        Game.Reward next = Game.reward(List.of(first), find("hoopoe", 1, null, null), ZONE);
        assertEquals(10 + 20 + 20, next.points());
        assertEquals(List.of(Game.Task.ONE_BIRD, Game.Task.KNOWN_KIND), next.goals());
        assertEquals(2, next.after().days());
    }

    @Test
    public void placesAreSquaresOfAboutOneKilometre() {
        Game.State state = play(DAY, find("hoopoe", 0, 32.101, 34.801),
                find("hoopoe", 0, 32.099, 34.799), find("hoopoe", 0, 32.12, 34.8));
        assertEquals(2, state.places().size());
        Game.Place place = Game.Place.of(32.101, 34.801);
        assertEquals(32.095, place.south(), 1e-9);
        assertEquals(32.105, place.north(), 1e-9);
        assertEquals(34.795, place.west(), 1e-9);
        assertEquals(34.805, place.east(), 1e-9);
    }

    @Test
    public void onlyHeardBirdsCountForTheGoalByEar() {
        LocalDate day = DAY.plusDays(2);
        Find photo = find("great tit", 2, null, null);
        photo.source = SightingSource.PHOTO;
        Game.Goal goal = play(day, find("hoopoe", 2, null, null), photo).goals().get(2);
        assertEquals(Game.Task.TWO_BY_SOUND, goal.task());
        assertEquals(1, goal.have());
        assertFalse(goal.isDone());
    }

    @Test
    public void everyDayHasItsOwnGoals() {
        Game.State state = play(DAY.plusDays(1), find("hoopoe", 0, null, null));
        assertEquals(0, state.goalsDone());
        assertEquals(1, state.days());
        assertEquals(Game.Task.NEW_KIND, Game.tasksOf(DAY.plusDays(3)).get(2));
        assertEquals(Game.Task.NEW_PLACE, Game.tasksOf(DAY.plusDays(4)).get(2));
    }

    @Test
    public void aDeletedBirdTakesItsPointsWithIt() {
        Find first = find("hoopoe", 0, 32.1, 34.8);
        Find second = find("great tit", 0, 32.1, 34.8);
        assertEquals(170, play(DAY, first).points());
        assertEquals(270, play(DAY, first, second).points());
        assertEquals(170, play(DAY, second).points());
    }

    @Test
    public void levelsNeedMoreAndMore() {
        assertEquals(0, Game.pointsFor(1));
        assertEquals(100, Game.pointsFor(2));
        assertEquals(300, Game.pointsFor(3));
        assertEquals(600, Game.pointsFor(4));
        assertEquals(9100, Game.pointsFor(14));
    }

    @Test
    public void theOrderOfTheBirdsDoesNotMatter() {
        Find first = find("hoopoe", 0, 32.1, 34.8);
        Find second = find("hoopoe", 1, 32.1, 34.8);
        assertEquals(play(DAY, first, second).points(), play(DAY, second, first).points());
    }

    @Test
    public void badgesCountKindsPlacesAndDays() {
        List<Find> finds = new ArrayList<>();
        for (int day = 0; day < 5; day++) {
            finds.add(find("bird" + day, day, 32 + day / 10.0, 34.8));
        }
        Game.State state = play(DAY, finds.toArray(new Find[0]));
        assertEquals(1, Badge.FIRST_BIRD.have(state));
        assertEquals(5, Badge.FIVE_KINDS.have(state));
        assertEquals(5, Badge.TEN_KINDS.have(state));
        assertEquals(3, Badge.THREE_PLACES.have(state));
        assertEquals(5, Badge.TEN_DAYS.have(state));
    }

    @Test
    public void aBirdBringsABadgeOnlyWhenItCompletesIt() {
        Find first = find("hoopoe", 0, 32.1, 34.8);
        Find second = find("hoopoe", 0, 32.2, 34.8);
        Find third = find("hoopoe", 0, 32.3, 34.8);
        assertTrue(Game.reward(List.of(first), second, ZONE).badges().isEmpty());
        // Only the badge: the kind is known, the goals are done, and the level stays.
        Game.Reward reward = Game.reward(List.of(first, second), third, ZONE);
        assertEquals(List.of(Badge.THREE_PLACES), reward.badges());
        assertEquals(30, reward.points());
        assertFalse(reward.isNewLevel());
        assertTrue(reward.goals().isEmpty());
        assertTrue(Game.reward(List.of(first, second, third), find("hoopoe", 0, 32.4, 34.8), ZONE)
                .badges().isEmpty());
        // One bird can bring several.
        assertEquals(List.of(Badge.THREE_PLACES, Badge.THREE_DAYS), Game.reward(
                List.of(first, find("hoopoe", 1, 32.2, 34.8)), find("hoopoe", 2, 32.3, 34.8), ZONE)
                .badges());
    }

    private static Game.State play(LocalDate today, Find... finds) {
        return Game.play(List.of(finds), today, ZONE);
    }

    private static Find find(String species, int day, Double lat, Double lng) {
        Find find = new Find();
        find.speciesCode = species;
        find.timestamp = (DAY.toEpochDay() + day) * 24 * 60 * 60 * 1000 + 1000;
        find.lat = lat;
        find.lng = lng;
        find.source = SightingSource.SOUND;
        return find;
    }
}
