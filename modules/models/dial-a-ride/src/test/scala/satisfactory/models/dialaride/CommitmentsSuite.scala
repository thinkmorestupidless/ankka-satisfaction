package satisfactory.models.dialaride

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.{ArrayNode, ObjectNode}
import satisfactory.models.dialaride.Fixtures.*
import satisfactory.models.dialaride.domain.RidePlan
import satisfactory.spi.Json

import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/**
 * features/dial-a-ride/commitments.feature: one test per scenario, named by its title. Rides are
 * added to the output JSON as a patch would add them; patching itself is the service's.
 */
class CommitmentsSuite extends munit.FunSuite:

  override val munitTimeout = 3.minutes

  private def rides(json: JsonNode): List[ObjectNode] =
    json.get("rides").elements().asScala.map(_.asInstanceOf[ObjectNode]).toList

  private def vehicleOf(json: JsonNode): Map[String, Option[String]] =
    rides(json)
      .map(r =>
        r.get("id").asText() -> Option(r.get("vehicle")).filterNot(_.isNull).map(_.asText())
      )
      .toMap

  /**
   * The output of a solve, with `added` appended to its rides and `change` applied to every ride
   * already there.
   */
  private def continued(
      output: JsonNode,
      added: Seq[R],
      change: ObjectNode => Unit = _ => ()
  ): JsonNode =
    val copy = output.deepCopy[ObjectNode]()
    rides(copy).foreach(change)
    val extra = dataset(Nil, added).get("rides").asInstanceOf[ArrayNode]
    copy.get("rides").asInstanceOf[ArrayNode].addAll(extra)
    copy

  private def solvedGenerated(): (JsonNode, RidePlan) =
    val (vs, rs) = generated(vehicles = 3, rides = 15, seed = 31L)
    val input    = dataset(vs, rs)
    (input, solveSteps(input, moves = 20000L))

  // Two vehicles: bus-1 starts where the rides start and has 4 seats; bus-2 starts further away and has 2.
  private val a = (54.83, -1.75)
  private val b = (54.86, -1.70)
  private val twoBuses =
    Seq(V("bus-1", seats = 4, depot = a), V("bus-2", seats = 2, depot = (54.80, -1.70)))
  // Windows too narrow for one bus to make both rides in turn: together they need 6 seats.
  private val couple = R("couple", S(a, at(8), at(8, 5)), S(b, at(8), at(8, 20)), people = 2)
  private val four   = R("four", S(a, at(8), at(8, 5)), S(b, at(8), at(8, 20)), people = 4)
  private def solvedCouple(): JsonNode =
    val plan = solveSteps(dataset(twoBuses, Seq(couple)), moves = 20000L)
    val out  = encode(plan)
    assertEquals(vehicleOf(out)("couple"), Some("bus-1"), "the couple starts on the nearer bus")
    out

  test("the output of a solve is accepted unchanged as an input") {
    val (_, solved) = solvedGenerated()
    val output      = encode(solved)
    assertEquals(runtime.validateInput(output).asScala.toList, Nil)
    val again = problem(output)
    assertEquals(runtime.validate(again).status(), "OK")
    assertEquals(vehicleOf(encode(again)), vehicleOf(output))
  }

  test("rides added to a solved dataset are planned around the rides already there") {
    val (_, solved) = solvedGenerated()
    val output      = encode(solved)
    val (_, more)   = generated(vehicles = 0, rides = 5, seed = 32L, idPrefix = "new")
    val input       = continued(output, more)
    val plan        = continueSteps(input, moves = 20000L)
    assert(feasible(plan), runtime.score(plan).score())
    assertEquals(check(input, plan).structure, Nil)
    assert(kpis(plan).has("disruptionPercentage"), kpis(plan).toString)
  }

  test("a committed ride is never left unassigned") {
    // One bus of 4 seats and four rides of one person, one after another.
    val bus = Seq(V("bus-1", seats = 4))
    val single = (1 to 4).map(i =>
      R(s"c$i", S(a, at(7 + 2 * i), at(7 + 2 * i, 5)), S(b, at(7 + 2 * i), at(7 + 2 * i, 20)))
    )
    val output = encode(solveSteps(dataset(bus, single), moves = 20000L))
    assertEquals(vehicleOf(output).values.flatten.size, 4)
    // Rides of four people at the same times, too close to share the bus with them in turn: each is
    // worth more than the ride it would push out.
    val crowd = single.map(r => r.copy(id = r.id.replace("c", "n"), people = 4))
    val input = continued(output, crowd, _.put("committed", true))
    val plan  = continueSteps(input, moves = 20000L)
    val after = vehicleOf(encode(plan))
    single.foreach(r => assert(after(r.id).isDefined, s"committed ${r.id} is assigned"))
    assertEquals(after.collect { case (id, None) => id }.toSet, crowd.map(_.id).toSet)
  }

  test("a solution that leaves a committed ride unassigned is not feasible") {
    val (vs, rs) = generated(vehicles = 2, rides = 6, seed = 33L)
    val never = R(
      "never",
      S((54.85, -1.72), at(5), at(5, 10)),
      S(lanchester, at(5), at(5, 40)),
      committed = true
    )
    val plan = solveSteps(dataset(vs, rs :+ never), moves = 20000L)
    assert(!feasible(plan), runtime.score(plan).score())
    val broken = runtime
      .analyze(plan, weightsOf(Map.empty))
      .constraints()
      .asScala
      .filter(c => !c.score().startsWith("0hard"))
    assertEquals(broken.map(_.name()).toList, List("committedRideUnassigned"))
  }

  test("a committed ride may move to another vehicle") {
    val input = continued(solvedCouple(), Seq(four), _.put("committed", true))
    val plan  = continueSteps(input, moves = 20000L)
    val after = vehicleOf(encode(plan))
    assertEquals(after("four"), Some("bus-1"))
    assertEquals(after("couple"), Some("bus-2"))
    assertEquals(check(input, plan).hard, Nil, "the committed ride is inside its time windows")
  }

  test("a pinned ride stays on its vehicle") {
    // Two buses of 2 seats. The couple starts near bus-2's depot and the pair at bus-1's, at the same time,
    // so the pair would be better on bus-1 with the couple moved to bus-2; the couple is pinned to bus-1.
    val c = (54.80, -1.70)
    val buses = Seq(
      V("bus-1", seats = 2, depot = a, route = List("couple" -> "PICKUP", "couple" -> "DROP_OFF")),
      V("bus-2", seats = 2, depot = c)
    )
    val pinned =
      R("couple", S(c, at(8), at(8, 10)), S(b, at(8), at(8, 40)), people = 2, pinned = true)
    val pair  = R("pair", S(a, at(8), at(8, 10)), S(b, at(8), at(8, 40)), people = 2)
    val input = dataset(buses, Seq(pinned, pair))
    val plan  = continueSteps(input, moves = 20000L)
    val after = vehicleOf(encode(plan))
    assertEquals(after("couple"), Some("bus-1"))
    assertEquals(after("pair"), Some("bus-2"))
    assert(feasible(plan), runtime.score(plan).score())
    assertEquals(
      rides(encode(plan))
        .find(_.get("id").asText() == "couple")
        .map(_.get("pinnedVehicle").asText()),
      Some("bus-1")
    )
    // The constraint is what holds it: at weight zero the couple moves.
    val free =
      vehicleOf(encode(continueSteps(input, Map("pinnedRideMovedWeight" -> 0L), moves = 20000L)))
    assertEquals(free("couple"), Some("bus-2"))
  }

  test("a ride pinned to no vehicle is a validation error") {
    val input  = dataset(twoBuses, Seq(couple.copy(pinned = true)))
    val issues = runtime.validate(problem(input)).issues().asScala.map(_.code()).toList
    assertEquals(issues, List("PinnedRideWithoutVehicle"))
  }
