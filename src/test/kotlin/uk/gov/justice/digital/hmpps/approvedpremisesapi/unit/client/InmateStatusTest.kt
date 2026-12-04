package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.client

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.JsonMapperFactory

class InmateStatusTest {
  private val jsonMapper = JsonMapperFactory.createJackson2JsonMapper()

  @ParameterizedTest
  @CsvSource(
    "ACTIVE IN,IN",
    "ACTIVE OUT,OUT",
    "INACTIVE OUT,OUT",
    "INACTIVE TRN,TRN",
  )
  fun `fromNomisStatus maps known statuses consistently with Jackson deserialisation`(status: String, expected: InmateStatus) {
    assertThat(InmateStatus.fromNomisStatus(status)).isEqualTo(expected)
    assertThat(jsonMapper.readValue("\"$status\"", InmateStatus::class.java)).isEqualTo(expected)
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = ["", "ACTIVE TRN", "IN", "active in"])
  fun `fromNomisStatus returns null for unknown statuses`(status: String?) {
    assertThat(InmateStatus.fromNomisStatus(status)).isNull()
  }
}
