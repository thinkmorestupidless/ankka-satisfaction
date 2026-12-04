package satisfactory.models.dialaride

import com.fasterxml.jackson.databind.JsonNode
import satisfactory.models.dialaride.Fixtures.*

import java.time.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/**
 * features/dial-a-ride/travel-times.feature: one test per scenario, and per example of the outline.
 * `RouteCheck` recomputes every arrival with its own copy of the travel time rule.
 */
class TravelTimesSuite extends munit.FunSuite:

  override val munitTimeout = 3.minutes

  private val a = (54.830, -1.750)
  private val b = (54.832, -1.748) // a few hundred metres from a
  private val c = (54.860, -1.700)

  /** Every leg of every route, as (from, to, seconds driven), read from the output alone. */
  private def legs(input: JsonNode, output: JsonNode): List[(Loc, Loc, Long)] =
    def loc(n: JsonNode): Loc = (n.get(0).asDouble(), n.get(1).asDouble())
    val rides  = input.get("rides").elements().asScala.map(r => r.get("id").asText() -> r).toMap
    val report = RouteCheck(input, output)
    report.routes.flatMap { r =>
      val depot = loc(
        output
          .get("vehicles")
          .elements()
          .asScala
          .find(_.get("id").asText() == r.vehicle)
          .get
          .get("depot")
      )
      val places = r.stops.map(s =>
        loc(rides(s.ride).get(if s.kind == "PICKUP" then "pickup" else "dropOff").get("location"))
      )
      val starts = depot :: places
      val leaves = r.leave :: r.stops.map(_.end)
      r.stops.indices.map(i => (starts(i), places(i), r.stops(i).arrival - leaves(i))).toList
    }

  private def solvedLegs(input: JsonNode) =
    val plan   = solveSteps(input)
    val output = encode(plan)
    assertEquals(
      RouteCheck(input, output).structure,
      Nil,
      "every arrival is the one the rule gives"
    )
    assert(feasible(plan), runtime.score(plan).score())
    legs(input, output)

  test("a dataset with travel times is planned by them") {
    val input = dataset(
      Seq(V("bus-1", depot = a)),
      Seq(R("r1", S(a, at(8), at(8, 10)), S(b, at(8), at(9, 30)))),
      Seq(TT(a, b, Duration.ofMinutes(40)))
    )
    assert(solvedLegs(input).contains((a, b, 2400L)), "the near pair is forty minutes apart")
  }

  test("a dataset without travel times is planned by estimate") {
    val input = dataset(
      Seq(V("bus-1", depot = a)),
      Seq(R("r1", S(a, at(8), at(8, 10)), S(c, at(8), at(9, 30))))
    )
    assert(solvedLegs(input).contains((a, c, RouteCheck.estimate(a, c))))
  }

  test("travel times may differ by direction") {
    val input = dataset(
      Seq(V("bus-1", depot = a)),
      Seq(
        R("out", S(a, at(8), at(8, 10)), S(c, at(8), at(10))),
        R("back", S(c, at(11), at(11, 10)), S(a, at(11), at(13)))
      ),
      Seq(TT(a, c, Duration.ofMinutes(30)), TT(c, a, Duration.ofMinutes(5)))
    )
    val all = solvedLegs(input)
    assert(all.contains((a, c, 1800L)), all.toString)
    assert(all.contains((c, a, 300L)), all.toString)
  }

  test("a pair of locations with no travel time is planned by estimate") {
    val input = dataset(
      Seq(V("bus-1", depot = a)),
      Seq(
        R("given", S(a, at(8), at(8, 10)), S(b, at(8), at(9, 30))),
        R("estimated", S(b, at(11), at(11, 10)), S(c, at(11), at(13)))
      ),
      Seq(TT(a, b, Duration.ofMinutes(40)))
    )
    val all = solvedLegs(input)
    assert(all.contains((a, b, 2400L)), all.toString)
    assert(all.contains((b, c, RouteCheck.estimate(b, c))), all.toString)
  }

  private val outline = "travel times that cannot be used are a validation error"
  private val oneRide = Seq(R("r1", S(a), S(b)))

  for (thatAre, issue, times) <- Seq(
      ("negative", "TravelTimeNegative", Seq(TT(a, b, Duration.ofMinutes(-5)))),
      (
        "naming a location the dataset does not have",
        "TravelTimeUnknownLocation",
        Seq(TT(a, (10.0, 10.0), Duration.ofMinutes(5)))
      ),
      (
        "given twice for one pair and direction",
        "TravelTimeDuplicate",
        Seq(TT(a, b, Duration.ofMinutes(5)), TT(a, b, Duration.ofMinutes(6)))
      )
    )
  do
    test(s"$outline: $thatAre") {
      val input = dataset(Seq(V("bus-1")), oneRide, times)
      assertEquals(runtime.validateInput(input).asScala.toList, Nil, "the schema accepts it")
      val result = runtime.validate(problem(input))
      assertEquals(result.status(), "ERRORS")
      assertEquals(result.issues().asScala.map(_.code()).toList, List(issue))
    }

  test(
    "what decoding found is reported for a solver's clone of the plan, not only the decoded plan"
  ) {
    val input = dataset(
      Seq(V("bus-1")),
      oneRide,
      Seq(TT(a, b, Duration.ofMinutes(5)), TT(a, b, Duration.ofMinutes(6)))
    )
    val clone = solve(problem(input), moves = 200L, seed = 1L)
    assert(clone ne problem(input))
    assertEquals(
      runtime.validate(clone).issues().asScala.map(_.code()).toList,
      List("TravelTimeDuplicate")
    )
  }
