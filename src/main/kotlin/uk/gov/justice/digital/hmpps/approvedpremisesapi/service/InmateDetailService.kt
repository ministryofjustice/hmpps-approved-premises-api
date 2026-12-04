package uk.gov.justice.digital.hmpps.approvedpremisesapi.service

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.Prisoner
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonerSearchClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonsApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.FeatureFlagService.Companion.FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PrisonerTransformer

/**
 * Single entry point for retrieving [InmateDetail]. Callers should use this
 * instead of calling [PrisonsApiClient] or [PrisonerSearchClient] directly.
 *
 * When the [FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS] flag is enabled the
 * Prisoner Search API is used as the source, otherwise the (cached) Prisons API is used.
 */
@Service
class InmateDetailService(
  private val prisonsApiClient: PrisonsApiClient,
  private val prisonerSearchClient: PrisonerSearchClient,
  private val featureFlagService: FeatureFlagService,
  private val prisonerTransformer: PrisonerTransformer,
) {

  private val log = LoggerFactory.getLogger(this::class.java)

  fun getInmateDetail(crn: String, nomsNumber: String): CasResult<InmateDetail?> = if (featureFlagService.getBooleanFlag(FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS)) {
    getInmateDetailFromPrisonerSearch(crn, nomsNumber)
  } else {
    getInmateDetailFromPrisonsApi(crn, nomsNumber)
  }

  private fun getInmateDetailFromPrisonerSearch(crn: String, nomsNumber: String): CasResult<InmateDetail?> = when (val prisonerResponse = prisonerSearchClient.getPrisoner(nomsNumber)) {
    is ClientResult.Success -> CasResult.Success(prisonerResponse.body.toInmateDetail(crn, nomsNumber))
    is ClientResult.Failure.StatusCode -> when (prisonerResponse.status) {
      HttpStatus.NOT_FOUND -> CasResult.NotFound("InmateDetail", nomsNumber)
      HttpStatus.FORBIDDEN -> CasResult.Unauthorised()
      else -> {
        log.warn("Could not get prisoner from prisoner search for $crn", prisonerResponse.toException())
        CasResult.Success(null)
      }
    }
    is ClientResult.Failure -> {
      log.warn("Could not get prisoner from prisoner search for $crn", prisonerResponse.toException())
      CasResult.Success(null)
    }
  }

  private fun Prisoner.toInmateDetail(crn: String, nomsNumber: String): InmateDetail? {
    val inmateDetail = prisonerTransformer.transformToInmateDetail(this, nomsNumber)
    if (inmateDetail == null) {
      log.warn("Could not map prisoner search status '$status' for $crn to an InmateStatus")
    }
    return inmateDetail
  }

  private fun getInmateDetailFromPrisonsApi(crn: String, nomsNumber: String): CasResult<InmateDetail?> {
    var inmateDetailResponse = prisonsApiClient.getInmateDetailsWithWait(nomsNumber)

    val hasCacheTimedOut = inmateDetailResponse is ClientResult.Failure.PreemptiveCacheTimeout
    if (hasCacheTimedOut) {
      inmateDetailResponse = prisonsApiClient.getInmateDetailsWithCall(nomsNumber)
    }

    fun logFailedResponse(failure: ClientResult.Failure<InmateDetail>) = when (hasCacheTimedOut) {
      true -> log.warn("Could not get inmate details for $crn after cache timed out", failure.toException())
      false -> log.warn("Could not get inmate details for $crn as an unsuccessful response was cached", failure.toException())
    }

    return when (inmateDetailResponse) {
      is ClientResult.Success -> CasResult.Success(inmateDetailResponse.body)
      is ClientResult.Failure.StatusCode -> when (inmateDetailResponse.status) {
        HttpStatus.NOT_FOUND -> CasResult.NotFound("InmateDetail", nomsNumber)
        HttpStatus.FORBIDDEN -> CasResult.Unauthorised()
        else -> {
          logFailedResponse(inmateDetailResponse)
          CasResult.Success(null)
        }
      }
      is ClientResult.Failure -> {
        logFailedResponse(inmateDetailResponse)
        CasResult.Success(null)
      }
    }
  }
}
