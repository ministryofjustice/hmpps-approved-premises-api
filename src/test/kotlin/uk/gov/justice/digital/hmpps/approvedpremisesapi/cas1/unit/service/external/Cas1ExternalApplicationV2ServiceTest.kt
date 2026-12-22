package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.unit.service.external

import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalPlacementV2Dto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.external.Cas1ExternalApplicationV2Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.external.Cas1RequestForPlacementOutcomeV2Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory

@ExtendWith(MockKExtension::class)
class Cas1ExternalApplicationV2ServiceTest {
  @MockK
  private lateinit var repository: ApprovedPremisesApplicationRepository

  @MockK
  private lateinit var outcomeService: Cas1RequestForPlacementOutcomeV2Service

  @MockK
  private lateinit var residence: Cas1ExternalPlacementV2Dto

  private lateinit var service: Cas1ExternalApplicationV2Service

  private val crn = "X12345"

  @BeforeEach
  fun setup() {
    service = Cas1ExternalApplicationV2Service(repository, outcomeService)
  }

  @Nested
  inner class GetApplicationsByCrn {
    @Test
    fun `returns no applications when none exist for the CRN`() {
      every { repository.findByCrnOrderByCreatedAtDesc(crn) } returns emptyList()

      assertThat(service.getApplicationsByCrn(crn)).isEmpty()

      verify(exactly = 1) { repository.findByCrnOrderByCreatedAtDesc(crn) }
      confirmVerified(repository, outcomeService)
    }

    @Test
    fun `returns applications in repository order for the CRN`() {
      val user = UserEntityFactory().withDefaults().produce()
      val first = ApprovedPremisesApplicationEntityFactory().withDefaults().withCreatedByUser(user).produce()
      val second = ApprovedPremisesApplicationEntityFactory().withDefaults().withCreatedByUser(user).produce()
      every { repository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(first, second)

      assertThat(service.getApplicationsByCrn(crn)).containsExactly(first, second)

      verify(exactly = 1) { repository.findByCrnOrderByCreatedAtDesc(crn) }
      confirmVerified(repository, outcomeService)
    }
  }

  @Nested
  inner class GetCurrentResidentPlacement {
    @Test
    fun `returns null when there is no current resident placement`() {
      every { outcomeService.getCurrentResidentPlacement(crn) } returns null

      assertThat(service.getCurrentResidentPlacement(crn)).isNull()

      verify(exactly = 1) { outcomeService.getCurrentResidentPlacement(crn) }
      confirmVerified(repository, outcomeService)
    }

    @Test
    fun `returns current resident placement for the CRN`() {
      every { outcomeService.getCurrentResidentPlacement(crn) } returns residence

      assertThat(service.getCurrentResidentPlacement(crn)).isSameAs(residence)

      verify(exactly = 1) { outcomeService.getCurrentResidentPlacement(crn) }
      confirmVerified(repository, outcomeService)
    }
  }
}
