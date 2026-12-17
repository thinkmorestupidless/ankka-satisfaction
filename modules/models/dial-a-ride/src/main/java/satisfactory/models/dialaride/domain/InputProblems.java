package satisfactory.models.dialaride.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What decoding found in the input that validation reports: the structure of the given routes and the
 * given travel times, which the decoded plan no longer shows. Carried by the plan it was found in; the
 * solution cloner copies the reference, so every clone of the plan reports the same.
 */
public final class InputProblems {
    public final List<String[]> unknownRides = new ArrayList<>();
    public final Set<String> dropOffsBeforePickups = new LinkedHashSet<>();
    public final Set<String> splitRides = new LinkedHashSet<>();
    public final List<TravelTimes.Given> negativeTravelTimes = new ArrayList<>();
    public final List<TravelTimes.Given> unknownTravelTimeLocations = new ArrayList<>();
    public final List<TravelTimes.Given> duplicateTravelTimes = new ArrayList<>();
}
