package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult.Failure.StatusCode
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.Prisoner
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonerSearchClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonsApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.InmateDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PrisonerFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.FeatureFlagService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.FeatureFlagService.Companion.FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PrisonerTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.assertThatCasResult

class InmateDetailServiceTest {
  private val mockPrisonsApiClient = mockk<PrisonsApiClient>()
  private val mockPrisonerSearchClient = mockk<PrisonerSearchClient>()
  private val mockFeatureFlagService = mockk<FeatureFlagService>()
  private val mockPrisonerTransformer = mockk<PrisonerTransformer>()

  private val service = InmateDetailService(mockPrisonsApiClient, mockPrisonerSearchClient, mockFeatureFlagService, mockPrisonerTransformer)

  companion object {
    const val CRN = "CRN123"
    const val NOMS_NUMBER = "NOMS321"

    @JvmStatic
    fun unexpectedFailures(): List<ClientResult.Failure<InmateDetail>> = listOf(
      StatusCode(HttpMethod.GET, "/api/offenders/$NOMS_NUMBER", HttpStatus.INTERNAL_SERVER_ERROR, null),
      StatusCode(HttpMethod.GET, "/api/offenders/$NOMS_NUMBER", HttpStatus.BAD_GATEWAY, null),
      ClientResult.Failure.CachedValueUnavailable(NOMS_NUMBER),
      ClientResult.Failure.Other(HttpMethod.GET, "/api/offenders/$NOMS_NUMBER", RuntimeException("boom")),
    )

    @JvmStatic
    fun unexpectedPrisonerSearchFailures(): List<ClientResult.Failure<Prisoner>> = listOf(
      StatusCode(HttpMethod.GET, "/prisoner/$NOMS_NUMBER", HttpStatus.INTERNAL_SERVER_ERROR, null),
      StatusCode(HttpMethod.GET, "/prisoner/$NOMS_NUMBER", HttpStatus.BAD_GATEWAY, null),
      StatusCode(HttpMethod.GET, "/prisoner/$NOMS_NUMBER", HttpStatus.UNAUTHORIZED, null),
      ClientResult.Failure.Other(HttpMethod.GET, "/prisoner/$NOMS_NUMBER", RuntimeException("boom")),
    )
  }

  @Nested
  inner class GetInmateDetailUsingPrisonerSearch {

    @BeforeEach
    fun setup() {
      every { mockFeatureFlagService.getBooleanFlag(FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS) } returns true
    }

    @Test
    fun `returns the transformed prisoner and does not call prisons API`() {
      val prisoner = PrisonerFactory().produce()
      val inmateDetail = InmateDetailFactory().withOffenderNo(NOMS_NUMBER).produce()

      every { mockPrisonerSearchClient.getPrisoner(NOMS_NUMBER) } returns ClientResult.Success(HttpStatus.OK, prisoner)
      every { mockPrisonerTransformer.transformToInmateDetail(prisoner, NOMS_NUMBER) } returns inmateDetail

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().withValueEqualTo(inmateDetail)
      verify(exactly = 0) { mockPrisonsApiClient.getInmateDetailsWithWait(any()) }
      verify(exactly = 0) { mockPrisonsApiClient.getInmateDetailsWithCall(any()) }
    }

    @Test
    fun `returns Success with null value when the prisoner cannot be transformed`() {
      val prisoner = PrisonerFactory().withStatus("UNKNOWN").produce()

      every { mockPrisonerSearchClient.getPrisoner(NOMS_NUMBER) } returns ClientResult.Success(HttpStatus.OK, prisoner)
      every { mockPrisonerTransformer.transformToInmateDetail(prisoner, NOMS_NUMBER) } returns null

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().with { assertThat(it).isNull() }
    }

    @Test
    fun `returns NotFound when prisoner search returns 404`() {
      every { mockPrisonerSearchClient.getPrisoner(NOMS_NUMBER) } returns
        StatusCode(HttpMethod.GET, "/prisoner/$NOMS_NUMBER", HttpStatus.NOT_FOUND, null)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isNotFound("InmateDetail", NOMS_NUMBER)
    }

    @Test
    fun `returns Unauthorised when prisoner search returns 403`() {
      every { mockPrisonerSearchClient.getPrisoner(NOMS_NUMBER) } returns
        StatusCode(HttpMethod.GET, "/prisoner/$NOMS_NUMBER", HttpStatus.FORBIDDEN, null)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isUnauthorised()
    }

    @ParameterizedTest
    @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service.InmateDetailServiceTest#unexpectedPrisonerSearchFailures")
    fun `returns Success with null value for any other failure`(failure: ClientResult.Failure<Prisoner>) {
      every { mockPrisonerSearchClient.getPrisoner(NOMS_NUMBER) } returns failure

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().with { assertThat(it).isNull() }
    }
  }

  @Nested
  inner class GetInmateDetailUsingPrisonsApi {

    @BeforeEach
    fun setup() {
      every { mockFeatureFlagService.getBooleanFlag(FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS) } returns false
    }

    @Test
    fun `returns NotFound when prisons API returns 404`() {
      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns
        StatusCode(HttpMethod.GET, "/api/offenders/$NOMS_NUMBER", HttpStatus.NOT_FOUND, null)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isNotFound("InmateDetail", NOMS_NUMBER)
    }

    @Test
    fun `returns Unauthorised when prisons API returns 403`() {
      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns
        StatusCode(HttpMethod.GET, "/api/offenders/$NOMS_NUMBER", HttpStatus.FORBIDDEN, null)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isUnauthorised()
    }

    @ParameterizedTest
    @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service.InmateDetailServiceTest#unexpectedFailures")
    fun `returns Success with null value for any other failure`(failure: ClientResult.Failure<InmateDetail>) {
      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns failure

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().with { assertThat(it).isNull() }
    }

    @Test
    fun `returns Success with cached value without calling prisons API`() {
      val inmateDetail = createInmateDetail()

      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns ClientResult.Success(HttpStatus.OK, inmateDetail)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().withValueEqualTo(inmateDetail)
      verify(exactly = 0) { mockPrisonsApiClient.getInmateDetailsWithCall(any()) }
      verify(exactly = 0) { mockPrisonerSearchClient.getPrisoner(any()) }
    }

    @Test
    fun `calls prisons API when cache times out and returns Success`() {
      val inmateDetail = createInmateDetail()

      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns
        ClientResult.Failure.PreemptiveCacheTimeout("inmateDetails", NOMS_NUMBER, 0)
      every { mockPrisonsApiClient.getInmateDetailsWithCall(NOMS_NUMBER) } returns ClientResult.Success(HttpStatus.OK, inmateDetail)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().withValueEqualTo(inmateDetail)
    }

    @Test
    fun `returns NotFound when cache times out and prisons API returns 404`() {
      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns
        ClientResult.Failure.PreemptiveCacheTimeout("inmateDetails", NOMS_NUMBER, 0)
      every { mockPrisonsApiClient.getInmateDetailsWithCall(NOMS_NUMBER) } returns
        StatusCode(HttpMethod.GET, "/api/offenders/$NOMS_NUMBER", HttpStatus.NOT_FOUND, null)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isNotFound("InmateDetail", NOMS_NUMBER)
    }

    @Test
    fun `returns Success with null value when cache times out and prisons API call also times out`() {
      every { mockPrisonsApiClient.getInmateDetailsWithWait(NOMS_NUMBER) } returns
        ClientResult.Failure.PreemptiveCacheTimeout("inmateDetails", NOMS_NUMBER, 0)
      every { mockPrisonsApiClient.getInmateDetailsWithCall(NOMS_NUMBER) } returns
        ClientResult.Failure.PreemptiveCacheTimeout("inmateDetails", NOMS_NUMBER, 0)

      val result = service.getInmateDetail(CRN, NOMS_NUMBER)

      assertThatCasResult(result).isSuccess().with { assertThat(it).isNull() }
    }
  }

  private fun createInmateDetail() = InmateDetailFactory()
    .withOffenderNo(NOMS_NUMBER)
    .withAssignedLivingUnit(
      AssignedLivingUnit(
        agencyId = "AGY",
        locationId = 89,
        description = "AGENCY DESCRIPTION",
        agencyName = "AGENCY NAME",
      ),
    )
    .produce()
}
