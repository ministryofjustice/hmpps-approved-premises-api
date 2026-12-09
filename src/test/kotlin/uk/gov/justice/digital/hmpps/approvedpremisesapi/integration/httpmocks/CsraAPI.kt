package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks

import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi.CsraHistory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase

fun IntegrationTestBase.csraApiMockSuccessfulCsraHistoryCall(
  nomsNumber: String,
  page: Int,
  size: Int,
  csraHistory: CsraHistory,
) = mockSuccessfulGetCallWithJsonResponse(
  url = "/csra-review/prisoner/$nomsNumber/history?page=$page&size=$size",
  responseBody = csraHistory,
)

fun IntegrationTestBase.csraApiMockNotFoundCsraHistoryCall(
  nomsNumber: String,
  page: Int,
  size: Int,
) = mockUnsuccessfulGetCall(
  url = "/csra-review/prisoner/$nomsNumber/history?page=$page&size=$size",
  responseStatus = 404,
)
