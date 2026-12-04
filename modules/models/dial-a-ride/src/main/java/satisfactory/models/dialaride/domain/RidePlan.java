package satisfactory.models.dialaride.domain;

import java.util.List;

import ai.timefold.solver.core.api.domain.solution.ConstraintWeightOverrides;
import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.ProblemFactProperty;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.score.HardMediumSoftScore;

@PlanningSolution
public class RidePlan {

    @PlanningEntityCollectionProperty
    private List<Vehicle> vehicles;

    /** Every ride's pickup and drop-off, in the rides' order. */
    @PlanningEntityCollectionProperty
    @ValueRangeProvider
    private List<Stop> stops;

    @ProblemFactCollectionProperty
    private List<Ride> rides;

    @ProblemFactProperty
    private TravelTimes travelTimes;

    @PlanningScore
    private HardMediumSoftScore score;

    private ConstraintWeightOverrides<HardMediumSoftScore> constraintWeightOverrides;

    private InputProblems inputProblems = new InputProblems();

    public RidePlan() {
    }

    public RidePlan(List<Vehicle> vehicles, List<Stop> stops, List<Ride> rides, TravelTimes travelTimes) {
        this.vehicles = vehicles;
        this.stops = stops;
        this.rides = rides;
        this.travelTimes = travelTimes;
    }

    public List<Vehicle> getVehicles() {
        return vehicles;
    }

    public List<Stop> getStops() {
        return stops;
    }

    public List<Ride> getRides() {
        return rides;
    }

    public TravelTimes getTravelTimes() {
        return travelTimes;
    }

    public HardMediumSoftScore getScore() {
        return score;
    }

    public void setScore(HardMediumSoftScore score) {
        this.score = score;
    }

    /** What decoding found in the input; empty for a plan built in code. */
    public InputProblems getInputProblems() {
        return inputProblems;
    }

    public void setInputProblems(InputProblems inputProblems) {
        this.inputProblems = inputProblems;
    }

    public ConstraintWeightOverrides<HardMediumSoftScore> getConstraintWeightOverrides() {
        return constraintWeightOverrides;
    }

    public void setConstraintWeightOverrides(ConstraintWeightOverrides<HardMediumSoftScore> constraintWeightOverrides) {
        this.constraintWeightOverrides = constraintWeightOverrides;
    }
}
