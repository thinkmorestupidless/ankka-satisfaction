package satisfactory.models.dialaride.domain;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The travel time between every ordered pair of a dataset's locations, worked out once when the dataset
 * is decoded: the time the dataset gives for exactly that ordered pair, else the estimate from
 * coordinates; nothing from a location to itself.
 *
 * <p>Immutable once built; read from the solver's thread and from the threads that encode its best
 * solutions.
 */
public final class TravelTimes {

    /** The estimate's speed, as vehicle routing's. */
    public static final int AVERAGE_SPEED_KMPH = 50;
    private static final int TWICE_EARTH_RADIUS_IN_M = 2 * 6371000;

    /** A travel time the dataset gives: from one location to another, that direction only. */
    public record Given(Location from, Location to, Duration duration) {
    }

    private final Map<Location, Integer> index;
    private final long[][] seconds;
    private final List<Given> given;

    private TravelTimes(Map<Location, Integer> index, long[][] seconds, List<Given> given) {
        this.index = index;
        this.seconds = seconds;
        this.given = given;
    }

    /** The table over {@code locations}, every pair estimated. */
    public static TravelTimes of(Collection<Location> locations) {
        return of(locations, List.of());
    }

    /**
     * The table over {@code locations}: each pair in {@code given} whose two locations are among them takes
     * its given time (the first, when a pair is given twice); every other pair is estimated. A location to
     * itself is always zero.
     */
    public static TravelTimes of(Collection<Location> locations, List<Given> given) {
        Map<Location, Integer> index = new LinkedHashMap<>();
        for (Location l : locations) {
            index.putIfAbsent(l, index.size());
        }
        Location[] byIndex = index.keySet().toArray(new Location[0]);
        long[][] seconds = new long[byIndex.length][byIndex.length];
        for (int from = 0; from < byIndex.length; from++) {
            for (int to = 0; to < byIndex.length; to++) {
                seconds[from][to] = from == to ? 0 : estimate(byIndex[from], byIndex[to]);
            }
        }
        Set<List<Integer>> set = new HashSet<>();
        for (Given g : given) {
            Integer from = index.get(g.from());
            Integer to = index.get(g.to());
            if (from != null && to != null && !from.equals(to) && set.add(List.of(from, to))) {
                seconds[from][to] = g.duration().getSeconds();
            }
        }
        return new TravelTimes(new HashMap<>(index), seconds, List.copyOf(given));
    }

    /** The travel times the dataset gave, as it gave them. */
    public List<Given> given() {
        return given;
    }

    /** The index of a location this table was built over. */
    public int indexOf(Location location) {
        Integer i = index.get(location);
        if (i == null) {
            throw new IllegalArgumentException("not a location of this dataset: " + location);
        }
        return i;
    }

    public boolean contains(Location location) {
        return index.containsKey(location);
    }

    public long seconds(int from, int to) {
        return seconds[from][to];
    }

    public long seconds(Location from, Location to) {
        return seconds[indexOf(from)][indexOf(to)];
    }

    /** Great-circle distance driven at {@value #AVERAGE_SPEED_KMPH} km/h, in whole seconds; zero to itself. */
    public static long estimate(Location from, Location to) {
        if (from.equals(to)) {
            return 0L;
        }
        double[] a = cartesian(from);
        double[] b = cartesian(to);
        double dX = a[0] - b[0];
        double dY = a[1] - b[1];
        double dZ = a[2] - b[2];
        long meters = Math.round(TWICE_EARTH_RADIUS_IN_M * Math.asin(Math.sqrt(dX * dX + dY * dY + dZ * dZ)));
        return Math.round((double) meters / AVERAGE_SPEED_KMPH * 3.6);
    }

    private static double[] cartesian(Location location) {
        double lat = Math.toRadians(location.latitude());
        double lon = Math.toRadians(location.longitude());
        return new double[] { 0.5 * Math.cos(lat) * Math.sin(lon), 0.5 * Math.cos(lat) * Math.cos(lon), 0.5 * Math.sin(lat) };
    }
}
