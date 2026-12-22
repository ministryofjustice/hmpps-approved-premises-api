package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service

import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentRepository

@Service
class Cas1ApplicationExpiryService(
  private val assessmentRepository: ApprovedPremisesAssessmentRepository,
) {
  @Transactional
  fun applicationExpired(application: ApprovedPremisesApplicationEntity) {
    assessmentRepository.updatePendingAssessmentsSetWithdrawn(application.id)
  }
}
