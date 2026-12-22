package uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.allocations

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity

interface UserAllocatorRule {
  val name: String

  /**
   * The lower the number, the higher the priority
   */
  val priority: Int

  fun evaluateAssessment(assessmentEntity: ApprovedPremisesAssessmentEntity): UserAllocatorRuleOutcome = UserAllocatorRuleOutcome.Skip

  fun evaluatePlacementApplication(placementApplicationEntity: PlacementApplicationEntity): UserAllocatorRuleOutcome = UserAllocatorRuleOutcome.Skip
}
