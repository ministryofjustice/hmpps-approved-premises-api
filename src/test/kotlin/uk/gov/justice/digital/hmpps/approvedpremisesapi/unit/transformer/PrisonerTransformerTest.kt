package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.transformer

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PrisonerFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PrisonerTransformer

class PrisonerTransformerTest {
  private val transformer = PrisonerTransformer()

  companion object {
    const val NOMS_NUMBER = "NOMS321"
  }

  @Nested
  inner class TransformToInmateDetail {

    @Test
    fun `maps all fields`() {
      val prisoner = PrisonerFactory()
        .withPrisonId("MDI")
        .withPrisonName("HMP Moorland")
        .withStatus("ACTIVE IN")
        .withBookingId("2900924")
        .produce()

      val result = transformer.transformToInmateDetail(prisoner, NOMS_NUMBER)

      assertThat(result).isEqualTo(
        InmateDetail(
          offenderNo = NOMS_NUMBER,
          custodyStatus = InmateStatus.IN,
          assignedLivingUnit = AssignedLivingUnit(
            agencyId = "MDI",
            locationId = null,
            description = null,
            agencyName = "HMP Moorland",
          ),
          bookingId = 2900924L,
        ),
      )
    }

    @ParameterizedTest
    @CsvSource(
      "ACTIVE IN,IN",
      "ACTIVE OUT,OUT",
      "INACTIVE OUT,OUT",
      "INACTIVE TRN,TRN",
    )
    fun `maps status to custodyStatus`(status: String, expected: InmateStatus) {
      val result = transformer.transformToInmateDetail(PrisonerFactory().withStatus(status).produce(), NOMS_NUMBER)

      assertThat(result!!.custodyStatus).isEqualTo(expected)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["UNKNOWN"])
    fun `returns null when status cannot be mapped`(status: String?) {
      val result = transformer.transformToInmateDetail(PrisonerFactory().withStatus(status).produce(), NOMS_NUMBER)

      assertThat(result).isNull()
    }

    @Test
    fun `assignedLivingUnit is null when prisonId is null`() {
      val result = transformer.transformToInmateDetail(PrisonerFactory().withPrisonId(null).produce(), NOMS_NUMBER)

      assertThat(result!!.assignedLivingUnit).isNull()
    }

    @Test
    fun `agencyName is null when prisonName is null`() {
      val result = transformer.transformToInmateDetail(
        PrisonerFactory().withPrisonId("MDI").withPrisonName(null).produce(),
        NOMS_NUMBER,
      )

      assertThat(result!!.assignedLivingUnit!!.agencyId).isEqualTo("MDI")
      assertThat(result.assignedLivingUnit!!.agencyName).isNull()
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["not-a-number"])
    fun `bookingId is null when bookingId is missing or not numeric`(bookingId: String?) {
      val result = transformer.transformToInmateDetail(PrisonerFactory().withBookingId(bookingId).produce(), NOMS_NUMBER)

      assertThat(result!!.bookingId).isNull()
    }
  }
}
