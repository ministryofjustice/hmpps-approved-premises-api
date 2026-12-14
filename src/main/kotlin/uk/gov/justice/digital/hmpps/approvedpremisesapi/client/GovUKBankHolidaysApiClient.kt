package uk.gov.justice.digital.hmpps.approvedpremisesapi.client

import com.fasterxml.jackson.databind.json.JsonMapper
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.bankholidaysapi.UKBankHolidays
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.IS_NOT_SUCCESSFUL
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.WebClientConfig

@Component
class GovUKBankHolidaysApiClient(
  @Qualifier("govUKBankHolidaysApiWebClient") webClientConfig: WebClientConfig,
  jsonMapper: JsonMapper,
  webClientCache: WebClientCache,
) : BaseHMPPSClient(webClientConfig, jsonMapper, webClientCache) {
  /**
   * Fetches UK bank holiday dates used for CAS1 and CAS3 working-day calculations.
   */
  @ReferenceDataDocumentation(
    sourceType = ReferenceDataSourceType.UPSTREAM_API,
    internalOnly = true,
    masteredBy = "Gov UK Bank Holiday",
    usedBy = "cas1, cas3",
    examples = [],
    upstreamApiName = "GOV.UK Bank Holidays",
    upstreamApiPath = "/bank-holidays.json",
    cacheName = "ukBankHolidaysCache",
    consumers = ["WorkingDayService"],
  )
  @Cacheable(value = ["ukBankHolidaysCache"], unless = IS_NOT_SUCCESSFUL)
  fun getUKBankHolidays() = getRequest<UKBankHolidays> {
    path = "/bank-holidays.json"
  }
}
