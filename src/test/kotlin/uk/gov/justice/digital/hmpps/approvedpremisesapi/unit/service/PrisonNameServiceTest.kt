package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service

import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonRegisterClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonregister.PrisonDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.PrisonNameService

class PrisonNameServiceTest {
  private val prisonRegisterClient = mockk<PrisonRegisterClient>()
  private val prisonNameService = PrisonNameService(prisonRegisterClient)

  @Test
  fun `getPrisonName returns prison name when prison is found`() {
    val prisonDetails = PrisonDetails(
      prisonId = "MDI",
      prisonName = "Moorland (HMP & YOI)",
    )

    every { prisonRegisterClient.getPrisonById("MDI") } returns ClientResult.Success(
      HttpStatus.OK,
      prisonDetails,
    )

    val result = prisonNameService.getPrisonName("MDI")

    assertThat(result).isEqualTo("Moorland (HMP & YOI)")
  }

  @Test
  fun `getPrisonName returns null when client returns failure`() {
    every { prisonRegisterClient.getPrisonById("UNKNOWN") } returns ClientResult.Failure.StatusCode(
      HttpMethod.GET,
      "/prisons/id/UNKNOWN",
      HttpStatus.NOT_FOUND,
      null,
    )

    val result = prisonNameService.getPrisonName("UNKNOWN")

    assertThat(result).isNull()
  }

  @Test
  fun `getPrison returns prison details when prison is found`() {
    val prisonDetails = PrisonDetails(
      prisonId = "FEI",
      prisonName = "Fosse Way (HMP)",
    )

    every { prisonRegisterClient.getPrisonById("FEI") } returns ClientResult.Success(
      HttpStatus.OK,
      prisonDetails,
    )

    val result = prisonNameService.getPrison("FEI")

    assertThat(result).isEqualTo(prisonDetails)
  }

  @Test
  fun `getPrison returns null when client returns failure`() {
    every { prisonRegisterClient.getPrisonById("UNKNOWN") } returns ClientResult.Failure.StatusCode(
      HttpMethod.GET,
      "/prisons/id/UNKNOWN",
      HttpStatus.NOT_FOUND,
      null,
    )

    val result = prisonNameService.getPrison("UNKNOWN")

    assertThat(result).isNull()
  }
}
