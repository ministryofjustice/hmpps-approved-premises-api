package uk.gov.justice.digital.hmpps.approvedpremisesapi.client

import com.fasterxml.jackson.databind.json.JsonMapper
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonregister.PrisonDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.IS_NOT_SUCCESSFUL
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.WebClientConfig

@Component
class PrisonRegisterClient(
  @Qualifier("prisonRegisterApiWebClient") webClientConfig: WebClientConfig,
  jsonMapper: JsonMapper,
  webClientCache: WebClientCache,
) : BaseHMPPSClient(webClientConfig, jsonMapper, webClientCache) {

  /**
   * Fetches prison details used by CAS2 HDC to resolve prison names.
   */
  @ReferenceDataDocumentation(
    sourceType = ReferenceDataSourceType.UPSTREAM_API,
    usage = ReferenceDataUsage.INTERNAL,
    masteredBy = "Prison Register API",
    usedBy = "cas2-hdc",
    examples = [],
    apiName = "Prison Register",
    apiPath = "/prisons/id/{prisonId}",
    cacheName = "prisonsCache",
    consumers = ["PrisonNameService"],
  )
  @Cacheable(value = ["prisonsCache"], unless = IS_NOT_SUCCESSFUL)
  fun getPrisonById(prisonId: String) = getRequest<PrisonDetails> {
    path = "/prisons/id/$prisonId"
  }
}
