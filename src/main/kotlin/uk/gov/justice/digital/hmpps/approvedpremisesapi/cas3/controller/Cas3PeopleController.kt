package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.controller

import io.swagger.v3.oas.annotations.Operation
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.NotFoundProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderRisksService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.SentryService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.RisksTransformer

@Cas3Controller
class Cas3PeopleController(
  private val caseService: CaseService,
  private val offenderRisksService: OffenderRisksService,
  private val sentryService: SentryService,
  private val risksTransformer: RisksTransformer,
) {
  @Operation(
    summary = "Returns a risk profile for a Person.",
    description = "Returns a 404 if a case for the CRN has not been previously registered in CAS.",
  )
  @GetMapping("/people/{crn}/risk-profile")
  fun getPersonRiskProfile(@PathVariable crn: String): ResponseEntity<uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PersonRisks> {
    val case = caseService.getCase(crn)
      ?: throw NotFoundProblem(crn, "Case").also { sentryService.captureException(it) }

    val personRisks = offenderRisksService.getPersonRisks(case)

    return ResponseEntity.ok(
      risksTransformer.transformDomainToApi(
        personRisks,
        crn,
      ),
    )
  }
}
