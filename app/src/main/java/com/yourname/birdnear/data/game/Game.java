package com.yourname.birdnear.data.game;

import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.local.SightingSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The rules of the game: points, levels and the goals of the day.
 *
 * <p>Nothing of it is saved. It is worked out again from the saved birds every time, so birds from
 * before the game count too, and deleting a bird takes its points back.
 *
 * <p>Three rules keep birds and people safe. Every kind of bird gives the same points, so nobody has a
 * reason to look for rare ones. Coming closer to a bird gives nothing. And there are no rows of days
 * that break: a day without the app costs nothing.
 *
 * <p>server/web/game.js does the same for the iPhone. Keep the two in step.
 */
public final class Game {

    public static final int NEW_KIND = 100;
    /** For a kind the user has already, once a day. */
    public static final int SEEN_AGAIN = 10;
    public static final int NEW_PLACE = 30;
    public static final int GOAL = 20;

    /** Level 2 needs 2 times this, level 3 another 4 times, level 4 another 6 times, and so on. */
    private static final int LEVEL_STEP = 50;

    /** The levels at which the companion grows: egg, hatchling, fledgling, flyer, songbird. */
    private static final int[] STAGE_LEVELS = {1, 2, 4, 8, 14};

    /** What a goal of the day asks for. The order belongs to the list "goals" in strings.xml. */
    public enum Task {
        ONE_BIRD(1), THREE_KINDS(3), NEW_PLACE(1), KNOWN_KIND(1), TWO_BY_SOUND(2), NEW_KIND(1);

        public final int need;

        Task(int need) {
            this.need = need;
        }
    }

    /** The third goal changes from day to day. The first two are always the same. */
    private static final Task[] THIRD =
            {Task.NEW_PLACE, Task.KNOWN_KIND, Task.TWO_BY_SOUND, Task.NEW_KIND};

    /** @param have how much of it is done, never more than needed */
    public record Goal(Task task, int have) {
        public boolean isDone() {
            return have == task.need;
        }
    }

    /** A square of about one kilometre, in hundredths of a degree. */
    public record Place(long lat, long lng) {
        public static Place of(double lat, double lng) {
            return new Place(Math.round(lat * 100), Math.round(lng * 100));
        }

        public double south() {
            return (lat - 0.5) / 100;
        }

        public double north() {
            return (lat + 0.5) / 100;
        }

        public double west() {
            return (lng - 0.5) / 100;
        }

        public double east() {
            return (lng + 0.5) / 100;
        }
    }

    /**
     * @param kinds the codes of all birds in the collection
     * @param days  on how many days at least one bird was saved, in a row or not
     * @param goals the goals of today
     */
    public record State(int points, Set<String> kinds, Set<Place> places, int days,
            List<Goal> goals) {

        public int level() {
            int level = 1;
            while (points >= pointsFor(level + 1)) {
                level++;
            }
            return level;
        }

        /** How big the companion is, from 0 to 4. */
        public int stage() {
            int stage = 0;
            while (stage + 1 < STAGE_LEVELS.length && level() >= STAGE_LEVELS[stage + 1]) {
                stage++;
            }
            return stage;
        }

        public int pointsToNextLevel() {
            return pointsFor(level() + 1) - points;
        }

        /** How far this level is, from 0 to 100. */
        public int percentOfLevel() {
            int start = pointsFor(level());
            return (points - start) * 100 / (pointsFor(level() + 1) - start);
        }

        public int goalsDone() {
            return (int) goals.stream().filter(Goal::isDone).count();
        }
    }

    /**
     * What one more bird brought.
     *
     * @param goals  the goals of the day that it finished
     * @param badges the badges that it completed
     */
    public record Reward(int points, boolean isNewKind, boolean isNewPlace, List<Task> goals,
            List<Badge> badges, boolean isNewLevel, State after) {
    }

    private Game() {
    }

    /** How many points a level needs, from the beginning. */
    static int pointsFor(int level) {
        return LEVEL_STEP * level * (level - 1);
    }

    static List<Task> tasksOf(LocalDate day) {
        return List.of(Task.ONE_BIRD, Task.THREE_KINDS,
                THIRD[(int) Math.floorMod(day.toEpochDay(), (long) THIRD.length)]);
    }

    /** What happened on one day so far. */
    private static class Day {
        final LocalDate date;
        final Set<String> kinds = new HashSet<>();
        final Set<String> knownKinds = new HashSet<>();
        final Set<String> kindsBySound = new HashSet<>();
        int newKinds;
        int newPlaces;

        Day(LocalDate date) {
            this.date = date;
        }

        List<Goal> goals() {
            List<Goal> goals = new ArrayList<>();
            for (Task task : tasksOf(date)) {
                int have = switch (task) {
                    case ONE_BIRD, THREE_KINDS -> kinds.size();
                    case NEW_PLACE -> newPlaces;
                    case KNOWN_KIND -> knownKinds.size();
                    case TWO_BY_SOUND -> kindsBySound.size();
                    case NEW_KIND -> newKinds;
                };
                goals.add(new Goal(task, Math.min(have, task.need)));
            }
            return goals;
        }

        int points() {
            return GOAL * (int) goals().stream().filter(Goal::isDone).count();
        }
    }

    public static State play(List<Find> finds, LocalDate today, ZoneId zone) {
        List<Find> sorted = new ArrayList<>(finds);
        sorted.sort(Comparator.comparingLong(find -> find.timestamp));
        int points = 0;
        int days = 0;
        Set<String> kinds = new HashSet<>();
        Set<Place> places = new HashSet<>();
        List<Goal> goals = new Day(today).goals();
        Day day = null;
        for (Find find : sorted) {
            LocalDate date = Instant.ofEpochMilli(find.timestamp).atZone(zone).toLocalDate();
            if (day == null || !day.date.equals(date)) {
                points += day == null ? 0 : day.points();
                day = new Day(date);
                days++;
            }
            boolean firstToday = day.kinds.add(find.speciesCode);
            if (kinds.add(find.speciesCode)) {
                points += NEW_KIND;
                day.newKinds++;
            } else if (firstToday) {
                points += SEEN_AGAIN;
                day.knownKinds.add(find.speciesCode);
            }
            if (find.source == SightingSource.SOUND) {
                day.kindsBySound.add(find.speciesCode);
            }
            if (find.lat != null && find.lng != null && places.add(Place.of(find.lat, find.lng))) {
                points += NEW_PLACE;
                day.newPlaces++;
            }
            if (date.equals(today)) {
                goals = day.goals();
            }
        }
        points += day == null ? 0 : day.points();
        return new State(points, kinds, places, days, goals);
    }

    /** @param before all birds without {@code added} */
    public static Reward reward(List<Find> before, Find added, ZoneId zone) {
        LocalDate day = Instant.ofEpochMilli(added.timestamp).atZone(zone).toLocalDate();
        List<Find> all = new ArrayList<>(before);
        all.add(added);
        State old = play(before, day, zone);
        State now = play(all, day, zone);
        List<Task> goals = new ArrayList<>();
        for (int i = 0; i < now.goals.size(); i++) {
            if (now.goals.get(i).isDone() && !old.goals.get(i).isDone()) {
                goals.add(now.goals.get(i).task());
            }
        }
        List<Badge> badges = new ArrayList<>();
        for (Badge badge : Badge.values()) {
            if (badge.isEarned(now) && !badge.isEarned(old)) {
                badges.add(badge);
            }
        }
        return new Reward(now.points - old.points, now.kinds.size() > old.kinds.size(),
                now.places.size() > old.places.size(), goals, badges, now.level() > old.level(),
                now);
    }
}
