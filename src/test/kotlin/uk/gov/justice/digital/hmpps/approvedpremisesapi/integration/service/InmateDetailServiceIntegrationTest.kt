package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.service

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.InmateDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonAPIMockSuccessfulInmateDetailsCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonerSearchAPIMockUnsuccessfulGetPrisonerCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.FeatureFlagService.Companion.FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.assertThatCasResult

class InmateDetailServiceIntegrationTest : IntegrationTestBase() {

  @Autowired
  lateinit var inmateDetailService: InmateDetailService

  companion object {
    const val CRN = "X123456"
  }

  @Nested
  inner class UsingPrisonerSearch {

    @BeforeEach
    fun setup() {
      mockFeatureFlagService.setFlag(FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS, true)
    }

    @Test
    fun `returns InmateDetail mapped from a prisoner search response`() {
      val nomsNumber = "A1234AA"
      mockSuccessfulGetCallWithJsonStringResponse(
        url = "/prisoner/$nomsNumber",
        responseBody = """
          {
            "prisonerNumber": "$nomsNumber",
            "bookingId": "2900924",
            "bookNumber": "38412A",
            "firstName": "Robert",
            "lastName": "Larsen",
            "status": "ACTIVE OUT",
            "inOutStatus": "OUT",
            "prisonId": "MDI",
            "lastPrisonId": "MDI",
            "prisonName": "HMP Moorland",
            "cellLocation": "A-1-002",
            "csra": "High",
            "smoker": "V",
            "legalStatus": "SENTENCED"
          }
        """.trimIndent(),
      )

      val result = inmateDetailService.getInmateDetail(CRN, nomsNumber)

      assertThatCasResult(result).isSuccess().withValueEqualTo(
        InmateDetail(
          offenderNo = nomsNumber,
          custodyStatus = InmateStatus.OUT,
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

    @Test
    fun `returns NotFound when prisoner search returns 404`() {
      prisonerSearchAPIMockUnsuccessfulGetPrisonerCall("A1234AB", 404)

      val result = inmateDetailService.getInmateDetail(CRN, "A1234AB")

      assertThatCasResult(result).isNotFound("InmateDetail", "A1234AB")
    }

    @Test
    fun `returns Unauthorised when prisoner search returns 403`() {
      prisonerSearchAPIMockUnsuccessfulGetPrisonerCall("A1234AC", 403)

      val result = inmateDetailService.getInmateDetail(CRN, "A1234AC")

      assertThatCasResult(result).isUnauthorised()
    }

    @Test
    fun `returns Success with null value when prisoner search returns 500`() {
      prisonerSearchAPIMockUnsuccessfulGetPrisonerCall("A1234AD", 500)

      val result = inmateDetailService.getInmateDetail(CRN, "A1234AD")

      assertThatCasResult(result).isSuccess().with { assertThat(it).isNull() }
    }
  }

  @Nested
  inner class UsingPrisonsApi {

    @Test
    fun `returns InmateDetail from prisons API when flag is disabled`() {
      mockFeatureFlagService.setFlag(FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS, false)

      val inmateDetail = InmateDetailFactory()
        .withOffenderNo("A1234AE")
        .withCustodyStatus(InmateStatus.IN)
        .withBookingId(12345L)
        .withAssignedLivingUnit(
          AssignedLivingUnit(
            agencyId = "LEI",
            locationId = 89,
            description = "LEI-A-1-002",
            agencyName = "HMP Leeds",
          ),
        )
        .produce()
      prisonAPIMockSuccessfulInmateDetailsCall(inmateDetail)

      val result = inmateDetailService.getInmateDetail(CRN, "A1234AE")

      assertThatCasResult(result).isSuccess().withValueEqualTo(inmateDetail)
    }
  }
}
