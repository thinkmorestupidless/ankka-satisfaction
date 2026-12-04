package satisfactory.models.dialaride

import satisfactory.models.dialaride.Fixtures.*
import satisfactory.models.dialaride.domain.RidePlan
import satisfactory.spi.Json

import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/** The model's round trips and its demo: tests that are not scenarios. */
class ModelSuite extends munit.FunSuite:

  override val munitTimeout = 2.minutes

  private def demo = model.demoData().get(0).input().get()

  test("demo data is deterministic, valid against its schema, and valid for the model") {
    assertEquals(Json.string(demo), Json.string(model.demoData().get(0).input().get()))
    assertEquals(runtime.validateInput(demo).asScala.toList, Nil)
    assertEquals(runtime.validate(problem(demo)).status(), "OK")
  }

  test("an input decodes and encodes back to itself") {
    assertEquals(Json.string(model.encodeSolution(model.decodeProblem(demo))), Json.string(demo))
  }

  test("the base configuration sets no termination") {
    assertEquals(model.baseConfig().getTerminationConfig(), null)
  }

  test("an output decodes to the same plan, its routes the starting point") {
    val (vs, rs) = generated(vehicles = 2, rides = 8, seed = 21L)
    val input    = dataset(vs, rs)
    val solved   = solveSteps(input, moves = 20000L)
    val output   = encode(solved)
    val resumed  = runtime.solution(output, weightsOf(Map.empty)).asInstanceOf[RidePlan]
    assertEquals(runtime.score(resumed).score(), runtime.score(solved).score())
    assertEquals(Json.string(encode(resumed)), Json.string(output))
    val asProblem = problem(output)
    assertEquals(runtime.score(asProblem).score(), runtime.score(solved).score(), "a problem keeps its routes too")
  }
