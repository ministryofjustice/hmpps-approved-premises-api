package uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApprovedPremisesAssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.AssessmentClarificationNoteEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.Cas1SpaceBookingEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.Cas1SpaceBookingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.PlacementRequestEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.PlacementRequestRepository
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
    if (updateStatus(application, status)) {
      applicationRepository.save(application)
    }
  }

  fun applicationWithdrawn(application: ApprovedPremisesApplicationEntity) {
    if (updateStatus(application, ApprovedPremisesApplicationStatus.WITHDRAWN)) {
      applicationRepository.save(application)
    }
  }

  fun applicationExpired(application: ApprovedPremisesApplicationEntity): Boolean {
    if (!updateStatus(application, ApprovedPremisesApplicationStatus.EXPIRED)) {
      return false
    }
    applicationRepository.save(application)
    return true
  }

  fun assessmentCreated(assessment: ApprovedPremisesAssessmentEntity) {
    val status = if (assessment.allocatedToUser == null) {
      ApprovedPremisesApplicationStatus.UNALLOCATED_ASSESSMENT
    } else {
      ApprovedPremisesApplicationStatus.AWAITING_ASSESSMENT
    }
    updateStatus(assessment.application as ApprovedPremisesApplicationEntity, status)
  }

  fun assessmentUpdated(assessment: ApprovedPremisesAssessmentEntity) {
    val application = assessment.application as ApprovedPremisesApplicationEntity

    if (application.status == ApprovedPremisesApplicationStatus.REQUESTED_FURTHER_INFORMATION && assessment.decision == null) {
      return
    } else if (assessment.isWithdrawn) {
      return
    } else if (assessment.decision == null && assessment.data != null) {
      updateStatus(application, ApprovedPremisesApplicationStatus.ASSESSMENT_IN_PROGRESS)
    } else if (assessment.decision == AssessmentDecision.ACCEPTED) {
      updateStatus(application, applicationGetStatusFromArrivalDate(application))
    } else if (assessment.decision == AssessmentDecision.REJECTED) {
      updateStatus(application, ApprovedPremisesApplicationStatus.REJECTED)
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
      updateStatus(clarificationNote.assessment.application as ApprovedPremisesApplicationEntity, ApprovedPremisesApplicationStatus.REQUESTED_FURTHER_INFORMATION)
    }
  }

  fun assessmentClarificationNoteUpdated(clarificationNote: AssessmentClarificationNoteEntity) {
    if (clarificationNote.response != null && clarificationNote.assessment.application is ApprovedPremisesApplicationEntity) {
      updateStatus(clarificationNote.assessment.application as ApprovedPremisesApplicationEntity, ApprovedPremisesApplicationStatus.ASSESSMENT_IN_PROGRESS)
    }
  }

  private fun lastBookingCancelled(application: ApprovedPremisesApplicationEntity) {
    if (updateStatus(application, ApprovedPremisesApplicationStatus.AWAITING_PLACEMENT)) {
      applicationRepository.save(application)
    }
  }

  private fun bookingMade(application: ApprovedPremisesApplicationEntity) {
    if (updateStatus(application, ApprovedPremisesApplicationStatus.PLACEMENT_ALLOCATED)) {
      applicationRepository.save(application)
    }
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
      if (!updateStatus(application, ApprovedPremisesApplicationStatus.PENDING_PLACEMENT_REQUEST)) {
        return
      }
      applicationRepository.save(application)
    }
  }

  private fun updateStatus(application: ApprovedPremisesApplicationEntity, status: ApprovedPremisesApplicationStatus): Boolean {
    if (application.status.isTerminalState()) {
      return false
    }
    application.status = status
    return true
  }
}
