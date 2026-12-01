package uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.external

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalCaseSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.external.Cas1ExternalApplicationV2Transformer

@Service
class Cas1ExternalCaseService(
  private val cas1ExternalApplicationV2Service: Cas1ExternalApplicationV2Service,
  private val requestForPlacementOutcomeV2Service: Cas1RequestForPlacementOutcomeV2Service,
  private val transformer: Cas1ExternalApplicationV2Transformer,
) {

  fun getCaseSummary(crn: String): Cas1ExternalCaseSummaryDto? {
    val applications = cas1ExternalApplicationV2Service.getApplicationsByCrn(crn).map {
      transformer.transformToApplicationV2(
        application = it,
        upcomingRequestForPlacement = null,
        requestForPlacementHistory = emptyList(),
      )
    }
    val residence = cas1ExternalApplicationV2Service.getCurrentResidentPlacement(crn)
    val requestForPlacements = requestForPlacementOutcomeV2Service
      .getOutcomes(crn)

    return if (applications.isNotEmpty() || residence != null || requestForPlacements.isNotEmpty()) {
      Cas1ExternalCaseSummaryDto(applications, requestForPlacements, residence)
    } else {
      null
    }
  }
}
