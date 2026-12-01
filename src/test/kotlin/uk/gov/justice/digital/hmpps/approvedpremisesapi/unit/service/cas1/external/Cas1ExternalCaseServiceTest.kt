package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service.cas1.external

import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalPlacementV2Dto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalRequestForPlacementOutcomeDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.external.Cas1ExternalApplicationV2Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.external.Cas1ExternalCaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.external.Cas1RequestForPlacementOutcomeV2Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.external.Cas1ExternalApplicationV2Transformer

@ExtendWith(MockKExtension::class)
class Cas1ExternalCaseServiceTest {
  @MockK
  private lateinit var cas1ExternalApplicationV2Service: Cas1ExternalApplicationV2Service

  @MockK
  private lateinit var requestForPlacementOutcomeV2Service: Cas1RequestForPlacementOutcomeV2Service

  @MockK
  private lateinit var transformer: Cas1ExternalApplicationV2Transformer

  @MockK
  private lateinit var applicationDto1: Cas1ExternalApplicationDto

  @MockK
  private lateinit var applicationDto2: Cas1ExternalApplicationDto

  @MockK
  private lateinit var residence: Cas1ExternalPlacementV2Dto

  @MockK
  private lateinit var requestForPlacementOutcome: Cas1ExternalRequestForPlacementOutcomeDto

  private lateinit var service: Cas1ExternalCaseService

  private val crn = "X12345"

  @BeforeEach
  fun setup() {
    service = Cas1ExternalCaseService(
      cas1ExternalApplicationV2Service,
      requestForPlacementOutcomeV2Service,
      transformer,
    )
  }

  @Nested
  inner class GetCaseSummary {
    @Test
    fun `returns null when there are no applications, outcomes, or residence`() {
      every { cas1ExternalApplicationV2Service.getApplicationsByCrn(crn) } returns emptyList()
      every { cas1ExternalApplicationV2Service.getCurrentResidentPlacement(crn) } returns null
      every { requestForPlacementOutcomeV2Service.getOutcomes(crn) } returns emptyList()

      assertThat(service.getCaseSummary(crn)).isNull()
    }

    @Test
    fun `returns summary when there is a residence but no applications or outcomes`() {
      every { cas1ExternalApplicationV2Service.getApplicationsByCrn(crn) } returns emptyList()
      every { cas1ExternalApplicationV2Service.getCurrentResidentPlacement(crn) } returns residence
      every { requestForPlacementOutcomeV2Service.getOutcomes(crn) } returns emptyList()

      val result = service.getCaseSummary(crn)!!

      assertThat(result.applications).isEmpty()
      assertThat(result.requestForPlacements).isEmpty()
      assertThat(result.residence).isSameAs(residence)
    }

    @Test
    fun `returns all applications and request for placement outcomes across applications`() {
      val user = UserEntityFactory().withDefaults().produce()
      val application1 = ApprovedPremisesApplicationEntityFactory().withDefaults().withCreatedByUser(user).produce()
      val application2 = ApprovedPremisesApplicationEntityFactory().withDefaults().withCreatedByUser(user).produce()
      every { cas1ExternalApplicationV2Service.getApplicationsByCrn(crn) } returns listOf(application1, application2)
      every { cas1ExternalApplicationV2Service.getCurrentResidentPlacement(crn) } returns null
      every { requestForPlacementOutcomeV2Service.getOutcomes(crn) } returns listOf(requestForPlacementOutcome)
      every { transformer.transformToApplicationV2(application1, null, emptyList()) } returns applicationDto1
      every { transformer.transformToApplicationV2(application2, null, emptyList()) } returns applicationDto2

      val result = service.getCaseSummary(crn)!!

      assertThat(result.applications).containsExactly(applicationDto1, applicationDto2)
      assertThat(result.requestForPlacements).containsExactly(requestForPlacementOutcome)
      assertThat(result.residence).isNull()
      verify(exactly = 1) { transformer.transformToApplicationV2(application1, null, emptyList()) }
      verify(exactly = 1) { transformer.transformToApplicationV2(application2, null, emptyList()) }
    }

    @Test
    fun `returns summary when there are request for placement outcomes but no applications or residence`() {
      every { cas1ExternalApplicationV2Service.getApplicationsByCrn(crn) } returns emptyList()
      every { cas1ExternalApplicationV2Service.getCurrentResidentPlacement(crn) } returns null
      every { requestForPlacementOutcomeV2Service.getOutcomes(crn) } returns listOf(requestForPlacementOutcome)

      val result = service.getCaseSummary(crn)!!

      assertThat(result.applications).isEmpty()
      assertThat(result.requestForPlacements).containsExactly(requestForPlacementOutcome)
      assertThat(result.residence).isNull()
    }
  }
}
