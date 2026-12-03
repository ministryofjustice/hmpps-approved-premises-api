package uk.gov.justice.digital.hmpps.approvedpremisesapi.service

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PersonTransformer

@Service
class OffenderDetailService(
  private val inmateDetailService: InmateDetailService,
  private val personTransformer: PersonTransformer,
  private val offenderService: OffenderService,
) {

  fun getPersonInfoResult(
    crn: String,
    laoStrategy: LaoStrategy,
    includeTier: Boolean = true,
  ): PersonInfoResult = when (val personSummaryInfo = offenderService.getPersonSummaryInfoResult(crn, laoStrategy, includeTier)) {
    is PersonSummaryInfoResult.Success.Full -> {
      val inmateDetails = personSummaryInfo.summary.nomsId?.let { nomsNumber ->
        when (val inmateDetailsResult = inmateDetailService.getInmateDetail(crn, nomsNumber)) {
          is CasResult.Success -> inmateDetailsResult.value
          else -> null
        }
      }
      personTransformer.personSummaryInfoResultToPersonInfoResult(personSummaryInfo, inmateDetails)
    }

    is PersonSummaryInfoResult.Success.Restricted,
    is PersonSummaryInfoResult.NotFound,
    ->
      personTransformer.personSummaryInfoResultToPersonInfoResult(personSummaryInfo, null)
  }
}
