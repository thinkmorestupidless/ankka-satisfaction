package satisfactory.models.dialaride;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import satisfactory.models.dialaride.domain.Ride;
import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.models.dialaride.domain.Vehicle;
import satisfactory.spi.Issue;
import satisfactory.spi.IssueType;
import satisfactory.spi.IssueType.Severity;
import satisfactory.spi.ValidationResult;

final class DialARideValidation {

    static final List<IssueType> CATALOG = List.of(
            new IssueType("EmptyPlan", Severity.ERROR, "The plan has no rides to plan."),
            new IssueType("NoVehicles", Severity.ERROR, "The plan has rides but no vehicles."),
            new IssueType("PinnedRideWithoutVehicle", Severity.ERROR,
                    "A pinned ride names a vehicle the plan does not have, or names none and is on no route."));

    private DialARideValidation() {
    }

    private static Map<String, String> ride(Ride r) {
        return Map.of("ride", r.getId());
    }

    static ValidationResult validate(RidePlan plan) {
        List<Issue> issues = new ArrayList<>();
        if (plan.getRides().isEmpty()) {
            issues.add(new Issue("EmptyPlan", Severity.ERROR, Map.of()));
        } else if (plan.getVehicles().isEmpty()) {
            issues.add(new Issue("NoVehicles", Severity.ERROR, Map.of()));
        }
        Set<String> vehicleIds = new HashSet<>();
        for (Vehicle v : plan.getVehicles()) {
            vehicleIds.add(v.getId());
        }
        for (Ride r : plan.getRides()) {
            if (r.isPinned() && (r.getPinnedVehicle() == null || !vehicleIds.contains(r.getPinnedVehicle()))) {
                issues.add(new Issue("PinnedRideWithoutVehicle", Severity.ERROR, ride(r)));
            }
        }
        return ValidationResult.of(issues);
    }
}
