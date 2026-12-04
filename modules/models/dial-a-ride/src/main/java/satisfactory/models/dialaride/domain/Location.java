package satisfactory.models.dialaride.domain;

/** A point as {@code [latitude, longitude]}. Two locations are the same when their coordinates are exactly equal. */
public record Location(double latitude, double longitude) {

    @Override
    public String toString() {
        return "[" + latitude + ", " + longitude + "]";
    }
}
