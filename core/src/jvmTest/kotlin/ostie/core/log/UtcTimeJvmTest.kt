package ostie.core.log

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class UtcTimeJvmTest {
    /** The common code has its own calendar arithmetic (no date library in the core): check it against the JDK. */
    @Test
    fun isoUtcAgreesWithTheJdk() {
        val jdk = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
        val random = Random(22)
        val year2200 = 7_258_118_400_000L
        repeat(20_000) {
            val millis = random.nextLong(0, year2200)
            assertEquals(jdk.format(Instant.ofEpochMilli(millis)), isoUtc(millis))
            assertEquals(millis, parseIsoUtc(isoUtc(millis)))
        }
    }
}
