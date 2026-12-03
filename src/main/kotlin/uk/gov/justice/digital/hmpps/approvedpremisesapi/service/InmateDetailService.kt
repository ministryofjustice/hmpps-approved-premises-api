package uk.gov.justice.digital.hmpps.approvedpremisesapi.service

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonsApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult

/**
 * Single entry point for retrieving [InmateDetail]. Callers should use this
 * instead of calling [PrisonsApiClient] directly.
 */
@Service
class InmateDetailService(
  private val prisonsApiClient: PrisonsApiClient,
) {

  private val log = LoggerFactory.getLogger(this::class.java)

  fun getInmateDetail(crn: String, nomsNumber: String): CasResult<InmateDetail?> {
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
