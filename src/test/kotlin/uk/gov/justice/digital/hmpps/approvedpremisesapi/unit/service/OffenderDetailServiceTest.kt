package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service

import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult.Failure.StatusCode
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonsApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.AuthorisableActionResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.InmateDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PersonTransformer

class OffenderDetailServiceTest {
  private val mockPrisonsApiClient = mockk<PrisonsApiClient>()
  private val mockPersonTransformer = mockk<PersonTransformer>()
  private val mockOffenderService = mockk<OffenderService>()
  private val mockPersonInfoResult1 = mockk<PersonInfoResult>()

  private val service = OffenderDetailService(
    mockPrisonsApiClient,
    mockPersonTransformer,
    mockOffenderService,
  )

  @Nested
  inner class GetInmateDetailByNomsNumber {

    @Test
    fun `Returns not found when prisons API returns 404`() {
      val crn = "CRN123"
      val nomsNumber = "NOMS321"

      every { mockPrisonsApiClient.getInmateDetailsWithWait(nomsNumber) } returns StatusCode(HttpMethod.GET, "/api/offenders/$nomsNumber", HttpStatus.NOT_FOUND, null)

      val result = service.getInmateDetailByNomsNumber(crn, nomsNumber)

      assertThat(result is AuthorisableActionResult.NotFound).isTrue
    }

    @Test
    fun `returns unauthorised when prison API Client responds with 403`() {
      val crn = "CRN123"
      val nomsNumber = "NOMS321"

      every { mockPrisonsApiClient.getInmateDetailsWithWait(nomsNumber) } returns StatusCode(HttpMethod.GET, "/api/offenders/$nomsNumber", HttpStatus.FORBIDDEN, null)

      val result = service.getInmateDetailByNomsNumber(crn, nomsNumber)

      assertThat(result is AuthorisableActionResult.Unauthorised).isTrue
    }

    @Test
    fun `returns successfully when prisons API responds with 200`() {
      val crn = "CRN123"
      val nomsNumber = "NOMS321"

      every { mockPrisonsApiClient.getInmateDetailsWithWait(nomsNumber) } returns ClientResult.Success(
        HttpStatus.OK,
        InmateDetail(
          offenderNo = nomsNumber,
          custodyStatus = InmateStatus.IN,
          assignedLivingUnit = AssignedLivingUnit(
            agencyId = "AGY",
            locationId = 89,
            description = "AGENCY DESCRIPTION",
            agencyName = "AGENCY NAME",
          ),
          bookingId = null,
        ),
      )

      val result = service.getInmateDetailByNomsNumber(crn, nomsNumber)

      assertThat(result is AuthorisableActionResult.Success)
      result as AuthorisableActionResult.Success
      assertThat(result.entity).isNotNull
      assertThat(result.entity!!.offenderNo).isEqualTo(nomsNumber)
      assertThat(result.entity!!.custodyStatus).isEqualTo(InmateStatus.IN)
      assertThat(result.entity!!.assignedLivingUnit).isEqualTo(
        AssignedLivingUnit(
          agencyId = "AGY",
          locationId = 89,
          description = "AGENCY DESCRIPTION",
          agencyName = "AGENCY NAME",
        ),
      )
    }
  }

  companion object {
    const val CRN1: String = "CRN1"
    const val NOMS1: String = "NOMS1"
    const val DELIUS_USERNAME: String = "user1"
  }

  @Nested
  inner class GetPersonInfoResultWithStrategy {

    @Test
    fun `Success, ignore LAO strategy`() {
      val personSummaryInfoResult = PersonSummaryInfoResult.Success.Full(
        crn = CRN1,
        summary = CaseSummaryFactory().withNomsId(NOMS1).produce(),
        tier = null,
      )

      every {
        mockOffenderService.getPersonSummaryInfoResult(
          crn = CRN1,
          laoStrategy = LaoStrategy.Ignore,
          includeTier = true,
        )
      } returns personSummaryInfoResult

      val inmateDetails = InmateDetailFactory().produce()

      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS1) } returns ClientResult.Success(
        HttpStatus.OK,
        inmateDetails,
      )

      every {
        mockPersonTransformer.personSummaryInfoResultToPersonInfoResult(
          personSummaryInfoResult = personSummaryInfoResult,
          inmateStatus = inmateDetails,
        )
      } returns mockPersonInfoResult1

      val result = service.getPersonInfoResult(
        crn = CRN1,
        laoStrategy = LaoStrategy.Ignore,
        includeTier = true,
      )

      assertThat(result).isEqualTo(mockPersonInfoResult1)
    }

    @Test
    fun `Success, check user access strategy`() {
      val personSummaryInfoResult = PersonSummaryInfoResult.Success.Full(
        crn = CRN1,
        summary = CaseSummaryFactory().withNomsId(NOMS1).produce(),
        tier = null,
      )

      every {
        mockOffenderService.getPersonSummaryInfoResult(
          crn = CRN1,
          laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
          includeTier = true,
        )
      } returns personSummaryInfoResult

      val inmateDetails = InmateDetailFactory().produce()

      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS1) } returns ClientResult.Success(
        HttpStatus.OK,
        inmateDetails,
      )

      every {
        mockPersonTransformer.personSummaryInfoResultToPersonInfoResult(
          personSummaryInfoResult = personSummaryInfoResult,
          inmateStatus = inmateDetails,
        )
      } returns mockPersonInfoResult1

      val result = service.getPersonInfoResult(
        crn = CRN1,
        laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
        includeTier = true,
      )

      assertThat(result).isEqualTo(mockPersonInfoResult1)
    }

    @Test
    fun `If offender not found don't fetch inmate details`() {
      val personSummaryInfoResult = PersonSummaryInfoResult.NotFound(CRN1)

      every {
        mockOffenderService.getPersonSummaryInfoResult(
          crn = CRN1,
          laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
          includeTier = true,
        )
      } returns personSummaryInfoResult

      every {
        mockPersonTransformer.personSummaryInfoResultToPersonInfoResult(
          personSummaryInfoResult = personSummaryInfoResult,
          inmateStatus = null,
        )
      } returns mockPersonInfoResult1

      val result = service.getPersonInfoResult(
        crn = CRN1,
        laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
        includeTier = true,
      )

      assertThat(result).isEqualTo(mockPersonInfoResult1)

      verify { mockPrisonsApiClient wasNot Called }
    }

    @Test
    fun `If offender restricted don't fetch inmate details and return restricted`() {
      val personSummaryInfoResult = PersonSummaryInfoResult.Success.Restricted(CRN1, NOMS1, tier = null)

      every {
        mockOffenderService.getPersonSummaryInfoResult(
          crn = CRN1,
          laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
          includeTier = true,
        )
      } returns personSummaryInfoResult

      every {
        mockPersonTransformer.personSummaryInfoResultToPersonInfoResult(
          personSummaryInfoResult = personSummaryInfoResult,
          inmateStatus = null,
        )
      } returns mockPersonInfoResult1

      val result = service.getPersonInfoResult(
        crn = CRN1,
        laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
        includeTier = true,
      )

      assertThat(result).isEqualTo(mockPersonInfoResult1)

      verify { mockPrisonsApiClient wasNot Called }
    }

    @Test
    fun `If includeTier is false, don't fetch tier from OffenderService`() {
      val personSummaryInfoResult = PersonSummaryInfoResult.Success.Full(
        crn = CRN1,
        summary = CaseSummaryFactory().withNomsId(NOMS1).produce(),
        tier = null,
      )

      every {
        mockOffenderService.getPersonSummaryInfoResult(
          crn = CRN1,
          laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
          includeTier = false,
        )
      } returns personSummaryInfoResult

      val inmateDetails = InmateDetailFactory().produce()

      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS1) } returns ClientResult.Success(
        HttpStatus.OK,
        inmateDetails,
      )

      every {
        mockPersonTransformer.personSummaryInfoResultToPersonInfoResult(
          personSummaryInfoResult = personSummaryInfoResult,
          inmateStatus = inmateDetails,
        )
      } returns mockPersonInfoResult1

      val result = service.getPersonInfoResult(
        crn = CRN1,
        laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
        includeTier = false,
      )

      assertThat(result).isEqualTo(mockPersonInfoResult1)

      verify(exactly = 1) {
        mockOffenderService.getPersonSummaryInfoResult(
          crn = CRN1,
          laoStrategy = LaoStrategy.checkUserAccess(DELIUS_USERNAME),
          includeTier = false,
        )
      }
    }
  }
}
