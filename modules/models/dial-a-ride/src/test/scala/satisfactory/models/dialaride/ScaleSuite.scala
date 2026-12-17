package satisfactory.models.dialaride

import com.fasterxml.jackson.databind.node.{ArrayNode, ObjectNode}
import satisfactory.models.dialaride.Fixtures.*
import satisfactory.models.dialaride.domain.RidePlan

import java.time.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/**
 * SC-001 to SC-003, measured on one thread for the time each names. These, and the routes scenario
 * that solves the demo, are the only tests that end on the clock (research R9).
 */
class ScaleSuite extends munit.FunSuite:

  override val munitTimeout = 5.minutes

  private def assertFeasible(
      input: com.fasterxml.jackson.databind.JsonNode,
      plan: RidePlan,
      what: String
  ): Unit =
    assert(feasible(plan), s"$what: ${runtime.score(plan).score()}")
    val report = check(input, plan)
    assertEquals(report.structure, Nil, what)
    assertEquals(report.hard, Nil, what)

  private def unassigned(plan: RidePlan): Set[String] =
    encode(plan)
      .get("rides")
      .elements()
      .asScala
      .filter(_.get("vehicle").isNull)
      .map(_.get("id").asText())
      .toSet

  test(
    "SC-001: the demo as delivered is feasible with every ride assigned in its recommended time, ten runs"
  ) {
    val demo  = model.demoData().asScala.find(_.id() == "LANCHESTER").get
    val input = demo.input().get()
    val limit = Duration.parse(demo.config().get("spentLimit"))
    (1L to 10L).foreach { seed =>
      val plan = solveFor(input, limit, seed = seed)
      assertFeasible(input, plan, s"run $seed")
      assertEquals(unassigned(plan), Set.empty[String], s"run $seed")
    }
  }

  private lazy val (large, largePlan) =
    val (vs, rs) = generated(vehicles = 8, rides = 200, seed = 61L)
    val input    = dataset(vs, rs)
    (input, solveFor(input, Duration.ofSeconds(10)))

  test("SC-002: 200 rides and 8 vehicles are feasible in 10 seconds") {
    assertFeasible(large, largePlan, "200 rides")
    assertEquals(unassigned(largePlan), Set.empty[String])
  }

  test(
    "SC-003: 20 rides added to it, every earlier ride committed, feasible with every committed ride assigned in 5 seconds"
  ) {
    val output = encode(largePlan).deepCopy[ObjectNode]()
    output
      .get("rides")
      .elements()
      .asScala
      .foreach(_.asInstanceOf[ObjectNode].put("committed", true))
    val (_, more) = generated(vehicles = 0, rides = 20, seed = 62L, idPrefix = "new")
    output
      .get("rides")
      .asInstanceOf[ArrayNode]
      .addAll(dataset(Nil, more).get("rides").asInstanceOf[ArrayNode])
    val plan = solveFor(output, Duration.ofSeconds(5), continuation = true)
    assertFeasible(output, plan, "continued")
    assertEquals(
      unassigned(plan).filterNot(_.startsWith("new")),
      Set.empty[String],
      "every committed ride is assigned"
    )
  }
