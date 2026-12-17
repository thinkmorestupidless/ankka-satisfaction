package satisfactory.models.dialaride

import satisfactory.models.dialaride.sample.{javadsl, scaladsl}
import satisfactory.spi.Json

import java.time.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/** The reference page's two samples: each plans the seats scenario's dataset validly. */
class SamplesSuite extends munit.FunSuite:

  override val munitTimeout = 1.minute

  private def assertPlans(output: com.fasterxml.jackson.databind.JsonNode): Unit =
    val report = RouteCheck(Json.parse(Fixtures.seatsInput), output)
    assertEquals(report.structure, Nil)
    assertEquals(report.hard, Nil)
    assertEquals(
      output.get("rides").elements().asScala.map(_.get("vehicle").asText()).toSet,
      Set("bus-1")
    )

  test("the Scala sample plans a dataset in memory") {
    assertPlans(scaladsl.SolveInMemory.plan(Fixtures.seatsInput, Duration.ofSeconds(2)))
  }

  test("the Java sample plans a dataset in memory") {
    assertPlans(javadsl.SolveInMemory.plan(Fixtures.seatsInput, Duration.ofSeconds(2)))
  }

  // A drop-off before its pickup in a given route: the schema accepts it, the model's validation does not.
  private val invalid = Fixtures.seatsInput.replace(
    "\"shiftEnd\": \"2026-12-07T20:00\" }",
    "\"shiftEnd\": \"2026-12-07T20:00\",\n          \"route\": [{ \"ride\": \"r1\", \"stop\": \"DROP_OFF\" }, { \"ride\": \"r1\", \"stop\": \"PICKUP\" }] }"
  )

  test("the Scala sample refuses a dataset the service would refuse") {
    assert(invalid != Fixtures.seatsInput)
    val e = intercept[IllegalArgumentException](
      scaladsl.SolveInMemory.plan(invalid, Duration.ofSeconds(1))
    )
    assert(e.getMessage.contains("DropoffBeforePickup"), e.getMessage)
  }

  test("the Java sample refuses a dataset the service would refuse") {
    val e = intercept[IllegalArgumentException](
      javadsl.SolveInMemory.plan(invalid, Duration.ofSeconds(1))
    )
    assert(e.getMessage.contains("DropoffBeforePickup"), e.getMessage)
  }
