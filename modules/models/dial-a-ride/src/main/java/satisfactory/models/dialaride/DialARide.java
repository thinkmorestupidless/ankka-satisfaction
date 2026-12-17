package satisfactory.models.dialaride;

import java.util.List;

import ai.timefold.solver.core.api.domain.solution.ConstraintWeightOverrides;
import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.config.constructionheuristic.ConstructionHeuristicPhaseConfig;
import ai.timefold.solver.core.config.localsearch.LocalSearchPhaseConfig;
import ai.timefold.solver.core.config.localsearch.decider.acceptor.LocalSearchAcceptorConfig;
import ai.timefold.solver.core.config.localsearch.decider.forager.LocalSearchForagerConfig;
import ai.timefold.solver.core.config.solver.SolverConfig;

import com.fasterxml.jackson.databind.JsonNode;

import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.models.dialaride.domain.Stop;
import satisfactory.models.dialaride.domain.Vehicle;
import satisfactory.models.dialaride.solver.DialARideConstraintProvider;
import satisfactory.spi.ConstraintInfo;
import satisfactory.spi.ConstraintInfo.Level;
import satisfactory.spi.DemoDataset;
import satisfactory.spi.InvalidDataset;
import satisfactory.spi.IssueType;
import satisfactory.spi.JsonSchema;
import satisfactory.spi.Maturity;
import satisfactory.spi.MetricInfo;
import satisfactory.spi.ModelInfo;
import satisfactory.spi.ModelKey;
import satisfactory.spi.PatchPath;
import satisfactory.spi.ScoreCodec;
import satisfactory.spi.SolverModel;
import satisfactory.spi.ValidationResult;

/**
 * Dial-a-ride, {@code v1}: rides that are each a pickup and a drop-off on one vehicle, within seats, time
 * windows, ride limits and shifts. One list variable of stops per vehicle, and a route derived from it
 * (research R1); hard/medium/soft.
 */
public final class DialARide implements SolverModel<RidePlan, HardMediumSoftScore> {

    public static final DialARide V1 = new DialARide();

    static final List<ConstraintInfo> CONSTRAINTS = List.of(
            new ConstraintInfo("vehicleSeats", "vehicleSeats",
                    "A vehicle carries more people than its seats; penalised per person over, on each leg.", Level.HARD, 1),
            new ConstraintInfo("stopEndsAfterTimeWindow", "stopEndsAfterTimeWindow",
                    "A stop ends after its time window closes; penalised per minute late.", Level.HARD, 1),
            new ConstraintInfo("rideLongerThanLimit", "rideLongerThanLimit",
                    "A ride lasts longer than its ride limit; penalised per minute over.", Level.HARD, 1),
            new ConstraintInfo("routeEndsAfterShift", "routeEndsAfterShift",
                    "A route returns to its depot after its shift ends; penalised per minute over.", Level.HARD, 1),
            new ConstraintInfo("committedRideUnassigned", "committedRideUnassigned",
                    "A committed ride is on no route; penalised per ride.", Level.HARD, 1),
            new ConstraintInfo("pinnedRideMoved", "pinnedRideMoved",
                    "A pinned ride is assigned to a vehicle other than the one it is pinned to; penalised per ride.", Level.HARD, 1),
            new ConstraintInfo("unassignedRide", "unassignedRide",
                    "A ride that is not committed is on no route; penalised per person.", Level.MEDIUM, 1),
            new ConstraintInfo("minimizeVehiclesUsed", "minimizeVehiclesUsed",
                    "Each vehicle with at least one ride; the default weighs one as an hour of driving.", Level.SOFT, 3600),
            new ConstraintInfo("minimizeTravelTime", "minimizeTravelTime",
                    "Driving time across every route, each return included, in seconds.", Level.SOFT, 1),
            new ConstraintInfo("minimizeRideTimeOverDirect", "minimizeRideTimeOverDirect",
                    "Each ride's time beyond its direct travel time, in person-seconds.", Level.SOFT, 1),
            new ConstraintInfo("minimizeDeviationFromPreferredTime", "minimizeDeviationFromPreferredTime",
                    "How far each stop with a preferred time starts from it, in person-seconds.", Level.SOFT, 1));

    private static final ScoreCodec<HardMediumSoftScore> SCORE = new ScoreCodec<>() {
        @Override
        public HardMediumSoftScore parse(String text) {
            return HardMediumSoftScore.parseScore(text);
        }

        @Override
        public HardMediumSoftScore weight(Level level, long weight) {
            return switch (level) {
                case HARD -> HardMediumSoftScore.ofHard(weight);
                case MEDIUM -> HardMediumSoftScore.ofMedium(weight);
                case SOFT -> HardMediumSoftScore.ofSoft(weight);
            };
        }
    };

    private final JsonSchema input = JsonSchema.resource(DialARide.class, "/satisfactory/models/dialaride/input.schema.json");
    private final JsonSchema output = JsonSchema.resource(DialARide.class, "/satisfactory/models/dialaride/output.schema.json");

    private DialARide() {
    }

    @Override
    public ModelKey key() {
        return new ModelKey("dial-a-ride", "v1", "ride-plans");
    }

    @Override
    public Maturity maturity() {
        return Maturity.PREVIEW;
    }

    @Override
    public ModelInfo info() {
        return new ModelInfo("Dial-a-Ride",
                "Plan vehicles' routes from rides people ask for: each ride's pickup and drop-off on one vehicle, pickup "
                        + "first, within the seats, the time windows, the ride limits and the shifts, trading passengers' "
                        + "time against the vehicles and the driving it takes.",
                List.of("time windows", "capacities", "pinning", "real-time planning", "weights"));
    }

    @Override
    public JsonSchema inputSchema() {
        return input;
    }

    @Override
    public JsonSchema outputSchema() {
        return output;
    }

    @Override
    public List<PatchPath> patchPaths() {
        return List.of(new PatchPath("/vehicles", "id"), new PatchPath("/rides", "id"));
    }

    @Override
    public List<ConstraintInfo> constraints() {
        return CONSTRAINTS;
    }

    @Override
    public List<MetricInfo> kpiDescriptors() {
        return DialARideMetrics.KPIS;
    }

    @Override
    public List<MetricInfo> inputMetricDescriptors() {
        return DialARideMetrics.INPUT;
    }

    @Override
    public List<IssueType> validationIssueTypes() {
        return DialARideValidation.CATALOG;
    }

    @Override
    public List<DemoDataset> demoData() {
        return DemoData.ALL;
    }

    /**
     * The domain, the constraints and the search; no termination (a request brings it). Local search is
     * value tabu rather than Timefold's default late acceptance: moving a stranded drop-off changes no score,
     * so the default wanders a plateau and never takes the worse step that frees a seat for a new ride
     * (research, found during implementation).
     */
    @Override
    public SolverConfig baseConfig() {
        return new SolverConfig()
                .withSolutionClass(RidePlan.class)
                .withEntityClasses(Vehicle.class, Stop.class)
                .withConstraintProviderClass(DialARideConstraintProvider.class)
                .withPhases(new ConstructionHeuristicPhaseConfig(),
                        new LocalSearchPhaseConfig()
                                .withAcceptorConfig(new LocalSearchAcceptorConfig().withValueTabuSize(7))
                                .withForagerConfig(new LocalSearchForagerConfig().withAcceptedCountLimit(1000)));
    }

    @Override
    public ScoreCodec<HardMediumSoftScore> scoreCodec() {
        return SCORE;
    }

    @Override
    public RidePlan decodeProblem(JsonNode modelInput) throws InvalidDataset {
        return DialARideCodecs.decode(modelInput, false);
    }

    @Override
    public RidePlan decodeSolution(JsonNode modelOutput) throws InvalidDataset {
        return DialARideCodecs.decode(modelOutput, true);
    }

    @Override
    public JsonNode encodeSolution(RidePlan solution) {
        return DialARideCodecs.encode(solution);
    }

    @Override
    public ValidationResult validate(RidePlan problem) {
        return DialARideValidation.validate(problem);
    }

    @Override
    public JsonNode inputMetrics(RidePlan problem) {
        return DialARideMetrics.input(problem);
    }

    @Override
    public JsonNode kpis(RidePlan solution) {
        return DialARideMetrics.kpis(solution);
    }

    @Override
    public void setWeights(RidePlan solution, ConstraintWeightOverrides<HardMediumSoftScore> overrides) {
        solution.setConstraintWeightOverrides(overrides);
    }

    @Override
    public HardMediumSoftScore score(RidePlan solution) {
        return solution.getScore();
    }
}
