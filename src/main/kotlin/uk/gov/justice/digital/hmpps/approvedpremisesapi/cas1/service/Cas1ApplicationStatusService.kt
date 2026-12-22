package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1SpaceBookingEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1SpaceBookingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentClarificationNoteEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesApplicationStatus

@Service
class Cas1ApplicationStatusService(
  val applicationRepository: ApplicationRepository,
  val cas1SpaceBookingRepository: Cas1SpaceBookingRepository,
  val placementRequestRepository: PlacementRequestRepository,
) {

  fun unsubmittedApplicationUpdated(application: ApprovedPremisesApplicationEntity) {
    val status = if (application.isInapplicable == true) {
      ApprovedPremisesApplicationStatus.INAPPLICABLE
    } else {
      ApprovedPremisesApplicationStatus.STARTED
    }
    application.updateStatus(status)
  }

  fun applicationWithdrawn(application: ApprovedPremisesApplicationEntity) {
    application.updateStatus(ApprovedPremisesApplicationStatus.WITHDRAWN)
  }

  fun assessmentCreated(assessment: ApprovedPremisesAssessmentEntity) {
    val status = if (assessment.allocatedToUser == null) {
      ApprovedPremisesApplicationStatus.UNALLOCATED_ASSESSMENT
    } else {
      ApprovedPremisesApplicationStatus.AWAITING_ASSESSMENT
    }
    (assessment.application as ApprovedPremisesApplicationEntity).updateStatus(status)
  }

  fun assessmentUpdated(assessment: ApprovedPremisesAssessmentEntity) {
    val application = assessment.application as ApprovedPremisesApplicationEntity

    if (application.status == ApprovedPremisesApplicationStatus.REQUESTED_FURTHER_INFORMATION && assessment.decision == null) {
      return
    } else if (assessment.isWithdrawn) {
      return
    } else if (assessment.decision == null && assessment.data != null) {
      application.updateStatus(ApprovedPremisesApplicationStatus.ASSESSMENT_IN_PROGRESS)
    } else if (assessment.decision == AssessmentDecision.ACCEPTED) {
      application.updateStatus(applicationGetStatusFromArrivalDate(application))
    } else if (assessment.decision == AssessmentDecision.REJECTED) {
      application.updateStatus(ApprovedPremisesApplicationStatus.REJECTED)
    }
  }

  private fun applicationGetStatusFromArrivalDate(
    application: ApprovedPremisesApplicationEntity,
  ): ApprovedPremisesApplicationStatus {
    val releaseDate = application.arrivalDate
    if (releaseDate == null) {
      return ApprovedPremisesApplicationStatus.PENDING_PLACEMENT_REQUEST
    }
    return ApprovedPremisesApplicationStatus.AWAITING_PLACEMENT
  }

  fun spaceBookingMade(spaceBooking: Cas1SpaceBookingEntity) {
    bookingMade(spaceBooking.application!!)
  }

  fun spaceBookingCancelled(spaceBooking: Cas1SpaceBookingEntity, isUserRequestedWithdrawal: Boolean = true) {
    if (!isUserRequestedWithdrawal || spaceBooking.application == null) {
      return
    }
    val application = spaceBooking.application!!
    val spaceBookingsForApplication = cas1SpaceBookingRepository.findAllByApplication(application)
    val anyActiveBookings = spaceBookingsForApplication.any { it.isActive() }
    if (!anyActiveBookings) {
      lastBookingCancelled(application)
    }
  }

  fun assessmentClarificationNoteCreated(clarificationNote: AssessmentClarificationNoteEntity) {
    if (clarificationNote.response == null && clarificationNote.assessment.application is ApprovedPremisesApplicationEntity) {
      (clarificationNote.assessment.application as ApprovedPremisesApplicationEntity)
        .updateStatus(ApprovedPremisesApplicationStatus.REQUESTED_FURTHER_INFORMATION)
    }
  }

  fun assessmentClarificationNoteUpdated(clarificationNote: AssessmentClarificationNoteEntity) {
    if (clarificationNote.response != null && clarificationNote.assessment.application is ApprovedPremisesApplicationEntity) {
      (clarificationNote.assessment.application as ApprovedPremisesApplicationEntity)
        .updateStatus(ApprovedPremisesApplicationStatus.ASSESSMENT_IN_PROGRESS)
    }
  }

  private fun lastBookingCancelled(application: ApprovedPremisesApplicationEntity) {
    application.updateStatus(ApprovedPremisesApplicationStatus.AWAITING_PLACEMENT)
  }

  private fun bookingMade(application: ApprovedPremisesApplicationEntity) {
    application.updateStatus(ApprovedPremisesApplicationStatus.PLACEMENT_ALLOCATED)
  }

  fun placementRequestWithdrawn(
    placementRequest: PlacementRequestEntity,
    isUserRequestedWithdrawal: Boolean,
  ) {
    if (!isUserRequestedWithdrawal) {
      return
    }

    val application = placementRequest.application
    val placementRequests = placementRequestRepository.findByApplication(application)
    val anyActivePlacementRequests = placementRequests.any { it.isActive() }
    if (!anyActivePlacementRequests) {
      application.updateStatus(ApprovedPremisesApplicationStatus.PENDING_PLACEMENT_REQUEST)
    }
  }

  private fun ApprovedPremisesApplicationEntity.updateStatus(
    status: ApprovedPremisesApplicationStatus,
  ): Boolean {
    if (this.status.isTerminalState()) {
      return false
    }
    this.status = status
    applicationRepository.save(this)
    return true
  }
}
