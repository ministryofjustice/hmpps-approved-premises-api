package uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1AuthorisedPlacementPeriod
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.PlacementApplicationDecisionDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.PlacementApplicationDecisionEnvelope
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.internal.AuthorisedPlacementPeriod
import java.util.UUID

@Service
class Cas1PlacementApplicationValidationService(
  private val placementApplicationRepository: PlacementApplicationRepository,
) {

  @SuppressWarnings("ReturnCount", "CyclomaticComplexMethod")
  fun validateDecision(
    id: UUID,
    decisionEnvelope: PlacementApplicationDecisionEnvelope,
    user: UserEntity,
  ): CasResult<ValidatedDecision> {
    val placementApplicationEntity =
      placementApplicationRepository.findByIdOrNull(id) ?: return CasResult.NotFound(
        entityType = "PlacementApplication",
        id = id.toString(),
      )

    if (placementApplicationEntity.allocatedToUser?.id != user.id) {
      return CasResult.Unauthorised()
    }

    if (placementApplicationEntity.decision != null) {
      return CasResult.GeneralValidationError("This application has already had a decision set")
    }

    val decisionDto = decisionEnvelope.decision
    if (decisionDto == PlacementApplicationDecisionDto.withdraw || decisionDto == PlacementApplicationDecisionDto.withdrawnByPp) {
      return CasResult.GeneralValidationError("Decision $decisionDto is not supported")
    }

    if (decisionDto == PlacementApplicationDecisionDto.rejected) {
      return CasResult.Success(
        ValidatedDecision.ValidatedRejection(
          placementApplication = placementApplicationEntity,
        ),
      )
    } else {
      // once the ui starts providing a value for acceptance we'll change this validation to ensure
      // acceptance value is always provided, regardless of requestedDuration
      if (placementApplicationEntity.requestedDuration == null && decisionEnvelope.acceptance == null) {
        return CasResult.GeneralValidationError("Acceptance with a duration is required when requested duration is null")
      }

      // the null handling is temporary and only required until the ui starts always providing a value for acceptance
      // remove CyclomaticComplexMethod supression once null handling is removed
      val authorisedPlacementPeriod = decisionEnvelope.acceptance?.authorisedPlacementPeriod
        ?: Cas1AuthorisedPlacementPeriod(
          arrival = placementApplicationEntity.expectedArrival!!,
          arrivalFlexible = placementApplicationEntity.expectedArrivalFlexible,
          duration = placementApplicationEntity.requestedDuration!!,
        )

      if (authorisedPlacementPeriod.arrival != placementApplicationEntity.expectedArrival) {
        return CasResult.GeneralValidationError("Cannot change arrival date")
      }

      if (authorisedPlacementPeriod.arrivalFlexible != placementApplicationEntity.expectedArrivalFlexible) {
        return CasResult.GeneralValidationError("Cannot change the value set for 'arrivalFlexible'")
      }

      if (authorisedPlacementPeriod.duration <= 0) {
        return CasResult.GeneralValidationError("Authorised duration must be greater than 0")
      }

      if (placementApplicationEntity.requestedDuration != null && authorisedPlacementPeriod.duration != placementApplicationEntity.requestedDuration) {
        return CasResult.GeneralValidationError("Authorised duration must match the requested duration")
      }

      return CasResult.Success(
        ValidatedDecision.ValidatedAcceptance(
          placementApplicationEntity,
          AuthorisedPlacementPeriod(
            arrival = authorisedPlacementPeriod.arrival,
            arrivalFlexible = authorisedPlacementPeriod.arrivalFlexible,
            duration = authorisedPlacementPeriod.duration,
          ),
        ),
      )
    }
  }

  sealed interface ValidatedDecision {
    val placementApplication: PlacementApplicationEntity
    data class ValidatedAcceptance(
      override val placementApplication: PlacementApplicationEntity,
      val authorisedPlacementPeriod: AuthorisedPlacementPeriod,
    ) : ValidatedDecision
    data class ValidatedRejection(
      override val placementApplication: PlacementApplicationEntity,
    ) : ValidatedDecision
  }
}
