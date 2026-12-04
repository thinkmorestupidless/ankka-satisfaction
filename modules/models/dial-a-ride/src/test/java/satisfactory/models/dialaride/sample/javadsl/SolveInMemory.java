package satisfactory.models.dialaride.sample.javadsl;

// docs:start solve
import ai.timefold.solver.core.api.solver.SolverFactory;
import ai.timefold.solver.core.config.solver.termination.TerminationConfig;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import satisfactory.models.dialaride.DialARide;
import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.spi.InvalidDataset;
import satisfactory.spi.Json;
import satisfactory.spi.ModelRuntime;

/** Plans a dial-a-ride dataset in memory, with no service and no database. */
public final class SolveInMemory {

    public static JsonNode plan(String input, Duration limit) throws InvalidDataset {
        var runtime = ModelRuntime.of(DialARide.V1);
        var problem = (RidePlan) runtime.problem(Json.parse(input), Map.of());
        var config = DialARide.V1.baseConfig()
                .withTerminationConfig(new TerminationConfig().withSpentLimit(limit));
        RidePlan solved = SolverFactory.<RidePlan>create(config).buildSolver().solve(problem);
        return runtime.encode(solved); // the output: routes, each ride's vehicle, arrival times
    }
}
// docs:end solve
