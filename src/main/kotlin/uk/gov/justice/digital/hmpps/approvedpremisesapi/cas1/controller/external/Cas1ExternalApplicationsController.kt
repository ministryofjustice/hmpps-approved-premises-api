package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.controller.external

import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalCaseSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.external.Cas1ExternalCaseService

@Cas1ExternalController
class Cas1ExternalApplicationsController(
  private val cas1ExternalCaseService: Cas1ExternalCaseService,
) {
  @PreAuthorize("hasRole('APPROVED_PREMISES__SINGLE_ACCOMMODATION_SERVICE')")
  @GetMapping("/cases/{crn}/summary")
  fun getCaseSummary(
    @PathVariable crn: String,
  ): ResponseEntity<Cas1ExternalCaseSummaryDto> = cas1ExternalCaseService.getCaseSummary(crn)
    ?.let { ResponseEntity.ok(it) }
    ?: ResponseEntity.noContent().build()
}
