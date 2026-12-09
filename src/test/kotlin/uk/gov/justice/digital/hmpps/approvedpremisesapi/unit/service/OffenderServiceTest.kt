package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ArgumentsSource
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1CsraHistoryEntryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1SmokerStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1SmokerStatusDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ApDeliusContextApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult.Failure.StatusCode
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.CsraApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonerAlertsApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonerSearchClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonsApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi.CsraHistory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi.CsraHistoryRecord
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.CaseSummaries
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.CsraSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.factory.TierDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.InternalServerErrorProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.AuthorisableActionResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.OffenderRiskNoteParser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.TierService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.PrisonAdjudicationsConfigBindingModel
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.AdjudicationFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.AdjudicationsPageFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.AgencyFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PrisonerFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.RegistrationFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.ClientResultFailureArgumentsProvider
import java.time.LocalDate

class OffenderServiceTest {
  private val mockPrisonsApiClient = mockk<PrisonsApiClient>()
  private val mockCsraApiClient = mockk<CsraApiClient>()
  private val mockInmateDetailService = mockk<InmateDetailService>()
  private val mockPrisonerAlertsApiClient = mockk<PrisonerAlertsApiClient>()
  private val mockPrisonerSearchClient = mockk<PrisonerSearchClient>()
  private val mockApDeliusContextApiClient = mockk<ApDeliusContextApiClient>()
  private val mockOffenderRiskNoteParser = mockk<OffenderRiskNoteParser>()
  private val mockCaseService = mockk<CaseService>()
  private val mockTierService = mockk<TierService>()
  private val mockLaoService = mockk<LaoService>()

  private val adjudicationsConfigBindingModel = PrisonAdjudicationsConfigBindingModel().apply {
    prisonApiPageSize = 2
  }

  private val offenderService = OffenderService(
    mockPrisonsApiClient,
    mockCsraApiClient,
    mockInmateDetailService,
    mockPrisonerAlertsApiClient,
    mockPrisonerSearchClient,
    mockApDeliusContextApiClient,
    adjudicationsConfigBindingModel,
    10,
    mockOffenderRiskNoteParser,
    mockCaseService,
    mockTierService,
    mockLaoService,
  )

  @Nested
  inner class CanAccessOffender {

    @ParameterizedTest
    @CsvSource(
      value = [
        "true", "false",
      ],
    )
    fun `return  results from call delegated to lao service`(isVisible: Boolean) {
      val crn1 = "C11111"
      val laoStrategy = mockk<LaoStrategy>()

      every {
        mockLaoService.isVisible(
          listOf(
            crn1,
          ),
          laoStrategy,
        )
      } returns mapOf(
        crn1 to isVisible,
      )

      val result = offenderService.canAccessOffender(crn1, laoStrategy)

      assertThat(result).isEqualTo(isVisible)
    }
  }

  @Nested
  inner class CanAccessOffenders {

    @Test
    fun `return results from call delegated to lao service`() {
      val crn1 = "C11111"
      val crn2 = "C11112"
      val crn3 = "C11113"
      val laoStrategy = mockk<LaoStrategy>()

      every {
        mockLaoService.isVisible(
          listOf(
            crn1,
            crn2,
            crn3,
          ),
          laoStrategy,
        )
      } returns mapOf(
        crn1 to false,
        crn2 to true,
        crn3 to false,
      )

      val result = offenderService.canAccessOffenders(
        listOf(
          crn1,
          crn2,
          crn3,
        ),
        laoStrategy,
      )

      assertThat(result[crn1]).isFalse()
      assertThat(result[crn2]).isTrue()
      assertThat(result[crn3]).isFalse()
    }
  }

  @Nested
  inner class GetAdjudicationsByNomsNumber {

    @Test
    fun `returns NotFound when Adjudications request returns a 404`() {
      val nomsNumber = "NOMS456"

      every {
        mockPrisonsApiClient.getAdjudicationsPage(
          nomsNumber = nomsNumber,
          pageSize = 2,
          offset = 0,
        )
      } returns StatusCode(HttpMethod.GET, "/api/offenders/$nomsNumber/adjudications", HttpStatus.NOT_FOUND, null)

      assertThat(offenderService.getAdjudicationsByNomsNumber(nomsNumber) is AuthorisableActionResult.NotFound).isTrue
    }

    @Test
    fun `returns Unauthorised when Case Notes request returns a 403`() {
      val nomsNumber = "NOMS456"

      every {
        mockPrisonsApiClient.getAdjudicationsPage(
          nomsNumber = nomsNumber,
          pageSize = 2,
          offset = 0,
        )
      } returns StatusCode(HttpMethod.GET, "/api/offenders/$nomsNumber/adjudications", HttpStatus.FORBIDDEN, null)

      assertThat(offenderService.getAdjudicationsByNomsNumber(nomsNumber) is AuthorisableActionResult.Unauthorised).isTrue
    }

    @Test
    fun `returns Success, traverses pages from Client`() {
      val nomsNumber = "NOMS456"

      val adjudicationsPageOne = AdjudicationsPageFactory()
        .withResults(
          listOf(
            AdjudicationFactory().withAgencyId("AGNCY1").produce(),
            AdjudicationFactory().withAgencyId("AGNCY2").produce(),
          ),
        )
        .withAgencies(
          listOf(
            AgencyFactory().withAgencyId("AGNCY1").produce(),
            AgencyFactory().withAgencyId("AGNCY2").produce(),
          ),
        )
        .produce()

      val adjudicationsPageTwo = AdjudicationsPageFactory()
        .withResults(
          listOf(
            AdjudicationFactory().withAgencyId("AGNCY3").produce(),
          ),
        )
        .withAgencies(
          listOf(
            AgencyFactory().withAgencyId("AGNCY3").produce(),
          ),
        )
        .produce()

      every {
        mockPrisonsApiClient.getAdjudicationsPage(
          nomsNumber = nomsNumber,
          pageSize = 2,
          offset = 0,
        )
      } returns ClientResult.Success(
        HttpStatus.OK,
        adjudicationsPageOne,
      )

      every {
        mockPrisonsApiClient.getAdjudicationsPage(
          nomsNumber = nomsNumber,
          pageSize = 2,
          offset = 2,
        )
      } returns ClientResult.Success(
        HttpStatus.OK,
        adjudicationsPageTwo,
      )

      val result = offenderService.getAdjudicationsByNomsNumber(nomsNumber)

      assertThat(result is AuthorisableActionResult.Success).isTrue
      result as AuthorisableActionResult.Success
      assertThat(result.entity.results).containsAll(
        adjudicationsPageOne.results.plus(adjudicationsPageTwo.results),
      )
      assertThat(result.entity.agencies).containsExactlyInAnyOrder(
        *adjudicationsPageOne.agencies.union(adjudicationsPageTwo.agencies).toTypedArray(),
      )
    }
  }

  @Nested
  inner class IsLao {

    @Test
    fun `returns true for Offender with current restriction`() {
      every { mockApDeliusContextApiClient.getCaseSummaries(listOf("CRN123")) } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(
          listOf(
            CaseSummaryFactory()
              .withCurrentRestriction(true)
              .withCurrentExclusion(false)
              .produce(),
          ),
        ),
      )

      assertThat(offenderService.isLao("CRN123")).isTrue
    }

    @Test
    fun `returns true for Offender with current exclusion`() {
      every { mockApDeliusContextApiClient.getCaseSummaries(listOf("CRN123")) } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(
          listOf(
            CaseSummaryFactory()
              .withCurrentRestriction(false)
              .withCurrentExclusion(true)
              .produce(),
          ),
        ),
      )

      assertThat(offenderService.isLao("CRN123")).isTrue
    }

    @Test
    fun `returns false for Offender without current exclusion or restriction`() {
      every { mockApDeliusContextApiClient.getCaseSummaries(listOf("CRN123")) } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(
          listOf(
            CaseSummaryFactory()
              .withCurrentRestriction(false)
              .withCurrentExclusion(false)
              .produce(),
          ),
        ),
      )

      assertThat(offenderService.isLao("CRN123")).isFalse
    }
  }

  companion object {
    const val OFFENDER_1_CRN = "CRN1"
    const val OFFENDER_1_NOMS: String = "NOMS1"
    const val OFFENDER_2_CRN = "CRN2"
    const val OFFENDER_2_NOMS = "NOMS2"
    const val OFFENDER_3_CRN = "CRN3"
    const val OFFENDER_3_NOMS = "NOMS3"
    const val OFFENDER_4_CRN = "CRN4"
    const val OFFENDER_4_NOMS = "NOMS4"
    const val OFFENDER_5_CRN = "CRN5"
    const val USERNAME = "deliusUsername"
    val OFFENDER_1_TIER = TierDtoFactory().produce()
    val OFFENDER_2_TIER = TierDtoFactory().produce()
    val OFFENDER_3_TIER = TierDtoFactory().produce()
    val OFFENDER_4_TIER = TierDtoFactory().produce()
    val OFFENDER_5_TIER = TierDtoFactory().produce()
  }

  @Nested
  inner class GetPersonSummaryInfoResults {

    val laoStrategy = mockk<LaoStrategy>()

    @Test
    fun `if no crns provided immediately return empty list`() {
      val result = offenderService.getPersonSummaryInfoResults(
        crns = emptySet(),
        laoStrategy = LaoStrategy.checkUserAccess(USERNAME),
      )

      assertThat(result).isEmpty()
    }

    @ParameterizedTest
    @ArgumentsSource(ClientResultFailureArgumentsProvider::class)
    fun `any error retrieving case summaries is rethrown`(response: ClientResult.Failure<CaseSummaries>) {
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns response

      assertThrows<Throwable> {
        offenderService.getPersonSummaryInfoResults(
          crns = setOf(OFFENDER_1_CRN),
          laoStrategy = LaoStrategy.checkUserAccess(USERNAME),
        )
      }
    }

    @Test
    fun `single crn, case summary not found, return NotFound`() {
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns ClientResult.Success(HttpStatus.OK, CaseSummaries(emptyList()))

      every {
        mockLaoService.isVisibleForCaseSummaries(emptyList(), laoStrategy)
      } returns emptyMap()

      every {
        mockTierService.getTiers(setOf(OFFENDER_1_CRN))
      } returns mapOf(OFFENDER_1_CRN to null)

      val results = offenderService.getPersonSummaryInfoResults(
        crns = setOf(OFFENDER_1_CRN),
        laoStrategy = laoStrategy,
      )

      assertThat(results).hasSize(1)
      assertThat(results[0]).isInstanceOf(PersonSummaryInfoResult.NotFound::class.java)
      val result0 = results[0] as PersonSummaryInfoResult.NotFound
      assertThat(result0.crn).isEqualTo(OFFENDER_1_CRN)
    }

    @Test
    fun `single crn with no limited access, return Success`() {
      val offender1CaseSummary = CaseSummaryFactory()
        .withCrn(OFFENDER_1_CRN)
        .withNomsId(OFFENDER_1_NOMS)
        .withCurrentExclusion(false)
        .withCurrentRestriction(false)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offender1CaseSummary)))

      every {
        mockLaoService.isVisibleForCaseSummaries(listOf(offender1CaseSummary), laoStrategy)
      } returns mapOf(OFFENDER_1_CRN to true)

      every {
        mockTierService.getTiers(setOf(OFFENDER_1_CRN))
      } returns mapOf(OFFENDER_1_CRN to OFFENDER_1_TIER)

      val results = offenderService.getPersonSummaryInfoResults(
        crns = setOf(OFFENDER_1_CRN),
        laoStrategy = laoStrategy,
        includeTier = true,
      )

      assertThat(results).hasSize(1)
      assertThat(results[0]).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      val result0 = results[0] as PersonSummaryInfoResult.Success.Full
      assertThat(result0.crn).isEqualTo(OFFENDER_1_CRN)
      assertThat(result0.summary).isSameAs(offender1CaseSummary)
      assertThat(result0.tier).isSameAs(OFFENDER_1_TIER)
    }

    @Test
    fun `single crn with no limited access, includeTier false, does not fetch cases and returns Success with null tier`() {
      val offender1CaseSummary = CaseSummaryFactory()
        .withCrn(OFFENDER_1_CRN)
        .withNomsId(OFFENDER_1_NOMS)
        .withCurrentExclusion(false)
        .withCurrentRestriction(false)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offender1CaseSummary)))

      every {
        mockLaoService.isVisibleForCaseSummaries(listOf(offender1CaseSummary), laoStrategy)
      } returns mapOf(OFFENDER_1_CRN to true)

      val results = offenderService.getPersonSummaryInfoResults(
        crns = setOf(OFFENDER_1_CRN),
        laoStrategy = laoStrategy,
        includeTier = false,
      )

      assertThat(results).hasSize(1)
      assertThat(results[0]).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      val result0 = results[0] as PersonSummaryInfoResult.Success.Full
      assertThat(result0.crn).isEqualTo(OFFENDER_1_CRN)
      assertThat(result0.summary).isSameAs(offender1CaseSummary)
      assertThat(result0.tier).isNull()

      verify(exactly = 0) { mockTierService.getTiers(any()) }
    }

    @Test
    fun `single crn getPersonSummaryInfoResult with includeTier false, does not fetch cases and returns Success with null tier`() {
      val offender1CaseSummary = CaseSummaryFactory()
        .withCrn(OFFENDER_1_CRN)
        .withNomsId(OFFENDER_1_NOMS)
        .withCurrentExclusion(false)
        .withCurrentRestriction(false)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offender1CaseSummary)))

      every {
        mockLaoService.isVisibleForCaseSummaries(listOf(offender1CaseSummary), laoStrategy)
      } returns mapOf(OFFENDER_1_CRN to true)

      val result = offenderService.getPersonSummaryInfoResult(
        crn = OFFENDER_1_CRN,
        laoStrategy = laoStrategy,
        includeTier = false,
      )

      assertThat(result).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      result as PersonSummaryInfoResult.Success.Full
      assertThat(result.crn).isEqualTo(OFFENDER_1_CRN)
      assertThat(result.summary).isSameAs(offender1CaseSummary)
      assertThat(result.tier).isNull()

      verify(exactly = 0) { mockTierService.getTiers(any()) }
    }

    @Test
    fun `single crn with limited access return Limited`() {
      val offender1CaseSummary = CaseSummaryFactory()
        .withCrn(OFFENDER_1_CRN)
        .withNomsId(OFFENDER_1_NOMS)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offender1CaseSummary)))

      every {
        mockLaoService.isVisibleForCaseSummaries(listOf(offender1CaseSummary), laoStrategy)
      } returns mapOf(OFFENDER_1_CRN to false)

      every {
        mockTierService.getTiers(setOf(OFFENDER_1_CRN))
      } returns mapOf(OFFENDER_1_CRN to OFFENDER_1_TIER)

      val results = offenderService.getPersonSummaryInfoResults(
        crns = setOf(OFFENDER_1_CRN),
        laoStrategy = laoStrategy,
        includeTier = true,
      )

      assertThat(results).hasSize(1)
      assertThat(results[0]).isInstanceOf(PersonSummaryInfoResult.Success.Restricted::class.java)
      val result0 = results[0] as PersonSummaryInfoResult.Success.Restricted
      assertThat(result0.crn).isEqualTo(OFFENDER_1_CRN)
      assertThat(result0.nomsNumber).isEqualTo(OFFENDER_1_NOMS)
      assertThat(result0.tier).isEqualTo(OFFENDER_1_TIER)
    }

    @Test
    fun `multiple crns with all possible return types, don't check permission if no restrictions or exclusions`() {
      val offender1NotLao = CaseSummaryFactory()
        .withCrn(OFFENDER_1_CRN)
        .withNomsId(OFFENDER_1_NOMS)
        .produce()

      val offender2RestrictedToUser = CaseSummaryFactory()
        .withCrn(OFFENDER_2_CRN)
        .withNomsId(OFFENDER_2_NOMS)
        .produce()

      val offender3ExcludedButNotToUser = CaseSummaryFactory()
        .withCrn(OFFENDER_3_CRN)
        .withNomsId(OFFENDER_3_NOMS)
        .produce()

      val offender4NotLao = CaseSummaryFactory()
        .withCrn(OFFENDER_4_CRN)
        .withNomsId(OFFENDER_4_NOMS)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(
          listOf(
            OFFENDER_1_CRN,
            OFFENDER_2_CRN,
            OFFENDER_3_CRN,
            OFFENDER_4_CRN,
            OFFENDER_5_CRN,
          ),
        )
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(
          listOf(
            offender1NotLao,
            offender2RestrictedToUser,
            offender3ExcludedButNotToUser,
            offender4NotLao,
          ),
        ),
      )

      every {
        mockLaoService.isVisibleForCaseSummaries(
          listOf(
            offender1NotLao,
            offender2RestrictedToUser,
            offender3ExcludedButNotToUser,
            offender4NotLao,
          ),
          laoStrategy,
        )
      } returns mapOf(
        OFFENDER_1_CRN to true,
        OFFENDER_2_CRN to false,
        OFFENDER_3_CRN to true,
        OFFENDER_4_CRN to true,
        OFFENDER_5_CRN to true,
      )

      every {
        mockTierService.getTiers(
          setOf(
            OFFENDER_1_CRN,
            OFFENDER_2_CRN,
            OFFENDER_3_CRN,
            OFFENDER_4_CRN,
            OFFENDER_5_CRN,
          ),
        )
      } returns mapOf(
        OFFENDER_1_CRN to OFFENDER_1_TIER,
        OFFENDER_2_CRN to OFFENDER_2_TIER,
        OFFENDER_3_CRN to OFFENDER_3_TIER,
        OFFENDER_4_CRN to OFFENDER_4_TIER,
        OFFENDER_5_CRN to OFFENDER_5_TIER,
      )

      val results = offenderService.getPersonSummaryInfoResults(
        crns = setOf(OFFENDER_1_CRN, OFFENDER_2_CRN, OFFENDER_3_CRN, OFFENDER_4_CRN, OFFENDER_5_CRN),
        laoStrategy = laoStrategy,
        includeTier = true,
      )

      assertThat(results).hasSize(5)

      assertThat(results[0]).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      val result0 = results[0] as PersonSummaryInfoResult.Success.Full
      assertThat(result0.crn).isEqualTo(OFFENDER_1_CRN)
      assertThat(result0.summary).isSameAs(offender1NotLao)
      assertThat(result0.tier).isSameAs(OFFENDER_1_TIER)

      assertThat(results[1]).isInstanceOf(PersonSummaryInfoResult.Success.Restricted::class.java)
      val result1 = results[1] as PersonSummaryInfoResult.Success.Restricted
      assertThat(result1.crn).isEqualTo(OFFENDER_2_CRN)
      assertThat(result1.nomsNumber).isEqualTo(OFFENDER_2_NOMS)
      assertThat(result1.tier).isSameAs(OFFENDER_2_TIER)

      assertThat(results[2]).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      val result2 = results[2] as PersonSummaryInfoResult.Success.Full
      assertThat(result2.crn).isEqualTo(OFFENDER_3_CRN)
      assertThat(result2.summary).isSameAs(offender3ExcludedButNotToUser)
      assertThat(result2.tier).isSameAs(OFFENDER_3_TIER)

      assertThat(results[3]).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      val result3 = results[3] as PersonSummaryInfoResult.Success.Full
      assertThat(result3.crn).isEqualTo(OFFENDER_4_CRN)
      assertThat(result3.summary).isSameAs(offender4NotLao)
      assertThat(result3.tier).isSameAs(OFFENDER_4_TIER)

      assertThat(results[4]).isInstanceOf(PersonSummaryInfoResult.NotFound::class.java)
      val result4 = results[4] as PersonSummaryInfoResult.NotFound
      assertThat(result4.crn).isEqualTo(OFFENDER_5_CRN)
    }

    @Test
    fun `if no case available, tier cant be populated`() {
      val offender1CaseSummary = CaseSummaryFactory()
        .withCrn(OFFENDER_1_CRN)
        .withNomsId(OFFENDER_1_NOMS)
        .withCurrentExclusion(false)
        .withCurrentRestriction(false)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(OFFENDER_1_CRN))
      } returns ClientResult.Success(HttpStatus.OK, CaseSummaries(listOf(offender1CaseSummary)))

      every {
        mockLaoService.isVisibleForCaseSummaries(listOf(offender1CaseSummary), laoStrategy)
      } returns mapOf(OFFENDER_1_CRN to true)

      every {
        mockTierService.getTiers(setOf(OFFENDER_1_CRN))
      } returns mapOf(OFFENDER_1_CRN to null)

      val results = offenderService.getPersonSummaryInfoResults(
        crns = setOf(OFFENDER_1_CRN),
        laoStrategy = laoStrategy,
        includeTier = true,
      )

      assertThat(results).hasSize(1)
      assertThat(results[0]).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
      val result0 = results[0] as PersonSummaryInfoResult.Success.Full
      assertThat(result0.tier).isNull()
    }
  }

  @Nested
  inner class GetPersonSummaryInfoResultsInBatches {

    @Test
    fun `error if batch size greater than 500`() {
      assertThatThrownBy {
        offenderService.getPersonSummaryInfoResultsInBatches(
          crns = emptySet(),
          batchSize = 501,
          laoStrategy = LaoStrategy.Ignore,
        )
      }.isInstanceOf(InternalServerErrorProblem::class.java)
        .hasMessage("Cannot request more than 500 CRNs. A batch size of 501 has been requested.")
    }

    @Test
    fun `request offender info in batches of 400`() {
      val crns = (1..750).map { "CRN$it" }
      val offenderSummaries = crns.map { CaseSummaryFactory().withCrn(it).produce() }
      val tiers = crns.associateWith { TierDtoFactory().produce() }
      val laoStrategy = mockk<LaoStrategy>()

      val caseSummariesBatch1 = CaseSummaries(offenderSummaries.subList(0, 400))
      every {
        mockApDeliusContextApiClient.getCaseSummaries((1..400).map { "CRN$it" })
      } returns ClientResult.Success(HttpStatus.OK, caseSummariesBatch1)

      val caseSummariesBatch2 = CaseSummaries(offenderSummaries.subList(400, 750))
      every {
        mockApDeliusContextApiClient.getCaseSummaries((401..750).map { "CRN$it" })
      } returns ClientResult.Success(HttpStatus.OK, caseSummariesBatch2)

      every {
        mockLaoService.isVisibleForCaseSummaries(caseSummariesBatch1.cases, laoStrategy)
      } returns crns.subList(0, 400).associateWith { true }

      every {
        mockLaoService.isVisibleForCaseSummaries(caseSummariesBatch2.cases, laoStrategy)
      } returns crns.subList(400, 750).associateWith { true }

      every {
        mockTierService.getTiers(any())
      } answers { firstArg<Set<String>>().associateWith { crn -> tiers[crn] } }

      val results = offenderService.getPersonSummaryInfoResultsInBatches(
        crns = crns.toSet(),
        laoStrategy = laoStrategy,
        batchSize = 400,
      )

      assertThat(results).hasSize(750)
      (0..749).forEach {
        val result = results[it]
        assertThat(result).isInstanceOf(PersonSummaryInfoResult.Success.Full::class.java)
        result as PersonSummaryInfoResult.Success.Full
        assertThat(result.crn).isEqualTo(crns[it])
        assertThat(result.summary).isEqualTo(offenderSummaries[it])
        assertThat(result.tier).isSameAs(tiers[crns[it]])
      }
    }
  }

  @Nested
  inner class GetCsraSummariesForOffender {
    private val crn = "CRN123"
    private val nomsNumber = "NOMS456"
    private val laoStrategy = mockk<LaoStrategy>()

    @Test
    fun `returns Success when NOMS number is in repository and Prisons API returns success`() {
      val csraSummaries = listOf(
        CsraSummary(
          bookingId = 123,
          classificationCode = "HI",
          assessmentCode = "STANDARD",
          assessmentSeq = 1,
          assessmentDate = LocalDate.now(),
          assessmentAgencyId = "MDI",
          assessmentComment = "comment",
          cellSharingAlertFlag = true,
        ),
      )

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)

      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      every { mockPrisonsApiClient.getCsraSummariesForOffender(nomsNumber) } returns ClientResult.Success(
        HttpStatus.OK,
        csraSummaries,
      )

      val result = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

      assertThat(result is CasResult.Success).isTrue
      assertThat((result as CasResult.Success).value).isEqualTo(csraSummaries)

      verify(exactly = 1) { mockApDeliusContextApiClient.getCaseSummaries(any()) }
    }

    @Test
    fun `returns Success when NOMS number is not in repository, found via getPersonSummaryInfoResult, and Prisons API returns success`() {
      val csraSummaries = listOf(
        CsraSummary(
          bookingId = 123,
          classificationCode = "HI",
          assessmentCode = "STANDARD",
          assessmentSeq = 1,
          assessmentDate = LocalDate.now(),
          assessmentAgencyId = "MDI",
          assessmentComment = "comment",
          cellSharingAlertFlag = true,
        ),
      )

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)

      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      every { mockPrisonsApiClient.getCsraSummariesForOffender(nomsNumber) } returns ClientResult.Success(
        HttpStatus.OK,
        csraSummaries,
      )

      val result = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

      assertThat(result is CasResult.Success).isTrue
      assertThat((result as CasResult.Success).value).isEqualTo(csraSummaries)
    }

    @Test
    fun `returns Unauthorised when getPersonSummaryInfoResult returns restricted due to LAO restrictions`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to false)

      val result = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

      assertThat(result is CasResult.Unauthorised).isTrue
    }

    @Test
    fun `returns NotFound when getPersonSummaryInfoResult fails because Person is not found`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(emptyList()),
      )

      every { mockLaoService.isVisibleForCaseSummaries(emptyList(), laoStrategy) } returns emptyMap()

      val result = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

      assertThat(result is CasResult.NotFound).isTrue
      val notFoundResult = result as CasResult.NotFound
      assertThat(notFoundResult.entityType).isEqualTo("Person")
      assertThat(notFoundResult.id).isEqualTo(crn)
    }

    @Test
    fun `returns NotFound when getPersonSummaryInfoResult fails because NOMS number is null`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(null)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)

      val result = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

      assertThat(result is CasResult.NotFound).isTrue
    }

    @Test
    fun `returns NotFound when Prisons API returns 404`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)

      every { mockPrisonsApiClient.getCsraSummariesForOffender(nomsNumber) } returns StatusCode(
        HttpMethod.GET,
        "/api/offender-assessments/csra/$nomsNumber",
        HttpStatus.NOT_FOUND,
        null,
      )

      val result = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

      assertThat(result is CasResult.NotFound).isTrue
    }

    @Test
    fun `throws exception when Prisons API returns 500`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(
          listOf(caseSummary),
        ),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)

      every { mockPrisonsApiClient.getCsraSummariesForOffender(nomsNumber) } returns StatusCode(
        HttpMethod.GET,
        "/api/offender-assessments/csra/$nomsNumber",
        HttpStatus.INTERNAL_SERVER_ERROR,
        null,
      )

      assertThatThrownBy {
        offenderService.getCsraSummariesForOffender(crn, laoStrategy)
      }.isInstanceOf(RuntimeException::class.java)
        .hasMessage("Unable to complete GET request to /api/offender-assessments/csra/NOMS456: 500 INTERNAL_SERVER_ERROR")
    }
  }

  @Nested
  inner class GetCsraHistoryForOffender {
    private val crn = "CRN123"
    private val nomsNumber = "NOMS456"
    private val laoStrategy = mockk<LaoStrategy>()
    private val page = 0
    private val perPage = 10

    @Test
    fun `returns Success when Offender can be viewed and CSRA API returns success`() {
      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val csraHistory = CsraHistory(
        content = listOf(
          CsraHistoryRecord(
            finalRating = "STANDARD",
            provisionalRating = "HIGH_GENERAL",
            finalReviewComment = "final comment",
            finalRecordedDate = LocalDate.now(),
            provisionalReviewComment = "provisional comment",
            provisionalRecordedDate = LocalDate.now().minusDays(1),
          ),
          CsraHistoryRecord(
            finalRating = null,
            provisionalRating = "HIGH_SPECIFIC",
            finalReviewComment = null,
            finalRecordedDate = null,
            provisionalReviewComment = "provisional-only comment",
            provisionalRecordedDate = LocalDate.now().minusDays(2),
          ),
        ),
        page = page,
        size = perPage,
        totalElements = 2,
        totalPages = 1,
      )

      every { mockCsraApiClient.getCsraHistory(nomsNumber, page, perPage) } returns ClientResult.Success(
        HttpStatus.OK,
        csraHistory,
      )

      val result = offenderService.getCsraHistoryForOffender(crn, laoStrategy)

      assertThat(result).isEqualTo(
        CasResult.Success(
          listOf(
            Cas1CsraHistoryEntryDto(
              assessmentDate = csraHistory.content[0].finalRecordedDate,
              classificationCode = "STANDARD",
              assessmentComment = "final comment",
            ),
            Cas1CsraHistoryEntryDto(
              assessmentDate = csraHistory.content[1].provisionalRecordedDate,
              classificationCode = "HIGH_SPECIFIC",
              assessmentComment = csraHistory.content[1].provisionalReviewComment,
            ),
          ),
        ),
      )
      verify(exactly = 0) { mockTierService.getTiers(any()) }
    }

    @Test
    fun `returns Unauthorised when getPersonSummaryInfoResult returns restricted due to LAO restrictions`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to false)

      val result = offenderService.getCsraHistoryForOffender(crn, laoStrategy)

      assertThat(result is CasResult.Unauthorised).isTrue
    }

    @Test
    fun `returns NotFound when getPersonSummaryInfoResult fails because Person is not found`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(emptyList()),
      )

      every { mockLaoService.isVisibleForCaseSummaries(emptyList(), laoStrategy) } returns emptyMap()

      val result = offenderService.getCsraHistoryForOffender(crn, laoStrategy)

      assertThat(result is CasResult.NotFound).isTrue
      val notFoundResult = result as CasResult.NotFound
      assertThat(notFoundResult.entityType).isEqualTo("Person")
      assertThat(notFoundResult.id).isEqualTo(crn)
    }

    @Test
    fun `returns NotFound when getPersonSummaryInfoResult fails because NOMS number is null`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(null)
        .produce()

      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)

      val result = offenderService.getCsraHistoryForOffender(crn, laoStrategy)

      assertThat(result is CasResult.NotFound).isTrue
      val notFoundResult = result as CasResult.NotFound
      assertThat(notFoundResult.entityType).isEqualTo("Noms Number")
      assertThat(notFoundResult.id).isEqualTo(crn)
    }

    @Test
    fun `returns NotFound when CSRA API returns 404`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(listOf(caseSummary)),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)
      every { mockCsraApiClient.getCsraHistory(nomsNumber, page, perPage) } returns StatusCode(
        HttpMethod.GET,
        "/csra-review/prisoner/$nomsNumber/history?page=0&size=$perPage",
        HttpStatus.NOT_FOUND,
        null,
      )

      val result = offenderService.getCsraHistoryForOffender(crn, laoStrategy)

      assertThat(result is CasResult.NotFound).isTrue
    }

    @Test
    fun `throws exception when CSRA API returns 500`() {
      every { mockTierService.getTiers(setOf(crn)) } returns emptyMap()

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .produce()
      every {
        mockApDeliusContextApiClient.getCaseSummaries(listOf(crn))
      } returns ClientResult.Success(
        HttpStatus.OK,
        CaseSummaries(
          listOf(caseSummary),
        ),
      )

      every { mockLaoService.isVisibleForCaseSummaries(listOf(caseSummary), laoStrategy) } returns mapOf(crn to true)
      every { mockCsraApiClient.getCsraHistory(nomsNumber, page, perPage) } returns StatusCode(
        HttpMethod.GET,
        "/csra-review/prisoner/$nomsNumber/history?page=0&size=$perPage",
        HttpStatus.INTERNAL_SERVER_ERROR,
        null,
      )

      assertThatThrownBy {
        offenderService.getCsraHistoryForOffender(crn, laoStrategy)
      }.isInstanceOf(RuntimeException::class.java)
        .hasMessage("Unable to complete GET request to /csra-review/prisoner/NOMS456/history?page=0&size=10: 500 INTERNAL_SERVER_ERROR")
    }
  }

  @Nested
  inner class GetOffenderSmokerStatus {
    private val crn = "CRN123"
    private val nomsNumber = "NOMS456"

    @Test
    fun `returns NotFound when offender is not in repository`() {
      every { mockCaseService.getCase(crn) } returns null

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.NotFound).isTrue
      val notFoundResult = result as CasResult.NotFound
      assertThat(notFoundResult.entityType).isEqualTo("Offender")
      assertThat(notFoundResult.id).isEqualTo(crn)
    }

    @Test
    fun `returns NotFound and does not call Prisoner Search when offender has no NOMS number`() {
      every { mockCaseService.getCase(crn) } returns CaseDtoFactory()
        .withCrn(crn)
        .withNomsNumber(null)
        .produce()

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.NotFound).isTrue
      val notFoundResult = result as CasResult.NotFound
      assertThat(notFoundResult.entityType).isEqualTo("Offender")
      assertThat(notFoundResult.id).isEqualTo(crn)

      verify(exactly = 0) { mockPrisonerSearchClient.getPrisoner(any()) }
    }

    @Test
    fun `returns NotFound when Prisoner Search returns 404`() {
      givenACaseWithNomsNumber()

      every { mockPrisonerSearchClient.getPrisoner(nomsNumber) } returns StatusCode(
        HttpMethod.GET,
        "/prisoner/$nomsNumber",
        HttpStatus.NOT_FOUND,
        null,
      )

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.NotFound).isTrue
    }

    @Test
    fun `returns Unauthorised when Prisoner Search returns 403`() {
      givenACaseWithNomsNumber()

      every { mockPrisonerSearchClient.getPrisoner(nomsNumber) } returns StatusCode(
        HttpMethod.GET,
        "/prisoner/$nomsNumber",
        HttpStatus.FORBIDDEN,
        null,
      )

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.Unauthorised).isTrue
    }

    @Test
    fun `throws exception when Prisoner Search returns 500`() {
      givenACaseWithNomsNumber()

      every { mockPrisonerSearchClient.getPrisoner(nomsNumber) } returns StatusCode(
        HttpMethod.GET,
        "/prisoner/$nomsNumber",
        HttpStatus.INTERNAL_SERVER_ERROR,
        null,
      )

      assertThatThrownBy {
        offenderService.getOffenderSmokerStatus(crn)
      }.isInstanceOf(RuntimeException::class.java)
        .hasMessage("Unable to complete GET request to /prisoner/NOMS456: 500 INTERNAL_SERVER_ERROR")
    }

    @Test
    fun `returns Success with null status when Prisoner Search returns no smoker value`() {
      givenACaseWithNomsNumber()
      givenPrisonerSearchReturnsSmoker(null)

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.Success).isTrue
      assertThat((result as CasResult.Success).value).isEqualTo(Cas1SmokerStatusDto(null))
    }

    @ParameterizedTest
    @CsvSource(
      "Y,smoker",
      "N,nonSmoker",
      "V,vaper",
    )
    fun `returns Success with mapped status when Prisoner Search returns a smoker value`(smoker: String, expectedStatus: Cas1SmokerStatus) {
      givenACaseWithNomsNumber()
      givenPrisonerSearchReturnsSmoker(smoker)

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.Success).isTrue
      assertThat((result as CasResult.Success).value).isEqualTo(Cas1SmokerStatusDto(expectedStatus))
    }

    @Test
    fun `returns Success with null status when Prisoner Search returns an unknown smoker value`() {
      givenACaseWithNomsNumber()
      givenPrisonerSearchReturnsSmoker("X")

      val result = offenderService.getOffenderSmokerStatus(crn)

      assertThat(result is CasResult.Success).isTrue
      assertThat((result as CasResult.Success).value).isEqualTo(Cas1SmokerStatusDto(null))
    }

    private fun givenACaseWithNomsNumber() {
      every { mockCaseService.getCase(crn) } returns CaseDtoFactory()
        .withCrn(crn)
        .withNomsNumber(nomsNumber)
        .produce()
    }

    private fun givenPrisonerSearchReturnsSmoker(smoker: String?) {
      every { mockPrisonerSearchClient.getPrisoner(nomsNumber) } returns ClientResult.Success(
        HttpStatus.OK,
        PrisonerFactory().withPrisonId("MDI").withPrisonName("Moorland").withSmoker(smoker).produce(),
      )
    }
  }

  @Nested
  inner class GetCaseDetail {
    private val crn = "CRN123"

    @Test
    fun `returns Success with formatted riskNotesDetail when registrations have riskNotes`() {
      val riskNotes = "Comment added by User One on 11/03/2026 at 09:00${System.lineSeparator()}This is a note."
      val registration = RegistrationFactory()
        .withRiskNotes(riskNotes)
        .produce()
      val caseDetail = CaseDetailFactory()
        .withRegistrations(listOf(registration))
        .produce()

      every { mockApDeliusContextApiClient.getCaseDetail(crn) } returns ClientResult.Success(
        HttpStatus.OK,
        caseDetail,
      )

      every { mockOffenderRiskNoteParser.withParsedRiskNotes(caseDetail) } returns caseDetail

      val result = offenderService.getCaseDetail(crn)

      assertThat(result is CasResult.Success).isTrue
      val resultValue = (result as CasResult.Success).value
      assertThat(resultValue).isEqualTo(caseDetail)

      verify { mockOffenderRiskNoteParser.withParsedRiskNotes(caseDetail) }
    }

    @Test
    fun `returns NotFound when ApDeliusContext returns 404`() {
      every { mockApDeliusContextApiClient.getCaseDetail(crn) } returns StatusCode(
        HttpMethod.GET,
        "/case-detail/$crn",
        HttpStatus.NOT_FOUND,
        null,
      )

      val result = offenderService.getCaseDetail(crn)

      assertThat(result is CasResult.NotFound).isTrue
      val notFoundResult = result as CasResult.NotFound
      assertThat(notFoundResult.entityType).isEqualTo("CaseDetail")
      assertThat(notFoundResult.id).isEqualTo(crn)
    }
  }
}
