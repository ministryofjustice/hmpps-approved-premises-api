package uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.external

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApprovedPremisesApplicationRepository

@Service
class Cas1ExternalApplicationV2Service(
  private val approvedPremisesApplicationRepository: ApprovedPremisesApplicationRepository,
  private val requestForPlacementOutcomeV2Service: Cas1RequestForPlacementOutcomeV2Service,
) {

  fun getApplicationsByCrn(crn: String): List<ApprovedPremisesApplicationEntity> = approvedPremisesApplicationRepository
    .findByCrnOrderByCreatedAtDesc(crn)

  fun getCurrentResidentPlacement(crn: String) = requestForPlacementOutcomeV2Service.getCurrentResidentPlacement(crn)
}
