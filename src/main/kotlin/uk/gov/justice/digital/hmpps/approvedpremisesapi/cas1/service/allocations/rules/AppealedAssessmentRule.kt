package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.allocations.rules

import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.AppealRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.allocations.UserAllocatorRule
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.allocations.UserAllocatorRuleOutcome
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity

@SuppressWarnings("MagicNumber")
@Component
class AppealedAssessmentRule(
  private val appealRepository: AppealRepository,
) : UserAllocatorRule {
  override val name: String
    get() = "Appealed assessments"

  override val priority: Int
    get() = 0

  override fun evaluateAssessment(assessmentEntity: ApprovedPremisesAssessmentEntity): UserAllocatorRuleOutcome {
    val application = assessmentEntity.cas1Application()

    if (application.submittedAt == null) return UserAllocatorRuleOutcome.Skip

    return when (assessmentEntity.createdFromAppeal) {
      true -> allocateToArbitrator(application)
      else -> UserAllocatorRuleOutcome.Skip
    }
  }

  private fun allocateToArbitrator(application: ApplicationEntity): UserAllocatorRuleOutcome {
    val appeal = appealRepository.findByApplication(application).maxByOrNull { it.createdAt }
    return when (appeal) {
      null -> UserAllocatorRuleOutcome.Skip
      else -> UserAllocatorRuleOutcome.AllocateToUser(appeal.createdBy.deliusUsername)
    }
  }
}
