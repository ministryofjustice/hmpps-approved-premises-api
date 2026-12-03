package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.unit.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2UserService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2v2OffenderSearchResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.transformer.Cas2PersonTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ApDeliusContextApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult.Failure.StatusCode
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.CaseSummaries
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.CaseSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.factory.TierDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.TierService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas2LaoStrategy

class Cas2OffenderServiceTest {
  private val mockApDeliusContextApiClient = mockk<ApDeliusContextApiClient>()
  private val mockTierService = mockk<TierService>()
  private val mockOffenderService = mockk<OffenderService>()
  private val mockLaoService = mockk<LaoService>()
  private val mockCas2UserService = mockk<Cas2UserService>()

  private val cas2PersonTransformer = Cas2PersonTransformer()

  private val cas2OffenderService = Cas2OffenderService(
    mockApDeliusContextApiClient,
    cas2PersonTransformer,
    mockTierService,
    mockOffenderService,
    mockLaoService,
    mockCas2UserService,
  )

  private val user = Cas2UserEntityFactory().produce()
  private val laoStrategy = user.cas2LaoStrategy()

  @BeforeEach
  fun setupUser() {
    every { mockCas2UserService.getUserForRequest() } returns user
  }

  private fun givenVisibility(caseSummary: CaseSummary, isVisible: Boolean) {
    every {
      mockLaoService.isVisibleForCaseSummary(caseSummary, laoStrategy)
    } returns isVisible
  }

  @Nested
  inner class GetPersonByNomsNumber {
    val nomsNumber = "DEF123"

    @Test
    fun `returns NotFound result when Probation Offender Search returns 404`() {
      every { mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber)) } returns
        StatusCode(HttpMethod.POST, "/case-summaries", HttpStatus.NOT_FOUND, null)

      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber) is Cas2v2OffenderSearchResult.NotFound).isTrue
      verify(exactly = 0) { mockLaoService.isVisibleForCaseSummaries(any(), any()) }
    }

    @Test
    fun `returns NotFound result when Probation Offender Search does not return a matching offender`() {
      every { mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber)) } returns
        ClientResult.Success(HttpStatus.OK, CaseSummaries(emptyList()))

      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber) is Cas2v2OffenderSearchResult.NotFound).isTrue
      verify(exactly = 0) { mockLaoService.isVisibleForCaseSummaries(any(), any()) }
    }

    @Test
    fun `returns result when the matching offender is not in the same prison as the user`() {
      val crn = "ABC123"

      val offenderDetails = CaseSummaryFactory().withCrn(crn).withNomsId(nomsNumber).produce()

      every { mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber)) } returns
        ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offenderDetails)))

      givenVisibility(offenderDetails, isVisible = true)

      every { mockTierService.getTier(crn) } returns null

      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber) is Cas2v2OffenderSearchResult.Success).isTrue
    }

    @Test
    fun `returns Unknown if Probation Offender Search responds with a 500`() {
      every { mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber)) } returns
        StatusCode(HttpMethod.POST, "/case-summaries", HttpStatus.INTERNAL_SERVER_ERROR, null)

      val result = cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber)

      assertThat(result is Cas2v2OffenderSearchResult.Unknown).isTrue
      result as Cas2v2OffenderSearchResult.Unknown
      assertThat(result.throwable).isNotNull()
      verify(exactly = 0) { mockLaoService.isVisibleForCaseSummaries(any(), any()) }
    }

    @Test
    fun `returns Full Person when Probation Offender Search returns a matching offender and populates tier`() {
      val crn = "ABC123"
      val tier = TierDtoFactory().withTierScore("A2").produce()

      val offenderDetails = CaseSummaryFactory().withCrn(crn).withNomsId(nomsNumber).produce()

      every { mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber)) } returns
        ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offenderDetails)))

      givenVisibility(offenderDetails, isVisible = true)

      every { mockTierService.getTier(crn) } returns tier

      val result = cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber)

      assertThat(result is Cas2v2OffenderSearchResult.Success.Full).isTrue
      result as Cas2v2OffenderSearchResult.Success.Full
      assertThat(result.person.crn).isEqualTo(crn)
      assertThat(result.person.nomsNumber).isEqualTo(offenderDetails.nomsId)
      assertThat(result.person.tier).isEqualTo(tier)
    }

    @Test
    fun `returns Full Person when Probation Offender Search returns a matching offender`() {
      val crn = "ABC123"

      val offenderDetails = CaseSummaryFactory().withCrn(crn).withNomsId(nomsNumber).produce()

      every { mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber)) } returns
        ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offenderDetails)))

      givenVisibility(offenderDetails, isVisible = true)

      every { mockTierService.getTier(crn) } returns null

      val result = cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber)

      assertThat(result is Cas2v2OffenderSearchResult.Success.Full).isTrue
      result as Cas2v2OffenderSearchResult.Success.Full
      assertThat(result.person.crn).isEqualTo(crn)
      assertThat(result.person.nomsNumber).isEqualTo(offenderDetails.nomsId)
    }
  }

  @Nested
  inner class CheckRestrictedOffender {
    val crn = "CRN123"
    val nomsNumber = "DEF123"

    @BeforeEach
    fun setup() {
      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .withCurrentRestriction(true)
        .withCurrentExclusion(false)
        .produce()

      val caseSummaries = CaseSummaries(listOf(caseSummary))

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(HttpStatus.OK, caseSummaries)

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber))
      } returns ClientResult.Success(HttpStatus.OK, caseSummaries)

      givenVisibility(caseSummary, isVisible = false)
    }

    @Test
    fun `Check searching by crn cannot view an offender with a currentRestriction`() {
      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(crn) is Cas2v2OffenderSearchResult.Forbidden).isTrue
    }

    @Test
    fun `Check searching by nomis cannot view an offender with a currentRestriction`() {
      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber) is Cas2v2OffenderSearchResult.Forbidden).isTrue
    }
  }

  @Nested
  inner class CheckExcludedOffender {
    val crn = "CRN123"
    val nomsNumber = "DEF123"

    @BeforeEach
    fun setup() {
      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .withCurrentRestriction(false)
        .withCurrentExclusion(true)
        .produce()

      val caseSummaries = CaseSummaries(listOf(caseSummary))

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(HttpStatus.OK, caseSummaries)

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(nomsNumber))
      } returns ClientResult.Success(HttpStatus.OK, caseSummaries)

      givenVisibility(caseSummary, isVisible = true)

      every { mockTierService.getTier(crn) } returns null
    }

    @Test
    fun `Check searching by crn can view an offender with a currentExclusion`() {
      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(crn)).isInstanceOf(Cas2v2OffenderSearchResult.Success.Full::class.java)
    }

    @Test
    fun `Check searching by nomis can view an offender with a currentExclusion`() {
      assertThat(cas2OffenderService.getPersonByNomisIdOrCrn(nomsNumber)).isInstanceOf(Cas2v2OffenderSearchResult.Success.Full::class.java)
    }
  }
}
