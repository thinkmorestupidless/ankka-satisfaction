package satisfactory.models.dialaride.sample.scaladsl

// docs:start solve
import ai.timefold.solver.core.api.solver.SolverFactory
import ai.timefold.solver.core.config.solver.termination.TerminationConfig
import com.fasterxml.jackson.databind.JsonNode
import satisfactory.models.dialaride.DialARide
import satisfactory.models.dialaride.domain.RidePlan
import satisfactory.spi.{Json, ModelRuntime}

import java.time.Duration
import scala.jdk.CollectionConverters.*

/** Validates and plans a dial-a-ride dataset in memory, with no service and no database. */
object SolveInMemory:

  def plan(input: String, limit: Duration): JsonNode =
    val runtime      = ModelRuntime.of(DialARide.V1)
    val json         = Json.parse(input)
    val schemaErrors = runtime.validateInput(json).asScala // what the service answers 400 to
    require(schemaErrors.isEmpty, schemaErrors.mkString("; "))
    val problem    = runtime.problem(json, java.util.Map.of()).asInstanceOf[RidePlan]
    val validation = runtime.validate(problem) // the model's own issues, by code
    require(!validation.hasErrors, validation.issues().asScala.mkString("; "))
    val config =
      DialARide.V1.baseConfig().withTerminationConfig(TerminationConfig().withSpentLimit(limit))
    val solved = SolverFactory.create[RidePlan](config).buildSolver().solve(problem)
    runtime.encode(solved) // the output: routes, each ride's vehicle, arrival times
// docs:end solve
