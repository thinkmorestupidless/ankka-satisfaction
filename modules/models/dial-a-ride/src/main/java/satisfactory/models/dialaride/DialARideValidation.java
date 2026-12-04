package satisfactory.models.dialaride;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.spi.Issue;
import satisfactory.spi.IssueType;
import satisfactory.spi.IssueType.Severity;
import satisfactory.spi.ValidationResult;

final class DialARideValidation {

    static final List<IssueType> CATALOG = List.of(
            new IssueType("EmptyPlan", Severity.ERROR, "The plan has no rides to plan."),
            new IssueType("NoVehicles", Severity.ERROR, "The plan has rides but no vehicles."));

    private DialARideValidation() {
    }

    static ValidationResult validate(RidePlan plan) {
        List<Issue> issues = new ArrayList<>();
        if (plan.getRides().isEmpty()) {
            issues.add(new Issue("EmptyPlan", Severity.ERROR, Map.of()));
        } else if (plan.getVehicles().isEmpty()) {
            issues.add(new Issue("NoVehicles", Severity.ERROR, Map.of()));
        }
        return ValidationResult.of(issues);
    }
}
