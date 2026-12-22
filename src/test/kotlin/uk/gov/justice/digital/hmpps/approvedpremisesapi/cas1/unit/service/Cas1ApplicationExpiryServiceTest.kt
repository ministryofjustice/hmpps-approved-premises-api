package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.unit.service

import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationExpiryService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesApplicationEntityFactory

class Cas1ApplicationExpiryServiceTest {
  private val assessmentRepository = mockk<ApprovedPremisesAssessmentRepository>()
  private val service = Cas1ApplicationExpiryService(assessmentRepository)

  @Test
  fun `applicationExpired calls updatePendingAssessmentsSetWithdrawn for application id`() {
    val application = ApprovedPremisesApplicationEntityFactory().withDefaults().produce()
    every { assessmentRepository.updatePendingAssessmentsSetWithdrawn(application.id) } just Runs

    service.applicationExpired(application)

    verify(exactly = 1) { assessmentRepository.updatePendingAssessmentsSetWithdrawn(application.id) }
  }
}
