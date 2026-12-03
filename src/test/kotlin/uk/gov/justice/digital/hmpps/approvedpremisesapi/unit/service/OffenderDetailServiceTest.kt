package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service

import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.InmateDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PersonTransformer

class OffenderDetailServiceTest {
  private val mockInmateDetailService = mockk<InmateDetailService>()
  private val mockPersonTransformer = mockk<PersonTransformer>()
  private val mockOffenderService = mockk<OffenderService>()
  private val mockPersonInfoResult1 = mockk<PersonInfoResult>()

  private val service = OffenderDetailService(
    mockInmateDetailService,
    mockPersonTransformer,
    mockOffenderService,
  )

  companion object {
    const val CRN1: String = "CRN1"
    const val NOMS1: String = "NOMS1"
    const val DELIUS_USERNAME: String = "user1"

    @JvmStatic
    fun inmateDetailResultsWithoutValue(): List<CasResult<InmateDetail?>> = listOf(
      CasResult.NotFound("InmateDetail", NOMS1),
      CasResult.Unauthorised(),
      CasResult.Success(null),
    )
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

      every { mockInmateDetailService.getInmateDetail(CRN1, NOMS1) } returns CasResult.Success(inmateDetails)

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

      every { mockInmateDetailService.getInmateDetail(CRN1, NOMS1) } returns CasResult.Success(inmateDetails)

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

      verify { mockInmateDetailService wasNot Called }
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

      verify { mockInmateDetailService wasNot Called }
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

      every { mockInmateDetailService.getInmateDetail(CRN1, NOMS1) } returns CasResult.Success(inmateDetails)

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

    @ParameterizedTest
    @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service.OffenderDetailServiceTest#inmateDetailResultsWithoutValue")
    fun `returns person information without inmate status when inmate details unavailable`(inmateDetailResult: CasResult<InmateDetail?>) {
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

      every { mockInmateDetailService.getInmateDetail(CRN1, NOMS1) } returns inmateDetailResult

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
    }

    @Test
    fun `does not fetch inmate details when offender has no NOMS number`() {
      val personSummaryInfoResult = PersonSummaryInfoResult.Success.Full(
        crn = CRN1,
        summary = CaseSummaryFactory().withNomsId(null).produce(),
        tier = null,
      )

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

      verify { mockInmateDetailService wasNot Called }
    }
  }
}
