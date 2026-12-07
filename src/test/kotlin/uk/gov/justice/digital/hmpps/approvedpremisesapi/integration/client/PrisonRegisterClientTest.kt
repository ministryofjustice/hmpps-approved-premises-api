package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.client

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestPropertySource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.PrisonNameService

@TestPropertySource(properties = ["spring.cache.type=redis"])
class PrisonRegisterClientTest : IntegrationTestBase() {
  @Autowired
  private lateinit var prisonNameService: PrisonNameService

  @Test
  fun `resolves and caches a prison from the register without authentication`() {
    mockSuccessfulGetCallWithJsonStringResponse(
      url = "/prisons/id/MDI",
      responseBody = """
        {
          "prisonId": "MDI",
          "prisonName": "Moorland HMP",
          "prisonDescription": "Moorland",
          "active": true,
          "male": true,
          "female": false,
          "contracted": false,
          "lthse": false,
          "types": [{"code": "HMP", "description": "His Majesty's Prison"}],
          "categories": ["C"],
          "addresses": [{"id": 123, "town": "Doncaster", "postcode": "DN7 6BW", "country": "England"}],
          "operators": [{"name": "HMPPS"}],
          "currentOperator": {"id": 1, "name": "HMPPS"}
        }
      """.trimIndent(),
    )

    val first = prisonNameService.getPrison("MDI")
    val cached = prisonNameService.getPrison("MDI")

    assertThat(first?.prisonId).isEqualTo("MDI")
    assertThat(first?.prisonName).isEqualTo("Moorland HMP")
    assertThat(cached).isEqualTo(first)
  }
}
