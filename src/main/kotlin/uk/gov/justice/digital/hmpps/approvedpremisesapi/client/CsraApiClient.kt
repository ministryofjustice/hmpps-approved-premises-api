package uk.gov.justice.digital.hmpps.approvedpremisesapi.client

import com.fasterxml.jackson.databind.json.JsonMapper
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi.CsraHistory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.WebClientConfig

@Component
class CsraApiClient(
  @Qualifier("csraApiWebClient") webClientConfig: WebClientConfig,
  jsonMapper: JsonMapper,
  webClientCache: WebClientCache,
) : BaseHMPPSClient(webClientConfig, jsonMapper, webClientCache) {
  fun getCsraHistory(prisonerNumber: String, page: Int, size: Int) = getRequest<CsraHistory> {
    path = "/csra-review/prisoner/$prisonerNumber/history?page=$page&size=$size"
  }
}
