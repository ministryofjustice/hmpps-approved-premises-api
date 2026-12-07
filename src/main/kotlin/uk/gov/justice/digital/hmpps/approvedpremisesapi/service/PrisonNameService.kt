package uk.gov.justice.digital.hmpps.approvedpremisesapi.service

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonRegisterClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonregister.PrisonDetails

@Service
class PrisonNameService(
  private val prisonRegisterClient: PrisonRegisterClient,
) {
  private val log = LoggerFactory.getLogger(this::class.java)

  fun getPrisonName(prisonCode: String): String? = getPrison(prisonCode)?.prisonName

  fun getPrison(prisonCode: String): PrisonDetails? = when (val result = prisonRegisterClient.getPrisonById(prisonCode)) {
    is ClientResult.Success -> result.body
    is ClientResult.Failure -> {
      val error = result.toException()
      log.warn("Prison register lookup failed for prison code '$prisonCode': ${error.message}", error.cause)
      null
    }
  }
}
