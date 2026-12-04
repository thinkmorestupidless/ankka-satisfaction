package satisfactory.models.dialaride.sample.scaladsl

// docs:start solve
import ai.timefold.solver.core.api.solver.SolverFactory
import ai.timefold.solver.core.config.solver.termination.TerminationConfig
import com.fasterxml.jackson.databind.JsonNode
import satisfactory.models.dialaride.DialARide
import satisfactory.models.dialaride.domain.RidePlan
import satisfactory.spi.{Json, ModelRuntime}

import java.time.Duration

/** Plans a dial-a-ride dataset in memory, with no service and no database. */
object SolveInMemory:

  def plan(input: String, limit: Duration): JsonNode =
    val runtime = ModelRuntime.of(DialARide.V1)
    val problem = runtime.problem(Json.parse(input), java.util.Map.of()).asInstanceOf[RidePlan]
    val config =
      DialARide.V1.baseConfig().withTerminationConfig(TerminationConfig().withSpentLimit(limit))
    val solved = SolverFactory.create[RidePlan](config).buildSolver().solve(problem)
    runtime.encode(solved) // the output: routes, each ride's vehicle, arrival times
// docs:end solve
