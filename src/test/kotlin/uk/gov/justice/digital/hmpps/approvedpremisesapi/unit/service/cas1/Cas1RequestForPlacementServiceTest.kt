package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service.cas1

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.apache.commons.csv.CSVFormat
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.cas1.Cas1RequestedPlacementPeriod
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacement
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacementStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacementType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SentenceTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1StaffDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.TierVersionDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.factory.TierDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.TierService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PlacementApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.RequestForPlacementFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1ApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1PlacementApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1RequestForPlacementService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.RequestForPlacementTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.assertThatCasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.toLocalDate
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.toLocalDateTime
import java.io.InputStreamReader
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.util.UUID
import java.util.stream.Stream

class Cas1RequestForPlacementServiceTest {
  private val applicationService = mockk<Cas1ApplicationService>()
  private val cas1PlacementApplicationService = mockk<Cas1PlacementApplicationService>()
  private val requestForPlacementTransformer = mockk<RequestForPlacementTransformer>()
  private val tierService = mockk<TierService>()

  private val cas1RequestForPlacementService = Cas1RequestForPlacementService(
    applicationService,
    cas1PlacementApplicationService,
    requestForPlacementTransformer,
    tierService,
  )

  @BeforeEach
  fun setupRequestForPlacementTransformerMock() {
    every { requestForPlacementTransformer.transformPlacementApplicationEntityToApi(any(), any()) } returns mockRfp()
  }

  private fun mockRfp(): RequestForPlacement {
    val now = Instant.now()
    val requestedPlacementPeriod = Cas1RequestedPlacementPeriod(
      arrival = LocalDate.now(),
      arrivalFlexible = null,
      duration = 14,
    )
    return RequestForPlacement(
      id = UUID.randomUUID(),
      createdByUserId = user.id,
      createdAt = now,
      canBeDirectlyWithdrawn = true,
      isWithdrawn = false,
      type = RequestForPlacementType.manual,
      requestedPlacementPeriod = requestedPlacementPeriod,
      authorisedPlacementPeriod = null,
      status = RequestForPlacementStatus.requestSubmitted,
      submittedAt = now,
      statusSetDate = now.toLocalDate(),
      statusSetDateTime = now.toLocalDateTime(),
      submittedBy = Cas1StaffDto(
        name = user.name,
        staffCode = user.deliusStaffCode,
        username = user.deliusUsername,
      ),
      decision = null,
      canonicalPlacementPeriod = requestedPlacementPeriod,
    )
  }

  data class DurationCalculationExpectation(
    val fromCsvRow: Long,
    val apType: ApType,
    val tier: String,
    val isWomensApplication: Boolean,
    val sentenceType: SentenceTypeOption,
    val exceptionStatus: Boolean,
    val expectedDurationWeeks: Int?,
  )

  @Nested
  inner class GetRequestsForPlacementByApplication {
    @Test
    fun `Returns NotFound result if no application with the specified ID was found`() {
      every { applicationService.getApplication(any()) } returns null

      val id = UUID.randomUUID()
      val result = cas1RequestForPlacementService.getRequestsForPlacementByApplication(id, user)

      assertThatCasResult(result).isNotFound("Application", id)
    }

    @Test
    fun `Returns all placement applications attached to the application with the specified ID`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplications = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .produceMany()
        .take(5)
        .toList()

      every { applicationService.getApplication(application.id) } returns application

      every {
        cas1PlacementApplicationService.getAllSubmittedNonReallocated(application.id)
      } returns placementApplications

      every {
        cas1PlacementApplicationService.getTransientAutomaticPlacementApplicationPendingApproval(application)
      } returns null

      val result = cas1RequestForPlacementService.getRequestsForPlacementByApplication(application.id, user)

      assertThatCasResult(result).isSuccess().with {
        assertThat(it).hasSize(placementApplications.size)
      }

      placementApplications.forEach {
        verify(exactly = 1) { requestForPlacementTransformer.transformPlacementApplicationEntityToApi(it, user) }
      }
    }

    @Test
    fun `Includes the automatic placement application pending approval if one exists`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplications = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .produceMany()
        .take(2)
        .toList()

      val pendingApprovalPlacementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .withAutomatic(true)
        .produce()

      every { applicationService.getApplication(application.id) } returns application

      every {
        cas1PlacementApplicationService.getAllSubmittedNonReallocated(application.id)
      } returns placementApplications

      every {
        cas1PlacementApplicationService.getTransientAutomaticPlacementApplicationPendingApproval(application)
      } returns pendingApprovalPlacementApplication

      val result = cas1RequestForPlacementService.getRequestsForPlacementByApplication(application.id, user)

      assertThatCasResult(result).isSuccess().with {
        assertThat(it).hasSize(3)
      }

      (placementApplications + pendingApprovalPlacementApplication).forEach {
        verify(exactly = 1) { requestForPlacementTransformer.transformPlacementApplicationEntityToApi(it, user) }
      }
    }

    @Test
    fun `Excludes the automatic placement application pending approval if includeAutomaticRequestPendingApproval is false`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplications = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .produceMany()
        .take(2)
        .toList()

      every { applicationService.getApplication(application.id) } returns application

      every {
        cas1PlacementApplicationService.getAllSubmittedNonReallocated(application.id)
      } returns placementApplications

      val result = cas1RequestForPlacementService.getRequestsForPlacementByApplication(
        applicationId = application.id,
        requestingUser = user,
        includeAutomaticRequestPendingApproval = false,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it).hasSize(2)
      }

      placementApplications.forEach {
        verify(exactly = 1) { requestForPlacementTransformer.transformPlacementApplicationEntityToApi(it, user) }
      }
      verify(exactly = 0) { cas1PlacementApplicationService.getTransientAutomaticPlacementApplicationPendingApproval(any()) }
    }

    @Test
    fun `Returns results sorted by submittedAt descending`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val submittedPlacementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .produce()

      val pendingApprovalPlacementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .withAutomatic(true)
        .produce()

      val olderRfp = RequestForPlacementFactory().withSubmittedAt(Instant.parse("2026-01-01T10:00:00Z")).produce()
      val newerRfp = RequestForPlacementFactory().withSubmittedAt(Instant.parse("2026-02-01T10:00:00Z")).produce()

      every { applicationService.getApplication(application.id) } returns application
      every {
        cas1PlacementApplicationService.getAllSubmittedNonReallocated(application.id)
      } returns listOf(submittedPlacementApplication)
      every {
        cas1PlacementApplicationService.getTransientAutomaticPlacementApplicationPendingApproval(application)
      } returns pendingApprovalPlacementApplication
      every {
        requestForPlacementTransformer.transformPlacementApplicationEntityToApi(submittedPlacementApplication, user)
      } returns olderRfp
      every {
        requestForPlacementTransformer.transformPlacementApplicationEntityToApi(pendingApprovalPlacementApplication, user)
      } returns newerRfp

      val result = cas1RequestForPlacementService.getRequestsForPlacementByApplication(application.id, user)

      assertThatCasResult(result).isSuccess().with {
        assertThat(it).containsExactly(newerRfp, olderRfp)
      }
    }
  }

  @Nested
  inner class DefaultDurations {
    @Test
    fun `returns not found when application not found for applicationId`() {
      val applicationId = UUID.randomUUID()

      val sentenceType = SentenceTypeOption.entries.toTypedArray().random()

      every { applicationService.getApplication(applicationId) } returns null

      val defaultDuration = cas1RequestForPlacementService.defaultDurations(applicationId, mockk<ApType>(), sentenceType = sentenceType)

      assertThatCasResult(defaultDuration).isNotFound(
        "Application",
        expectedId = applicationId,
      )
    }

    @Test
    fun `returns not found error when tier is null`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withDefaults()
        .produce()

      every { applicationService.getApplication(application.id) } returns application
      every { tierService.getTier(application.crn) } returns null

      val defaultDuration = cas1RequestForPlacementService.defaultDurations(application.id, mockk<ApType>(), SentenceTypeOption.entries.toTypedArray().random())

      assertThatCasResult(defaultDuration).isNotFound(
        "Tier associated with case CRN",
        expectedId = application.crn,
      )
    }

    @Nested
    inner class V2 {
      @ParameterizedTest
      @ValueSource(
        strings = [
          "normal",
          "mhapElliottHouse",
          "mhapStJosephs",
          "rfap",
        ],
      )
      fun `returns duration 12 weeks when apType is normal or mhapElliottHouse or mhapStJosephs or rfap`(apType: String) {
        val application = ApprovedPremisesApplicationEntityFactory()
          .withDefaults()
          .produce()

        val sentenceType = SentenceTypeOption.entries.toTypedArray().random()

        every { applicationService.getApplication(application.id) } returns application
        every { tierService.getTier(application.crn) } returns TierDtoFactory().withVersion(
          TierVersionDto.V2,
        ).produce()

        val defaultDuration = cas1RequestForPlacementService.defaultDurations(application.id, ApType.valueOf(apType), sentenceType)

        assertThatCasResult(defaultDuration).isSuccess().with {
          assertThat(it.defaultDurationDays).isEqualTo(Period.ofWeeks(12).days)
          assertThat(it.maxDurationDays).isNull()
        }
      }

      @Test
      fun `returns duration 26 weeks when apType is pipe`() {
        val application = ApprovedPremisesApplicationEntityFactory()
          .withDefaults()
          .produce()

        val sentenceType = SentenceTypeOption.entries.toTypedArray().random()

        every { applicationService.getApplication(application.id) } returns application
        every { tierService.getTier(application.crn) } returns TierDtoFactory().withVersion(
          TierVersionDto.V2,
        ).produce()

        val defaultDuration = cas1RequestForPlacementService.defaultDurations(application.id, ApType.pipe, sentenceType)

        assertThatCasResult(defaultDuration).isSuccess().with {
          assertThat(it.defaultDurationDays).isEqualTo(Period.ofWeeks(26).days)
          assertThat(it.maxDurationDays).isNull()
        }
      }

      @Test
      fun `returns duration 52 weeks when apType is esap`() {
        val application = ApprovedPremisesApplicationEntityFactory()
          .withDefaults()
          .produce()

        val sentenceType = SentenceTypeOption.entries.toTypedArray().random()

        every { applicationService.getApplication(application.id) } returns application
        every { tierService.getTier(application.crn) } returns TierDtoFactory().withVersion(
          TierVersionDto.V2,
        ).produce()

        val defaultDuration = cas1RequestForPlacementService.defaultDurations(application.id, ApType.esap, sentenceType)

        assertThatCasResult(defaultDuration).isSuccess().with {
          assertThat(it.defaultDurationDays).isEqualTo(Period.ofWeeks(52).days)
          assertThat(it.maxDurationDays).isNull()
        }
      }
    }

    @Nested
    inner class V3 {

      @Test
      fun `error if is_womens_application is null`() {
        val application = ApprovedPremisesApplicationEntityFactory()
          .withDefaults()
          .withId(UUID.fromString("5a3ddade-e24b-481a-8d75-56a546839f9c"))
          .withIsWomensApplication(null)
          .produce()

        every { applicationService.getApplication(application.id) } returns application

        every { tierService.getTier(application.crn) } returns TierDtoFactory()
          .withVersion(TierVersionDto.V3)
          .withTierScore("A")
          .produce()

        assertThatThrownBy {
          cas1RequestForPlacementService.defaultDurations(
            applicationId = application.id,
            apType = ApType.normal,
            sentenceType = SentenceTypeOption.ipp,
            exceptionalApplication = false,
          )
        }.hasMessage("Cannot calculate duration for application 5a3ddade-e24b-481a-8d75-56a546839f9c because isWomensApplication is not set")
      }

      @ParameterizedTest(name = "{0}")
      @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.service.cas1.Cas1RequestForPlacementServiceTest#durationCalculationExpectations")
      fun `calculate duration for tier v3 with all criteria combinations`(
        expectation: DurationCalculationExpectation,
      ) {
        val application = ApprovedPremisesApplicationEntityFactory()
          .withDefaults()
          .withIsWomensApplication(expectation.isWomensApplication)
          .produce()

        every { applicationService.getApplication(application.id) } returns application

        every { tierService.getTier(application.crn) } returns TierDtoFactory()
          .withVersion(TierVersionDto.V3)
          .withTierScore(expectation.tier)
          .produce()

        val defaultDuration = cas1RequestForPlacementService.defaultDurations(
          applicationId = application.id,
          apType = expectation.apType,
          sentenceType = expectation.sentenceType,
          exceptionalApplication = expectation.exceptionStatus,
        )

        assertThatCasResult(defaultDuration).isSuccess().with {
          if (expectation.expectedDurationWeeks == null) {
            assertThat(it.defaultDurationDays).isNull()
          } else {
            assertThat(it.defaultDurationDays).isEqualTo(expectation.expectedDurationWeeks * 7)
          }
          assertThat(it.maxDurationDays).isNull()
        }
      }
    }
  }

  companion object {
    private val user = UserEntityFactory()
      .withDefaults()
      .produce()

    @SuppressWarnings("CyclomaticComplexMethod")
    @JvmStatic
    fun durationCalculationExpectations(): Stream<Arguments> {
      val path = "cas1/expected-duration-calculations.csv"

      val input = javaClass.classLoader.getResourceAsStream(path) ?: error("resource '$path' not found")

      val records = CSVFormat.DEFAULT
        .builder()
        .setHeader()
        .setSkipHeaderRecord(true)
        .build()
        .parse(InputStreamReader(input))

      val expectations = records.flatMap { record ->

        fun normaliseColValue(header: String) = record[header]?.trim()?.uppercase() ?: error("No $header defined")

        val apTypes = when (val apTypeRawValue = normaliseColValue("AP Type")) {
          "STANDARD AP" -> listOf(ApType.normal)
          "PIPE AP" -> listOf(ApType.pipe)
          "ESAP AP" -> listOf(ApType.esap)
          "RFAP AP" -> listOf(ApType.rfap)
          "MENTAL HEALTH AP" -> listOf(ApType.mhapElliottHouse, ApType.mhapStJosephs)
          "ANY" -> ApType.entries
          else -> error("Unknown AP Type $apTypeRawValue")
        }

        val placementPeriodResultRawValue = normaliseColValue("Placement Period Result")
        val expectedDurationWeeks = if (placementPeriodResultRawValue.endsWith("WEEKS")) {
          // MAX xyz Weeks
          if (placementPeriodResultRawValue.startsWith("MAX")) {
            placementPeriodResultRawValue.split(" ")[1].toInt()
            // xyz Weeks
          } else {
            placementPeriodResultRawValue.split(" ")[0].toInt()
          }
        } else if (placementPeriodResultRawValue == "CANNOT BE CALCULATED") {
          null
        } else {
          error("Unexpected value '$placementPeriodResultRawValue'")
        }

        val tierScore = when (val tierScoreRaw = normaliseColValue("Tier Score")) {
          "UNSUPERVISED" -> "NOT_SUPERVISED"
          else -> tierScoreRaw
        }

        val isWomensApplication = normaliseColValue("Gender") == "FEMALE"

        val sentenceTypes = when (val sentenceTypeRaw = normaliseColValue("Sentence type")) {
          "IPP" -> listOf(SentenceTypeOption.ipp)
          "NOT IPP" -> SentenceTypeOption.entries.filter { it != SentenceTypeOption.ipp }
          "ANY" -> SentenceTypeOption.entries.toList()
          else -> error("Unexpected value '$sentenceTypeRaw'")
        }

        val exceptionStatuses = when (val exceptionStatusRaw = normaliseColValue("Exception Status")) {
          "FALSE" -> listOf(false)
          "TRUE" -> listOf(true)
          "ANY" -> listOf(true, false)
          else -> error("Unexpected value '$exceptionStatusRaw'")
        }

        apTypes.flatMap { apType ->
          sentenceTypes.flatMap { sentenceType ->
            exceptionStatuses.map { exceptionStatus ->
              DurationCalculationExpectation(
                fromCsvRow = record.recordNumber + 1,
                apType = apType,
                tier = tierScore,
                isWomensApplication = isWomensApplication,
                sentenceType = sentenceType,
                exceptionStatus = exceptionStatus,
                expectedDurationWeeks = expectedDurationWeeks,
              )
            }
          }
        }
      }

      return expectations.map { Arguments.of(it) }.stream()
    }
  }
}
