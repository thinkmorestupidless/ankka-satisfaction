package satisfactory.client

/** What one line of an event stream decodes to, with nothing running. */
class StreamDecodeSuite extends munit.FunSuite:

  test("satisfactory's heartbeat frame is a heartbeat") {
    assertEquals(Streams.decode("""data: "{\"heartbeat\":true}""""), Some(StreamFrame.Heartbeat))
  }

  test("an event with no data, the platform's own heartbeat, is a heartbeat and not an error") {
    assertEquals(Streams.decode("data:"), Some(StreamFrame.Heartbeat))
    assertEquals(Streams.decode("data: "), Some(StreamFrame.Heartbeat))
  }

  test("a line that is not data is no frame") {
    assertEquals(Streams.decode(": comment"), None)
    assertEquals(Streams.decode(""), None)
  }
