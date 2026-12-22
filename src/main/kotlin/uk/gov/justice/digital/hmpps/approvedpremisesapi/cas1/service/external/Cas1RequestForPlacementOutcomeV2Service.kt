package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.external

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalRequestForPlacementOutcomeDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1PremisesService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1RequestForPlacementService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1SpaceBookingManagementService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.external.Cas1ExternalRequestForPlacementOutcomeV2Transformer
import java.util.UUID

@Service
class Cas1RequestForPlacementOutcomeV2Service(
  private val cas1RequestForPlacementService: Cas1RequestForPlacementService,
  private val cas1PremisesService: Cas1PremisesService,
  private val transformer: Cas1ExternalRequestForPlacementOutcomeV2Transformer,
  private val spaceBookingManagementService: Cas1SpaceBookingManagementService,
  private val approvedPremisesApplicationRepository: ApprovedPremisesApplicationRepository,
) {

  fun getOutcomes(crn: String) = approvedPremisesApplicationRepository.findByCrn(crn).flatMap { application ->
    getOutcomes(application.id)
  }

  fun getOutcomes(applicationId: UUID): List<Cas1ExternalRequestForPlacementOutcomeDto> {
    val rfps = (cas1RequestForPlacementService.getRequestsForPlacementByApplication(applicationId, requestingUser = null, includeAutomaticRequestPendingApproval = false) as CasResult.Success).value

    return rfps.flatMap { rfp ->
      if (rfp.placements.isEmpty()) {
        listOf(
          Cas1ExternalRequestForPlacementOutcomeDto(
            applicationId = applicationId,
            requestForPlacement = transformer.transformToRequestForPlacement(rfp),
            placement = null,
            statusLastUpdated = rfp.statusSetDateTime,
          ),
        )
      } else {
        rfp.placements.map { placement ->
          Cas1ExternalRequestForPlacementOutcomeDto(
            applicationId = applicationId,
            requestForPlacement = transformer.transformToRequestForPlacement(rfp),
            placement = transformer.transformToPlacement(
              placement = placement,
              premises = checkNotNull(cas1PremisesService.findPremisesById(placement.premises.id)) { "Premises ${placement.premises.id} not found" },
            ),
            statusLastUpdated = placement.statusSetDateTime,
          )
        }
      }
    }
  }

  fun getCurrentResidentPlacement(crn: String) = spaceBookingManagementService.findCurrentResidency(crn)?.let { booking ->
    transformer.transformToPlacement(booking)
  }
}
