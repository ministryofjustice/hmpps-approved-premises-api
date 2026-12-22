package uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer

import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacement
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacementStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacementType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SentenceTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SituationOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1AuthorisedPlacementPeriod
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1RequestedPlacementPeriod
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1SpaceBookingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1WithdrawableService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.Cas1AssessmentTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.Cas1SpaceBookingTransformer

@Component
class RequestForPlacementTransformer(
  private val jsonMapper: JsonMapper,
  private val cas1AssessmentTransformer: Cas1AssessmentTransformer,
  private val cas1WithdrawableService: Cas1WithdrawableService,
  private val cas1SpaceBookingRepository: Cas1SpaceBookingRepository,
  private val cas1SpaceBookingTransformer: Cas1SpaceBookingTransformer,
) {
  fun transformPlacementApplicationEntityToApi(
    placementApplicationEntity: PlacementApplicationEntity,
    user: UserEntity?,
  ): RequestForPlacement {
    val statusAndWhen = placementApplicationEntity.getStatus()
    val requestedPlacementPeriod = Cas1RequestedPlacementPeriod(
      arrival = placementApplicationEntity.expectedArrival!!,
      arrivalFlexible = placementApplicationEntity.expectedArrivalFlexible,
      duration = placementApplicationEntity.requestedDuration,
    )
    val authorisedPlacementPeriod = placementApplicationEntity.authorisedDuration?.let {
      Cas1AuthorisedPlacementPeriod(
        arrival = placementApplicationEntity.expectedArrival!!,
        arrivalFlexible = placementApplicationEntity.expectedArrivalFlexible,
        duration = it,
      )
    }
    val canonicalPlacementPeriod = Cas1RequestedPlacementPeriod(
      arrival = requestedPlacementPeriod.arrival,
      arrivalFlexible = requestedPlacementPeriod.arrivalFlexible,
      duration = authorisedPlacementPeriod?.duration ?: requestedPlacementPeriod.duration,
    )
    return RequestForPlacement(
      id = placementApplicationEntity.id,
      createdByUserId = placementApplicationEntity.createdByUser.id,
      createdAt = placementApplicationEntity.createdAt.toInstant(),
      isWithdrawn = placementApplicationEntity.isWithdrawn,
      type = if (placementApplicationEntity.automatic) {
        RequestForPlacementType.automatic
      } else {
        RequestForPlacementType.manual
      },
      canonicalPlacementPeriod = canonicalPlacementPeriod,
      requestedPlacementPeriod = requestedPlacementPeriod,
      authorisedPlacementPeriod = authorisedPlacementPeriod,
      submittedAt = placementApplicationEntity.submittedAt!!.toInstant(),
      requestReviewedAt = placementApplicationEntity.decisionMadeAt?.toInstant(),
      document = placementApplicationEntity.document?.let(jsonMapper::readTree),
      canBeDirectlyWithdrawn = user?.let { cas1WithdrawableService.isDirectlyWithdrawable(placementApplicationEntity, it) } ?: false,
      withdrawalReason = placementApplicationEntity.withdrawalReason?.apiValue,
      withdrawalDate = placementApplicationEntity.withdrawalOccurredAt,
      rejectionReason = placementApplicationEntity.decisionSummary.takeIf { placementApplicationEntity.decision == PlacementApplicationDecision.REJECTED },
      status = statusAndWhen.status.toApi(),
      statusSetDate = statusAndWhen.occurredAt.toLocalDate(),
      statusSetDateTime = statusAndWhen.occurredAt,
      sentenceType = placementApplicationEntity.sentenceType?.let { SentenceTypeOption.valueOf(it) },
      releaseType = placementApplicationEntity.releaseType?.apiType,
      situation = placementApplicationEntity.situation?.let { SituationOption.valueOf(it) },
      decision = placementApplicationEntity.decision,
      submittedBy = cas1AssessmentTransformer.transformToStaffDto(placementApplicationEntity.createdByUser),
      placements = placementApplicationEntity.placementRequest?.let { placementRequest ->
        cas1SpaceBookingRepository.findByPlacementRequestId(placementRequest.id)
          .map { cas1SpaceBookingTransformer.transformToCas1SpaceBookingShortSummary(it) }
      } ?: emptyList(),
    )
  }

  private fun PlacementApplicationEntity.Status.toApi() = when (this) {
    PlacementApplicationEntity.Status.REQUEST_UNSUBMITTED -> error("Unsubmitted placement requests cannot be mapped")
    PlacementApplicationEntity.Status.REQUEST_REJECTED -> RequestForPlacementStatus.requestRejected
    PlacementApplicationEntity.Status.REQUEST_SUBMITTED -> RequestForPlacementStatus.requestSubmitted
    PlacementApplicationEntity.Status.AWAITING_MATCH -> RequestForPlacementStatus.awaitingMatch
    PlacementApplicationEntity.Status.REQUEST_WITHDRAWN -> RequestForPlacementStatus.requestWithdrawn
    PlacementApplicationEntity.Status.PLACEMENT_BOOKED -> RequestForPlacementStatus.placementBooked
  }
}
