package satisfactory.models.dialaride.domain;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The travel time between every ordered pair of a dataset's locations, worked out once when the dataset
 * is decoded: the estimate from coordinates, and nothing from a location to itself.
 *
 * <p>Immutable once built; read from the solver's thread and from the threads that encode its best
 * solutions.
 */
public final class TravelTimes {

    /** The estimate's speed, as vehicle routing's. */
    public static final int AVERAGE_SPEED_KMPH = 50;
    private static final int TWICE_EARTH_RADIUS_IN_M = 2 * 6371000;

    private final Map<Location, Integer> index;
    private final long[][] seconds;

    private TravelTimes(Map<Location, Integer> index, long[][] seconds) {
        this.index = index;
        this.seconds = seconds;
    }

    /** The table over {@code locations}, every pair estimated. */
    public static TravelTimes of(Collection<Location> locations) {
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
        return new TravelTimes(new HashMap<>(index), seconds);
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
