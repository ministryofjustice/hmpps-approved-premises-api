package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.external

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.EventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.external.Cas2ArrivalEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.external.Cas2ArrivalEventDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ServiceName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ExternalApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ExternalCaseSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ExternalSubmittedApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2MarkedAsArrived
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2StaffDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2UserTypeDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2ApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.DomainEvent
import java.time.Instant
import java.util.UUID

@Service
class Cas2ExternalApplicationService(
  private val cas2ApplicationRepository: Cas2ApplicationRepository,
  private val cas2ApplicationService: Cas2ApplicationService,
  private val cas2ExternalDomainEventService: Cas2ExternalDomainEventService,
  @Value("\${url-templates.frontend.cas2v2.application}") private val applicationUrlTemplate: String,
  @Value("\${url-templates.frontend.cas2v2.application-overview}") private val submittedApplicationUrlTemplate: String,
) {

  fun getCurrentApplication(crn: String): Cas2ExternalApplicationDto? {
    val allApplicationsForCrn = cas2ApplicationRepository.findByCrnAndCohortsNewestFirst(crn, Cas2Cohort.isr())
    val currentApplication = allApplicationsForCrn.firstOrNull { !cas2ApplicationService.isArchived(it) } ?: return null

    return toExternalApplicationDto(
      application = currentApplication,
      archived = false,
    )
  }

  fun getCaseSummary(crn: String): Cas2ExternalCaseSummaryDto? {
    val allApplicationsForCrn = cas2ApplicationRepository.findByCrnAndCohortsNewestFirst(crn, Cas2Cohort.isr())

    if (allApplicationsForCrn.isEmpty()) {
      return null
    }

    val awaitingArrivalApplicationIds = allApplicationsForCrn
      .filter { it.statusUpdates?.firstOrNull()?.status == Cas2AssessmentStatus.AWAITING_ARRIVAL }
      .map { it.id }

    val arrivalEventsByApplicationId = if (awaitingArrivalApplicationIds.isNotEmpty()) {
      cas2ExternalDomainEventService.getArrivalEventsFromApplicationIds(awaitingArrivalApplicationIds)
    } else {
      emptyMap()
    }

    return Cas2ExternalCaseSummaryDto(
      applications = allApplicationsForCrn.map { application ->
        toExternalApplicationDto(
          application = application,
          archived = cas2ApplicationService.isArchived(application),
          arrivalEventsByApplicationId = arrivalEventsByApplicationId,
        )
      },
    )
  }

  fun recordArrival(crn: String, applicationId: UUID, arrivedByUsername: String, arrivalDateTime: Instant): CasResult<Unit> {
    val applications = cas2ApplicationRepository.findAllByCrnAndSubmittedAtIsNotNullAndAssessmentIdIsNotNull(crn)

    if (applications.isEmpty()) {
      return CasResult.NotFound("CRN", crn)
    } else if (!applications.contains(applications.firstOrNull { it.id == applicationId })) {
      return CasResult.NotFound("application", applicationId.toString())
    }

    if (arrivalDateTime.isAfter(Instant.now())) {
      return CasResult.FieldValidationError(mapOf(arrivalDateTime.toString() to "cannot be in the future"))
    }

    val domainEventId = UUID.randomUUID()
    val eventOccurredAt = Instant.now()

    cas2ExternalDomainEventService.saveArrivalDomainEvent(
      DomainEvent(
        id = domainEventId,
        applicationId = applicationId,
        crn = crn,
        nomsNumber = null,
        occurredAt = eventOccurredAt,
        data = Cas2ArrivalEvent(
          id = domainEventId,
          timestamp = eventOccurredAt,
          eventType = EventType.arrived,
          eventDetails = Cas2ArrivalEventDetails(
            markedAsArrivedDateTime = arrivalDateTime,
            arrivedByUsername = arrivedByUsername,
          ),
        ),
      ),
    )

    return CasResult.Success(Unit)
  }

  private fun getSubmittedApplication(
    mostRecent: Cas2ApplicationEntity,
    arrivalEventsByApplicationId: Map<UUID, DomainEvent<Cas2ArrivalEvent>> = emptyMap(),
  ) = if (mostRecent.submittedAt != null) {
    val statusUpdate = mostRecent
      .statusUpdates
      ?.firstOrNull()

    val offerDeclinedReason = if (statusUpdate?.status == Cas2AssessmentStatus.OFFER_DECLINED) {
      statusUpdate.statusUpdateDetails?.first()?.statusDetail(
        statusId = statusUpdate.statusId,
        service = ServiceName.cas2v2,
      )?.label
    } else {
      null
    }

    val cancelledReason = if (statusUpdate?.status == Cas2AssessmentStatus.CANCELLED) {
      statusUpdate.statusUpdateDetails?.first()?.statusDetail(
        statusId = statusUpdate.statusId,
        service = ServiceName.cas2v2,
      )?.label
    } else {
      null
    }

    val markedAsArrived = if (statusUpdate?.status == Cas2AssessmentStatus.AWAITING_ARRIVAL) {
      (arrivalEventsByApplicationId[mostRecent.id] ?: cas2ExternalDomainEventService.getArrivalEventFromApplicationId(mostRecent.id))
        ?.data
        ?.eventDetails
        ?.let { eventDetails ->
          Cas2MarkedAsArrived(
            dateTime = eventDetails.markedAsArrivedDateTime,
            arrivedByUsername = eventDetails.arrivedByUsername,
          )
        }
    } else {
      null
    }

    Cas2ExternalSubmittedApplicationDto(
      latestAssessmentStatus = statusUpdate?.status?.apiName,
      submittedAt = mostRecent.submittedAt!!,
      offerDeclinedReason = offerDeclinedReason,
      cancelledReason = cancelledReason,
      markedAsArrived = markedAsArrived,
    )
  } else {
    null
  }

  private fun getUiUrl(mostRecent: Cas2ApplicationEntity) = if (mostRecent.submittedAt != null) {
    submittedApplicationUrlTemplate.replace("#id", mostRecent.id.toString())
  } else {
    applicationUrlTemplate.replace("#id", mostRecent.id.toString())
  }

  private fun toExternalApplicationDto(
    application: Cas2ApplicationEntity,
    archived: Boolean,
    arrivalEventsByApplicationId: Map<UUID, DomainEvent<Cas2ArrivalEvent>> = emptyMap(),
  ) = Cas2ExternalApplicationDto(
    archived = archived,
    uiUrl = getUiUrl(application),
    id = application.id,
    submittedApplication = getSubmittedApplication(
      mostRecent = application,
      arrivalEventsByApplicationId = arrivalEventsByApplicationId,
    ),
    createdAt = application.createdAt,
    cohort = application.cohort?.apiType,
    createdBy = Cas2StaffDto(
      username = application.createdByUser.username,
      deliusStaffCode = application.createdByUser.deliusStaffCode,
      name = application.createdByUser.name,
      nomisStaffId = application.createdByUser.nomisStaffId,
      userType = when (application.createdByUser.userType) {
        Cas2UserType.DELIUS -> Cas2UserTypeDto.DELIUS
        Cas2UserType.NOMIS -> Cas2UserTypeDto.NOMIS
        Cas2UserType.EXTERNAL -> Cas2UserTypeDto.EXTERNAL
      },
    ),
  )
}
