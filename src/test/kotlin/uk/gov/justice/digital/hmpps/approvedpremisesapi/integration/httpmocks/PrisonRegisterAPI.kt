package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks

import com.github.tomakehurst.wiremock.client.WireMock
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonregister.PrisonDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase

fun IntegrationTestBase.prisonRegisterMockSuccessfulPrisonCall(prison: PrisonDetails) = mockSuccessfulGetCallWithJsonResponse(
  url = "/prisons/id/${prison.prisonId}",
  responseBody = prison,
)

fun IntegrationTestBase.prisonRegisterVerifyPrisonCalls(prisonId: String, times: Int) = wiremockServer.verify(
  WireMock.exactly(times),
  WireMock.getRequestedFor(WireMock.urlEqualTo("/prisons/id/$prisonId"))
    .withoutHeader("Authorization"),
)
