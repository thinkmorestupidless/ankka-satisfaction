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
