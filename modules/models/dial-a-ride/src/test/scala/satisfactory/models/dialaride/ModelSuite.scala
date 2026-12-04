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
    assertEquals(
      runtime.score(asProblem).score(),
      runtime.score(solved).score(),
      "a problem keeps its routes too"
    )
  }

  test("an output with a pinned ride left unassigned is a valid input") {
    val a = (54.83, -1.75)
    val b = (54.86, -1.70)
    // The pinned ride is on bus-1's route, and a ride of more people at the same time takes its place.
    val input = dataset(
      Seq(
        V("bus-1", seats = 4, depot = a, route = List("pinned" -> "PICKUP", "pinned" -> "DROP_OFF"))
      ),
      Seq(
        R("pinned", S(a, at(8), at(8, 5)), S(b, at(8), at(8, 20)), people = 2, pinned = true),
        R("four", S(a, at(8), at(8, 5)), S(b, at(8), at(8, 20)), people = 4)
      )
    )
    val output = encode(continueSteps(input))
    val pinned = output.get("rides").get(0)
    assert(pinned.get("vehicle").isNull, output.toString)
    assertEquals(pinned.get("pinnedVehicle").asText(), "bus-1")
    assertEquals(runtime.validateInput(output).asScala.toList, Nil)
    assertEquals(runtime.validate(problem(output)).status(), "OK")
  }

  test("the KPI node holds no ride or route body") {
    val k = kpis(solveSteps(demo, moves = 5000L))
    k.fields().asScala.foreach { e =>
      assert(e.getValue.isNumber, s"${e.getKey} is ${e.getValue.getNodeType}")
    }
  }

  test(
    "what decoding found is reported for a solver's clone of the plan, not only the decoded plan"
  ) {
    val (a, b) = ((54.83, -1.75), (54.86, -1.70))
    val input = dataset(
      Seq(V("bus-1")),
      Seq(R("r1", S(a), S(b))),
      Seq(TT(a, b, java.time.Duration.ofMinutes(5)), TT(a, b, java.time.Duration.ofMinutes(6)))
    )
    val decoded = problem(input)
    val clone   = solve(decoded, moves = 200L, seed = 1L)
    assert(clone ne decoded, "the solver returns its own clone")
    assertEquals(
      runtime.validate(clone).issues().asScala.map(_.code()).toList,
      List("TravelTimeDuplicate")
    )
  }
