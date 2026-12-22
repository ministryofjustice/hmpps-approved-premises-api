package uk.gov.justice.digital.hmpps.approvedpremisesapi.model

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1SpaceBookingEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApprovedPremisesApplicationStatus as ApiApprovedPremisesApplicationStatus

/**
 * If using the application status to make logic decisions, note that an application can be
 * EXPIRED, but still have in-flights requests for placements and placements. In this case
 * the status will remain as EXPIRED regardless of changes to the application
 *
 * Ideally we'd have an internal representation of this enum that isn't shared with the API
 */
enum class ApprovedPremisesApplicationStatus(val apiValue: ApiApprovedPremisesApplicationStatus) {
  // initial status and also changed if an unsubmitted app is updated and is not inapplicable
  STARTED(ApiApprovedPremisesApplicationStatus.started),

  // changed when assessment is rejected
  REJECTED(ApiApprovedPremisesApplicationStatus.rejected),

  // assesment created which is allocated to someone
  AWAITING_ASSESSMENT(ApiApprovedPremisesApplicationStatus.awaitingAssesment),

  // assesment created which is unallocated to someone
  UNALLOCATED_ASSESSMENT(ApiApprovedPremisesApplicationStatus.unallocatedAssesment),

  // assessment updated and data is present and decision is null or clarification note updated with a response
  ASSESSMENT_IN_PROGRESS(ApiApprovedPremisesApplicationStatus.assesmentInProgress),

  /**
   * An application has been assessed and a [PlacementRequestEntity] has been created which requires a [Cas1SpaceBookingEntity].
   *
   * Note - If a [PlacementApplicationEntity] is assessed the application _will not_ enter this state
   * (it will remain as PENDING_PLACEMENT_REQUEST)
   */

  // pr made but no placements as yet
  AWAITING_PLACEMENT(ApiApprovedPremisesApplicationStatus.awaitingPlacement),

  // assessed and needs further clarification
  REQUESTED_FURTHER_INFORMATION(ApiApprovedPremisesApplicationStatus.requestedFurtherInformation),

  /**
   * An application has been assessed. Because no arrival date was defined,
   * one or more [PlacementApplicationEntity]s are required
   */
// no Placement requests and release date is null
  PENDING_PLACEMENT_REQUEST(ApiApprovedPremisesApplicationStatus.pendingPlacementRequest),

  /**
   * A [Cas1SpaceBookingEntity] has been created for a [PlacementRequestEntity]
   */
  // placement created
  PLACEMENT_ALLOCATED(ApiApprovedPremisesApplicationStatus.placementAllocated),

  INAPPLICABLE(ApiApprovedPremisesApplicationStatus.inapplicable),
  WITHDRAWN(ApiApprovedPremisesApplicationStatus.withdrawn),
  EXPIRED(ApiApprovedPremisesApplicationStatus.expired),
  ;

  companion object {
    fun valueOf(apiValue: ApiApprovedPremisesApplicationStatus): ApprovedPremisesApplicationStatus = ApprovedPremisesApplicationStatus.entries.first { it.apiValue == apiValue }
  }

  fun isTerminalState() = this == EXPIRED || this == WITHDRAWN

  fun toCas1Status(): Cas1ApplicationStatus = when (this) {
    EXPIRED -> Cas1ApplicationStatus.expired
    STARTED -> Cas1ApplicationStatus.started
    REJECTED -> Cas1ApplicationStatus.rejected
    AWAITING_ASSESSMENT -> Cas1ApplicationStatus.awaitingAssesment
    UNALLOCATED_ASSESSMENT -> Cas1ApplicationStatus.unallocatedAssesment
    ASSESSMENT_IN_PROGRESS -> Cas1ApplicationStatus.assesmentInProgress
    AWAITING_PLACEMENT -> Cas1ApplicationStatus.awaitingPlacement
    PLACEMENT_ALLOCATED -> Cas1ApplicationStatus.placementAllocated
    INAPPLICABLE -> Cas1ApplicationStatus.inapplicable
    WITHDRAWN -> Cas1ApplicationStatus.withdrawn
    REQUESTED_FURTHER_INFORMATION -> Cas1ApplicationStatus.requestedFurtherInformation
    PENDING_PLACEMENT_REQUEST -> Cas1ApplicationStatus.pendingPlacementRequest
  }
}
