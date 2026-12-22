package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.external

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationRepository

@Service
class Cas1ExternalApplicationV2Service(
  private val approvedPremisesApplicationRepository: ApprovedPremisesApplicationRepository,
  private val requestForPlacementOutcomeV2Service: Cas1RequestForPlacementOutcomeV2Service,
) {

  fun getApplicationsByCrn(crn: String): List<ApprovedPremisesApplicationEntity> = approvedPremisesApplicationRepository
    .findByCrnOrderByCreatedAtDesc(crn)

  fun getCurrentResidentPlacement(crn: String) = requestForPlacementOutcomeV2Service.getCurrentResidentPlacement(crn)
}
