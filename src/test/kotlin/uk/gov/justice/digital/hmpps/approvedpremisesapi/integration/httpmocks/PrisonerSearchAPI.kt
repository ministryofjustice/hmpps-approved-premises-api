package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks

import com.github.tomakehurst.wiremock.client.WireMock
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.Prisoner
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase

fun IntegrationTestBase.prisonerSearchAPIMockSuccessfulPrisonerCall(nomsNumber: String, prisoner: Prisoner) = mockSuccessfulGetCallWithJsonResponse(
  url = "/prisoner/$nomsNumber",
  responseBody = prisoner,
)

fun IntegrationTestBase.prisonerSearchAPIMockNotFoundPrisonerCall(nomsNumber: String) = mockUnsuccessfulGetCall(
  url = "/prisoner/$nomsNumber",
  responseStatus = 404,
)

fun IntegrationTestBase.prisonerSearchAPIVerifyPrisonerCalls(nomsNumber: String, times: Int) = wiremockServer.verify(
  WireMock.exactly(times),
  WireMock.getRequestedFor(WireMock.urlPathEqualTo("/prisoner/$nomsNumber")),
)

fun IntegrationTestBase.prisonerSearchAPIMockUnsuccessfulGetPrisonerCall(nomsNumber: String, responseStatus: Int) = mockUnsuccessfulGetCall(
  url = "/prisoner/$nomsNumber",
  responseStatus = responseStatus,
)
