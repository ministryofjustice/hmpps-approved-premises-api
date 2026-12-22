package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.unit.service

import io.mockk.Called
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.NullSource
import org.springframework.data.repository.findByIdOrNull
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ReleaseTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SentenceTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SituationOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SubmitApprovedPremisesApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationTimelinessCategory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationUserDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1EligibilityOverrideDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1RequestedPlacementPeriod
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.TierVersionDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ApplicationUserDetailsEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ApplicationUserDetailsRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CruManagementAreaRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ReleaseType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.OfflineApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationPlaceholderEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationPlaceholderRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationCreationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationCreationService.Cas1ApplicationUpdateFields
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationDomainEventService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationEmailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationStatusService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationValidationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1AssessmentService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.dto.CaseDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApAreaRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.LockableApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.LockableApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.factory.TierDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApAreaEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesAssessmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.Cas1ApplicationUserDetailsEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.InmateDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PersonRisksFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ProbationRegionEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.Mappa
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.RiskWithStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.RoshRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.asApprovedPremisesType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderRisksService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.assertThatCasResult
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@SuppressWarnings("LargeClass")
class Cas1ApplicationCreationServiceTest {
  private val mockApplicationRepository = mockk<ApplicationRepository>()
  private val mockOffenderRisksService = mockk<OffenderRisksService>()
  private val mockCas1AssessmentService = mockk<Cas1AssessmentService>()
  private val mockOfflineApplicationRepository = mockk<OfflineApplicationRepository>()
  private val mockJsonMapper = mockk<JsonMapper>()
  private val mockApAreaRepository = mockk<ApAreaRepository>()
  private val mockCas1ApplicationDomainEventService = mockk<Cas1ApplicationDomainEventService>()
  private val mockCas1ApplicationUserDetailsRepository = mockk<Cas1ApplicationUserDetailsRepository>()
  private val mockCas1ApplicationEmailService = mockk<Cas1ApplicationEmailService>()
  private val mockPlacementApplicationPlaceholderRepository = mockk<PlacementApplicationPlaceholderRepository>()
  private val mockCas1ApplicationStatusService = mockk<Cas1ApplicationStatusService>()
  private val mockLockableApplicationRepository = mockk<LockableApplicationRepository>()
  private val mockCas1CruManagementAreaRepository = mockk<Cas1CruManagementAreaRepository>()
  private val mockCaseService = mockk<CaseService>()
  private val mockInmateDetailService = mockk<InmateDetailService>()
  private val mockCas1ApplicationValidationService = mockk<Cas1ApplicationValidationService>()

  private val applicationService = Cas1ApplicationCreationService(
    mockApplicationRepository,
    mockOffenderRisksService,
    mockCas1AssessmentService,
    mockOfflineApplicationRepository,
    mockJsonMapper,
    mockApAreaRepository,
    mockCas1ApplicationDomainEventService,
    mockCas1ApplicationUserDetailsRepository,
    mockCas1ApplicationEmailService,
    mockPlacementApplicationPlaceholderRepository,
    mockCas1ApplicationStatusService,
    Clock.systemDefaultZone(),
    mockLockableApplicationRepository,
    mockCas1CruManagementAreaRepository,
    mockCaseService,
    mockInmateDetailService,
    mockCas1ApplicationValidationService,
  )

  @Nested
  inner class CreateApprovedPremisesApplication {

    @Test
    fun `Does not create application when tier is null`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val user = userWithUsername(username)

      val caseDto = CaseDto(
        crn = "CRN345",
        nomsNumber = "nomsNo",
        name = "JANE DOE",
        tier = null,
        createdAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
        lastUpdatedAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
      )

      every { mockCaseService.ensureCaseExists(any()) } returns caseDto

      val riskRatings = PersonRisksFactory().produce()

      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      assertThrows<RuntimeException> { applicationService.createApplication(crn, user, 123, "1", "A12HI") }

      verify { mockApplicationRepository wasNot Called }
    }

    @Test
    fun `Returns success with created application, tier eligible and persists risk data and offender name`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val user = userWithUsername(username)

      val caseDto = CaseDto(
        crn = "CRN345",
        nomsNumber = "nomsNo",
        name = "JANE DOE",
        tier = TierDtoFactory().withVersion(TierVersionDto.V2).withTierScore("A0").produce(),
        createdAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
        lastUpdatedAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
      )

      every { mockCaseService.ensureCaseExists(any()) } returns caseDto

      val riskRatings = PersonRisksFactory()
        .withRoshRisks(
          RiskWithStatus(
            value = RoshRisks(
              overallRisk = "High",
              riskToChildren = "Medium",
              riskToPublic = "Low",
              riskToKnownAdult = "High",
              riskToStaff = "High",
              lastUpdated = null,
            ),
          ),
        )
        .withMappa(
          RiskWithStatus(
            value = Mappa(
              level = "",
              lastUpdated = LocalDate.parse("2022-12-12"),
            ),
          ),
        )
        .withFlags(
          RiskWithStatus(
            value = listOf(
              "flag1",
              "flag2",
            ),
          ),
        )
        .produce()

      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val savedApplication = slot<ApplicationEntity>()

      every { mockApplicationRepository.saveAndFlush(capture(savedApplication)) } answers {
        savedApplication.captured
      }

      val result = applicationService.createApplication(crn, user, 123, "1", "A12HI")

      assertThatCasResult(result).isSuccess().with {
        val outcome = it
        assertThat(outcome.tier.version).isEqualTo(TierVersionDto.V2)
        assertThat(outcome.tier.tierScore).isEqualTo("A0")
      }

      val createdApplication = savedApplication.captured as ApprovedPremisesApplicationEntity
      assertThat(createdApplication.riskRatings).isEqualTo(riskRatings)
      assertThat(createdApplication.name).isEqualTo("JANE DOE")
    }

    @Test
    fun `Returns success with created application, tier in-eligible and persists risk data and offender name`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val user = userWithUsername(username)

      val caseDto = CaseDto(
        crn = "CRN345",
        nomsNumber = "nomsNo",
        name = "JANE DOE",
        tier = TierDtoFactory().withVersion(TierVersionDto.V2).withTierScore("A0").produce(),
        createdAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
        lastUpdatedAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
      )

      every { mockCaseService.ensureCaseExists(any()) } returns caseDto

      val riskRatings = PersonRisksFactory()
        .withRoshRisks(
          RiskWithStatus(
            value = RoshRisks(
              overallRisk = "High",
              riskToChildren = "Medium",
              riskToPublic = "Low",
              riskToKnownAdult = "High",
              riskToStaff = "High",
              lastUpdated = null,
            ),
          ),
        )
        .withMappa(
          RiskWithStatus(
            value = Mappa(
              level = "",
              lastUpdated = LocalDate.parse("2022-12-12"),
            ),
          ),
        )
        .withFlags(
          RiskWithStatus(
            value = listOf(
              "flag1",
              "flag2",
            ),
          ),
        )
        .produce()

      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val savedApplication = slot<ApplicationEntity>()

      every { mockApplicationRepository.saveAndFlush(capture(savedApplication)) } answers {
        savedApplication.captured
      }

      val result = applicationService.createApplication(crn, user, 123, "1", "A12HI")

      assertThatCasResult(result).isSuccess().with {
        val outcome = it
        assertThat(outcome.tier.version).isEqualTo(TierVersionDto.V2)
        assertThat(outcome.tier.tierScore).isEqualTo("A0")
      }

      val createdApplication = savedApplication.captured as ApprovedPremisesApplicationEntity
      assertThat(createdApplication.riskRatings).isEqualTo(riskRatings)
      assertThat(createdApplication.name).isEqualTo("JANE DOE")
    }

    @ParameterizedTest
    @CsvSource("A1", "A2", "A3", "B1", "B2", "B3")
    fun `Returns success with created application, tier eligible and persists risk data and offender name when gender is null`(tierScore: String) {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val user = userWithUsername(username)

      val caseDto = CaseDto(
        crn = "CRN345",
        nomsNumber = "nomsNo",
        name = "JANE DOE",
        tier = TierDtoFactory().withVersion(TierVersionDto.V2).withTierScore(tierScore).produce(),
        createdAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
        lastUpdatedAt = OffsetDateTime.of(2025, 3, 5, 10, 30, 0, 0, ZoneOffset.UTC),
      )

      every { mockCaseService.ensureCaseExists(any()) } returns caseDto

      val riskRatings = PersonRisksFactory()
        .withRoshRisks(
          RiskWithStatus(
            value = RoshRisks(
              overallRisk = "High",
              riskToChildren = "Medium",
              riskToPublic = "Low",
              riskToKnownAdult = "High",
              riskToStaff = "High",
              lastUpdated = null,
            ),
          ),
        )
        .withMappa(
          RiskWithStatus(
            value = Mappa(
              level = "",
              lastUpdated = LocalDate.parse("2022-12-12"),
            ),
          ),
        )
        .withFlags(
          RiskWithStatus(
            value = listOf(
              "flag1",
              "flag2",
            ),
          ),
        )
        .produce()

      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val savedApplication = slot<ApplicationEntity>()

      every { mockApplicationRepository.saveAndFlush(capture(savedApplication)) } answers {
        savedApplication.captured
      }

      val result = applicationService.createApplication(crn, user, 123, "1", "A12HI")

      assertThatCasResult(result).isSuccess().with {
        val outcome = it
        assertThat(outcome.tier.version).isEqualTo(TierVersionDto.V2)
        assertThat(outcome.tier.tierScore).isEqualTo(tierScore)
      }

      val createdApplication = savedApplication.captured as ApprovedPremisesApplicationEntity
      assertThat(createdApplication.riskRatings).isEqualTo(riskRatings)
      assertThat(createdApplication.name).isEqualTo("JANE DOE")
    }
  }

  @Nested
  inner class UpdateApplication {

    val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")
    val username = "SOMEPERSON"

    val user = UserEntityFactory()
      .withDeliusUsername(username)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withYieldedApArea { ApAreaEntityFactory().produce() }
          .produce()
      }
      .produce()

    val updatedData = """
      {
        "aProperty": "value"
      }
    """

    val application = ApprovedPremisesApplicationEntityFactory()
      .withId(applicationId)
      .withCreatedByUser(user)
      .withCreatedAt(OffsetDateTime.now())
      .produce()

    @BeforeEach
    fun setupLockMock() {
      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
    }

    @Test
    fun `returns NotFound when application doesn't exist`() {
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns null

      assertThatCasResult(
        applicationService.updateApplication(
          applicationId = applicationId,
          Cas1ApplicationUpdateFields(
            isWomensApplication = false,
            apType = null,
            releaseType = null,
            arrivalDate = null,
            data = "{}",
            isInapplicable = null,
            noticeType = Cas1ApplicationTimelinessCategory.standard,
            document = null,
          ),
          userForRequest = user,
        ),
      ).isNotFound(expectedEntityType = "Application", expectedId = applicationId)
    }

    @Test
    fun `returns Unauthorised when application doesn't belong to request user`() {
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      val otherUser = UserEntityFactory()
        .withDeliusUsername(username)
        .withYieldedProbationRegion {
          ProbationRegionEntityFactory()
            .withYieldedApArea { ApAreaEntityFactory().produce() }
            .produce()
        }.produce()

      assertThatCasResult(
        applicationService.updateApplication(
          applicationId = applicationId,
          Cas1ApplicationUpdateFields(
            isWomensApplication = false,
            apType = null,
            releaseType = null,
            arrivalDate = null,
            data = "{}",
            isInapplicable = null,
            noticeType = Cas1ApplicationTimelinessCategory.standard,
            document = null,
          ),
          userForRequest = otherUser,
        ),
      ).isUnauthorised()
    }

    @Test
    fun `returns GeneralValidationError when application has already been submitted`() {
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      application.submittedAt = OffsetDateTime.now()

      val result = applicationService.updateApplication(
        applicationId = applicationId,
        Cas1ApplicationUpdateFields(
          isWomensApplication = false,
          apType = null,
          releaseType = null,
          arrivalDate = null,
          data = "{}",
          isInapplicable = null,
          noticeType = Cas1ApplicationTimelinessCategory.emergency,
          document = null,
        ),
        userForRequest = user,
      )

      assertThatCasResult(result).isGeneralValidationError("This application has already been submitted")
    }

    @EnumSource(
      value = ApprovedPremisesApplicationStatus::class,
      mode = EnumSource.Mode.EXCLUDE,
      names = [ "STARTED", "INAPPLICABLE" ],
    )
    @ParameterizedTest
    fun `returns GeneralValidationError when application doesn't not have a suitable state`(status: ApprovedPremisesApplicationStatus) {
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      application.status = status

      val result = applicationService.updateApplication(
        applicationId = applicationId,
        Cas1ApplicationUpdateFields(
          isWomensApplication = false,
          apType = null,
          releaseType = null,
          arrivalDate = null,
          data = "{}",
          isInapplicable = null,
          noticeType = Cas1ApplicationTimelinessCategory.emergency,
          document = null,
        ),
        userForRequest = user,
      )

      assertThatCasResult(result).isGeneralValidationError("An application with the status $status cannot be updated.")
    }

    @ParameterizedTest
    @EnumSource(ApType::class)
    fun `Success with updated Application when using apType`(apType: ApType) {
      setupMocksForSuccess()

      val theApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "applicantName" && it.email == "applicantEmail" && it.telephoneNumber == "applicantPhone" },
        )
      } returns theApplicantUserDetailsEntity

      val theCaseManagerUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "caseManagerName" && it.email == "caseManagerEmail" && it.telephoneNumber == "caseManagerPhone" },
        )
      } returns theCaseManagerUserDetailsEntity

      val result = applicationService.updateApplication(
        applicationId = applicationId,
        Cas1ApplicationUpdateFields(
          isWomensApplication = false,
          apType = apType,
          releaseType = ReleaseTypeOption.rotl,
          arrivalDate = LocalDate.parse("2023-04-17"),
          data = updatedData,
          isInapplicable = false,
          noticeType = Cas1ApplicationTimelinessCategory.emergency,
          document = null,
        ),
        userForRequest = user,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.data).isEqualTo(updatedData)
        assertThat(it.isWomensApplication).isEqualTo(false)
        assertThat(it.isPipeApplication).isEqualTo(apType == ApType.pipe)
        assertThat(it.isEsapApplication).isEqualTo(apType == ApType.esap)
        assertThat(it.apType).isEqualTo(apType.asApprovedPremisesType())
        assertThat(it.releaseType).isEqualTo(Cas1ReleaseType.rotl)
        assertThat(it.isInapplicable).isEqualTo(false)
        assertThat(it.arrivalDate).isEqualTo(OffsetDateTime.parse("2023-04-17T00:00:00Z"))
        assertThat(it.expectedArrivalDate).isEqualTo(LocalDate.parse("2023-04-17"))
        assertThat(it.applicantUserDetails).isNull()
        assertThat(it.caseManagerIsNotApplicant).isNull()
        assertThat(it.caseManagerUserDetails).isNull()
        assertThat(it.noticeType).isEqualTo(Cas1ApplicationTimelinessCategory.emergency)

        verify { mockCas1ApplicationStatusService.unsubmittedApplicationUpdated(it) }
      }
    }

    @ParameterizedTest
    @EnumSource(value = Cas1ApplicationTimelinessCategory::class)
    fun `sets the supplied noticeType`(noticeType: Cas1ApplicationTimelinessCategory) {
      setupMocksForSuccess()

      val theApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "applicantName" && it.email == "applicantEmail" && it.telephoneNumber == "applicantPhone" },
        )
      } returns theApplicantUserDetailsEntity

      val theCaseManagerUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "caseManagerName" && it.email == "caseManagerEmail" && it.telephoneNumber == "caseManagerPhone" },
        )
      } returns theCaseManagerUserDetailsEntity

      val result = applicationService.updateApplication(
        applicationId = applicationId,
        Cas1ApplicationUpdateFields(
          isWomensApplication = false,
          apType = ApType.pipe,
          releaseType = ReleaseTypeOption.rotl,
          arrivalDate = LocalDate.now(),
          data = updatedData,
          isInapplicable = false,
          noticeType = noticeType,
          document = null,
        ),
        userForRequest = user,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.noticeType).isEqualTo(noticeType)

        verify { mockCas1ApplicationStatusService.unsubmittedApplicationUpdated(it) }
      }
    }

    @Test
    fun `clears both arrival dates when the arrival date is removed`() {
      setupMocksForSuccess()
      application.arrivalDate = OffsetDateTime.parse("2023-04-17T00:00:00Z")
      application.expectedArrivalDate = LocalDate.parse("2023-04-17")

      val result = applicationService.updateApplication(
        applicationId = applicationId,
        updateFields = Cas1ApplicationUpdateFields(
          isWomensApplication = false,
          apType = ApType.normal,
          releaseType = ReleaseTypeOption.rotl,
          arrivalDate = null,
          data = updatedData,
          isInapplicable = false,
          noticeType = Cas1ApplicationTimelinessCategory.standard,
          document = null,
        ),
        userForRequest = user,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.arrivalDate).isNull()
        assertThat(it.expectedArrivalDate).isNull()
      }
    }

    private fun setupMocksForSuccess() {
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application
      every { mockCas1ApplicationStatusService.unsubmittedApplicationUpdated(any()) } returns Unit
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
    }
  }

  @Nested
  inner class SubmitApplication {
    val applicationId: UUID = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")
    val username = "SOMEPERSON"
    val apArea = ApAreaEntityFactory().produce()
    val user = UserEntityFactory()
      .withDefaults()
      .withDeliusUsername(this.username)
      .withApArea(apArea)
      .produce()

    private var defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
      translatedDocument = {},
      isWomensApplication = false,
      targetLocation = "SW1A 1AA",
      releaseType = ReleaseTypeOption.licence,
      type = "CAS1",
      sentenceType = SentenceTypeOption.nonStatutory,
      applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
      caseManagerIsNotApplicant = false,
      noticeType = Cas1ApplicationTimelinessCategory.standard,
      apType = ApType.normal,
      requestedPlacementDuration = 10,
      requestedPlacementPeriod = null,
    )

    @BeforeEach
    fun setup() {
      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      every { mockJsonMapper.writeValueAsString(defaultSubmitApprovedPremisesApplication.translatedDocument) } returns "{}"
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CasResultFactory#oneOfEachErrorType")
    fun `Returns validation result if validation fails`(validationResult: CasResult.Error<ApprovedPremisesApplicationEntity>) {
      every {
        mockCas1ApplicationValidationService.validateApplicationSubmission(applicationId, user, defaultSubmitApprovedPremisesApplication)
      } returns validationResult

      val result = applicationService.submitApplication(
        applicationId,
        defaultSubmitApprovedPremisesApplication,
        user,
        apAreaId = apArea.id,
      )

      assertThat(result).isEqualTo(validationResult)

      verify(exactly = 0) {
        mockApplicationRepository.save(any())
      }
    }

    @Test
    fun `Returns success when duration matches requestedPlacementPeriod duration`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .produce()

      every { mockCas1ApplicationUserDetailsRepository.save(any()) } returns Cas1ApplicationUserDetailsEntityFactory().produce()
      every { mockCas1ApplicationDomainEventService.applicationSubmitted(any(), any(), any()) } just Runs

      val submitApplication = defaultSubmitApprovedPremisesApplication.copy(
        requestedPlacementDuration = 10,
        requestedPlacementPeriod = Cas1RequestedPlacementPeriod(
          arrival = LocalDate.now(),
          duration = 10,
          arrivalFlexible = null,
        ),
      )

      setupMocksForSuccess(application, submitApplication)

      val result = applicationService.submitApplication(
        applicationId,
        submitApplication,
        user,
        apAreaId = apArea.id,
      )

      assertThatCasResult(result).isSuccess()
    }

    @ParameterizedTest
    @EnumSource(value = SituationOption::class)
    @NullSource
    @Suppress("CyclomaticComplexMethod")
    fun `Success with no requested placement period, creates assessment and stores event, triggers email`(
      situation: SituationOption?,
    ) {
      defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
        translatedDocument = {},
        apType = ApType.pipe,
        isWomensApplication = false,
        targetLocation = "SW1A 1AA",
        releaseType = ReleaseTypeOption.licence,
        type = "CAS1",
        sentenceType = SentenceTypeOption.nonStatutory,
        situation = situation,
        applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
        caseManagerIsNotApplicant = true,
        caseManagerUserDetails = Cas1ApplicationUserDetails("caseManagerName", "caseManagerEmail", "caseManagerPhone"),
        noticeType = Cas1ApplicationTimelinessCategory.standard,
        requestedPlacementDuration = 10,
        calculatedPlacementDuration = 15,
        isExceptional = true,
        requestedPlacementPeriod = null,
        eligibilityOverride = Cas1EligibilityOverrideDto(
          reason = "the reason",
          supportingInformation = "the supporting info",
          approvingManagerName = "A Manager",
          approvalDate = LocalDate.of(2026, 12, 1),
        ),
      )

      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .produce()

      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)

      val theApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "applicantName" && it.email == "applicantEmail" && it.telephoneNumber == "applicantPhone" },
        )
      } returns theApplicantUserDetailsEntity

      val theCaseManagerUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "caseManagerName" && it.email == "caseManagerEmail" && it.telephoneNumber == "caseManagerPhone" },
        )
      } returns theCaseManagerUserDetailsEntity

      val result =
        applicationService.submitApplication(
          applicationId,
          defaultSubmitApprovedPremisesApplication,
          user,
          apAreaId = apArea.id,
        )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.isPipeApplication).isTrue
        assertThat(it.isWomensApplication).isFalse
        assertThat(it.releaseType).isEqualTo(Cas1ReleaseType.licence)
        if (situation == null) {
          assertThat(it.situation).isNull()
        } else {
          assertThat(it.situation).isEqualTo(situation.toString())
        }
        assertThat(it.targetLocation).isEqualTo(defaultSubmitApprovedPremisesApplication.targetLocation)
        assertThat(it.inmateInOutStatusOnSubmission).isEqualTo("OUT")
        assertThat(it.applicantUserDetails).isEqualTo(theApplicantUserDetailsEntity)
        assertThat(it.caseManagerIsNotApplicant).isEqualTo(true)
        assertThat(it.caseManagerUserDetails).isEqualTo(theCaseManagerUserDetailsEntity)
        assertThat(it.noticeType).isEqualTo(Cas1ApplicationTimelinessCategory.standard)
        assertThat(it.apArea).isEqualTo(apArea)
        assertThat(it.cruManagementArea).isEqualTo(apArea.defaultCruManagementArea)
        assertThat(it.licenceExpiryDate).isNull()
        assertThat(it.calculatedPlacementDuration).isEqualTo(15)
        assertThat(it.isExceptional).isTrue
        assertThat(it.eligibilityOverrideReason).isEqualTo("the reason")
        assertThat(it.eligibilityOverrideSupportingInformation).isEqualTo("the supporting info")
        assertThat(it.eligibilityOverrideApprovingManagerName).isEqualTo("A Manager")
        assertThat(it.eligibilityOverrideApprovalDate).isEqualTo(LocalDate.of(2026, 12, 1))
      }

      verify { mockApplicationRepository.save(any()) }
      verify(exactly = 1) { mockCas1AssessmentService.createAssessment(application) }

      verify(exactly = 1) {
        mockCas1ApplicationDomainEventService.applicationSubmitted(
          application,
          defaultSubmitApprovedPremisesApplication,
          username,
        )
      }

      verify(exactly = 1) { mockCas1ApplicationEmailService.applicationSubmitted(application) }
      verify(exactly = 0) { mockPlacementApplicationPlaceholderRepository.save(any()) }
    }

    @ParameterizedTest
    @EnumSource(value = Cas1ApplicationTimelinessCategory::class)
    fun `Sets noticeType correctly`(noticeType: Cas1ApplicationTimelinessCategory) {
      defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
        translatedDocument = {},
        apType = ApType.pipe,
        isWomensApplication = false,
        targetLocation = "SW1A 1AA",
        releaseType = ReleaseTypeOption.licence,
        type = "CAS1",
        sentenceType = SentenceTypeOption.nonStatutory,
        applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
        caseManagerIsNotApplicant = true,
        caseManagerUserDetails = Cas1ApplicationUserDetails("caseManagerName", "caseManagerEmail", "caseManagerPhone"),
        noticeType = noticeType,
        requestedPlacementDuration = 10,
        requestedPlacementPeriod = Cas1RequestedPlacementPeriod(
          arrival = LocalDate.now().plusDays(10),
          arrivalFlexible = null,
          duration = 10,
        ),
      )

      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withCreatedAt(OffsetDateTime.now())
        .withSubmittedAt(null)
        .produce()

      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)

      val theApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "applicantName" && it.email == "applicantEmail" && it.telephoneNumber == "applicantPhone" },
        )
      } returns theApplicantUserDetailsEntity

      val theCaseManagerUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "caseManagerName" && it.email == "caseManagerEmail" && it.telephoneNumber == "caseManagerPhone" },
        )
      } returns theCaseManagerUserDetailsEntity

      val result =
        applicationService.submitApplication(
          applicationId,
          defaultSubmitApprovedPremisesApplication,
          user,
          apAreaId = apArea.id,
        )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.isPipeApplication).isTrue
        assertThat(it.isWomensApplication).isFalse
        assertThat(it.releaseType).isEqualTo(Cas1ReleaseType.licence)
        assertThat(it.noticeType).isEqualTo(noticeType)
        assertThat(it.targetLocation).isEqualTo(defaultSubmitApprovedPremisesApplication.targetLocation)
        assertThat(it.inmateInOutStatusOnSubmission).isEqualTo("OUT")
        assertThat(it.applicantUserDetails).isEqualTo(theApplicantUserDetailsEntity)
        assertThat(it.caseManagerIsNotApplicant).isEqualTo(true)
        assertThat(it.caseManagerUserDetails).isEqualTo(theCaseManagerUserDetailsEntity)
      }

      verify { mockApplicationRepository.save(any()) }
      verify(exactly = 1) { mockCas1AssessmentService.createAssessment(application) }

      verify(exactly = 1) {
        mockCas1ApplicationDomainEventService.applicationSubmitted(
          application,
          defaultSubmitApprovedPremisesApplication,
          username,
        )
      }

      verify(exactly = 1) { mockCas1ApplicationEmailService.applicationSubmitted(application) }
      verify(exactly = 1) { mockPlacementApplicationPlaceholderRepository.save(any()) }
    }

    @ParameterizedTest
    @EnumSource(ApType::class)
    fun `Sets apType correctly`(apType: ApType) {
      defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
        translatedDocument = {},
        isWomensApplication = false,
        apType = apType,
        targetLocation = "SW1A 1AA",
        releaseType = ReleaseTypeOption.licence,
        type = "CAS1",
        sentenceType = SentenceTypeOption.nonStatutory,
        applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
        caseManagerIsNotApplicant = true,
        caseManagerUserDetails = Cas1ApplicationUserDetails("caseManagerName", "caseManagerEmail", "caseManagerPhone"),
        noticeType = Cas1ApplicationTimelinessCategory.standard,
        requestedPlacementDuration = 10,
        requestedPlacementPeriod = Cas1RequestedPlacementPeriod(
          arrival = LocalDate.now().plusMonths(7),
          arrivalFlexible = null,
          duration = 10,
        ),
      )

      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withCreatedAt(OffsetDateTime.now())
        .withSubmittedAt(null)
        .produce()

      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)

      val theApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "applicantName" && it.email == "applicantEmail" && it.telephoneNumber == "applicantPhone" },
        )
      } returns theApplicantUserDetailsEntity

      val theCaseManagerUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match { it.name == "caseManagerName" && it.email == "caseManagerEmail" && it.telephoneNumber == "caseManagerPhone" },
        )
      } returns theCaseManagerUserDetailsEntity

      val result =
        applicationService.submitApplication(
          applicationId,
          defaultSubmitApprovedPremisesApplication,
          user,
          apAreaId = apArea.id,
        )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.isPipeApplication).isEqualTo(apType == ApType.pipe)
        assertThat(it.isEsapApplication).isEqualTo(apType == ApType.esap)
        assertThat(it.apType).isEqualTo(apType.asApprovedPremisesType())
        assertThat(it.isWomensApplication).isFalse
        assertThat(it.releaseType).isEqualTo(Cas1ReleaseType.licence)
        assertThat(it.noticeType).isEqualTo(Cas1ApplicationTimelinessCategory.standard)
        assertThat(it.targetLocation).isEqualTo(defaultSubmitApprovedPremisesApplication.targetLocation)
        assertThat(it.inmateInOutStatusOnSubmission).isEqualTo("OUT")
        assertThat(it.applicantUserDetails).isEqualTo(theApplicantUserDetailsEntity)
        assertThat(it.caseManagerIsNotApplicant).isEqualTo(true)
        assertThat(it.caseManagerUserDetails).isEqualTo(theCaseManagerUserDetailsEntity)
      }

      verify { mockApplicationRepository.save(any()) }
      verify(exactly = 1) { mockCas1AssessmentService.createAssessment(application) }

      verify(exactly = 1) {
        mockCas1ApplicationDomainEventService.applicationSubmitted(
          application,
          defaultSubmitApprovedPremisesApplication,
          username,
        )
      }

      verify(exactly = 1) { mockCas1ApplicationEmailService.applicationSubmitted(application) }
    }

    @Test
    fun `Updates existing application user details`() {
      defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
        translatedDocument = {},
        apType = ApType.pipe,
        isWomensApplication = false,
        targetLocation = "SW1A 1AA",
        releaseType = ReleaseTypeOption.licence,
        type = "CAS1",
        sentenceType = SentenceTypeOption.nonStatutory,
        situation = SituationOption.bailSentence,
        applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
        caseManagerIsNotApplicant = true,
        caseManagerUserDetails = Cas1ApplicationUserDetails("caseManagerName", "caseManagerEmail", "caseManagerPhone"),
        noticeType = Cas1ApplicationTimelinessCategory.standard,
        requestedPlacementDuration = 10,
      )

      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .produce()

      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)

      val existingApplicantUserDetails = Cas1ApplicationUserDetailsEntity(
        UUID.randomUUID(),
        "oldApplicantEmail",
        "oldApplicantName",
        "oldApplicantPhone",
      )
      val existingCaseManagerUserDetails = Cas1ApplicationUserDetailsEntity(
        UUID.randomUUID(),
        "oldApplicantEmail",
        "oldApplicantName",
        "oldApplicantPhone",
      )

      val theUpdatedApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match {
            it.id == existingApplicantUserDetails.id &&
              it.name == "applicantName" &&
              it.email == "applicantEmail" &&
              it.telephoneNumber == "applicantPhone"
          },
        )
      } returns theUpdatedApplicantUserDetailsEntity

      val theUpdatedCaseManagerUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(
          match {
            it.id == existingCaseManagerUserDetails.id &&
              it.name == "caseManagerName" &&
              it.email == "caseManagerEmail" &&
              it.telephoneNumber == "caseManagerPhone"
          },
        )
      } returns theUpdatedCaseManagerUserDetailsEntity

      application.applicantUserDetails = existingApplicantUserDetails
      application.caseManagerUserDetails = existingCaseManagerUserDetails

      val result =
        applicationService.submitApplication(
          applicationId,
          defaultSubmitApprovedPremisesApplication,
          user,
          apAreaId = apArea.id,
        )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.applicantUserDetails).isEqualTo(theUpdatedApplicantUserDetailsEntity)
        assertThat(it.caseManagerIsNotApplicant).isEqualTo(true)
        assertThat(it.caseManagerUserDetails).isEqualTo(theUpdatedCaseManagerUserDetailsEntity)
      }
    }

    @Test
    fun `If applicant is now case manager, removes existing case manager user details`() {
      defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
        translatedDocument = {},
        apType = ApType.pipe,
        isWomensApplication = false,
        targetLocation = "SW1A 1AA",
        releaseType = ReleaseTypeOption.licence,
        type = "CAS1",
        sentenceType = SentenceTypeOption.nonStatutory,
        situation = SituationOption.bailSentence,
        applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
        caseManagerIsNotApplicant = false,
        caseManagerUserDetails = null,
        noticeType = Cas1ApplicationTimelinessCategory.standard,
        requestedPlacementDuration = 10,
      )

      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .withApplicantUserDetails(Cas1ApplicationUserDetailsEntity(UUID.randomUUID(), "applicantName", "applicantEmail", "applicantPhone"))
        .withCaseManagerUserDetails(Cas1ApplicationUserDetailsEntity(UUID.randomUUID(), "oldCaseManEmail", "oldCaseManName", "oldCaseManPhone"))
        .produce()

      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)

      val existingApplicantUserDetails = application.applicantUserDetails!!
      val existingCaseManagerUserDetails = application.caseManagerUserDetails!!

      every {
        mockCas1ApplicationUserDetailsRepository.save(match { it.id == existingApplicantUserDetails.id })
      } answers { it.invocation.args[0] as Cas1ApplicationUserDetailsEntity }

      every { mockCas1ApplicationUserDetailsRepository.delete(existingCaseManagerUserDetails) } returns Unit

      val result = applicationService.submitApplication(
        applicationId,
        defaultSubmitApprovedPremisesApplication,
        user,
        apAreaId = apArea.id,
      )

      assertThatCasResult(result).isSuccess()

      verify { mockCas1ApplicationUserDetailsRepository.delete(existingCaseManagerUserDetails) }
    }

    @Test
    fun `clears both arrival dates when submitted without a requested placement period`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withArrivalDate(OffsetDateTime.parse("2023-04-17T00:00:00Z"))
        .withExpectedArrivalDate(LocalDate.parse("2023-04-17"))
        .produce()
      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)
      every { mockCas1ApplicationUserDetailsRepository.save(any()) } returnsArgument 0

      val result = applicationService.submitApplication(
        applicationId,
        defaultSubmitApprovedPremisesApplication,
        user,
        apAreaId = apArea.id,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.arrivalDate).isNull()
        assertThat(it.expectedArrivalDate).isNull()
      }
      verify(exactly = 0) { mockPlacementApplicationPlaceholderRepository.save(any()) }
    }

    @Test
    fun `leaves eligibility override fields null when no override is submitted`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .produce()
      val submission = defaultSubmitApprovedPremisesApplication.copy(eligibilityOverride = null)
      setupMocksForSuccess(application, submission)
      every { mockCas1ApplicationUserDetailsRepository.save(any()) } returnsArgument 0

      val result = applicationService.submitApplication(
        applicationId,
        submission,
        user,
        apAreaId = apArea.id,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.eligibilityOverrideReason).isNull()
        assertThat(it.eligibilityOverrideSupportingInformation).isNull()
        assertThat(it.eligibilityOverrideApprovingManagerName).isNull()
        assertThat(it.eligibilityOverrideApprovalDate).isNull()
      }
    }

    private fun setupMocksForSuccess(
      application: ApprovedPremisesApplicationEntity,
      submission: SubmitApprovedPremisesApplication,
    ) {
      every { mockJsonMapper.writeValueAsString(defaultSubmitApprovedPremisesApplication.translatedDocument) } returns "{}"
      every {
        mockCas1ApplicationValidationService.validateApplicationSubmission(application.id, user, submission)
      } returns CasResult.Success(application)
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockInmateDetailService.getInmateDetail(any(), any()) } returns CasResult.Success(
        InmateDetailFactory().withCustodyStatus(InmateStatus.OUT).produce(),
      )

      every { mockApAreaRepository.findByIdOrNull(apArea.id) } returns apArea

      every { mockCas1AssessmentService.createAssessment(application) } returns ApprovedPremisesAssessmentEntityFactory()
        .withApplication(application)
        .withAllocatedToUser(user)
        .produce()

      every {
        mockCas1ApplicationDomainEventService.applicationSubmitted(
          application,
          defaultSubmitApprovedPremisesApplication,
          username,
        )
      } returns Unit

      every { mockCas1ApplicationEmailService.applicationSubmitted(any()) } just Runs
      every {
        mockPlacementApplicationPlaceholderRepository.save(any())
      } answers { it.invocation.args[0] as PlacementApplicationPlaceholderEntity }
    }

    @Test
    fun `Success with requestedPlacementPeriod, creates assessment and stores event, triggers email, creates placement app placeholder`() {
      defaultSubmitApprovedPremisesApplication = SubmitApprovedPremisesApplication(
        translatedDocument = {},
        apType = ApType.pipe,
        isWomensApplication = false,
        targetLocation = "SW1A 1AA",
        releaseType = ReleaseTypeOption.licence,
        type = "CAS1",
        sentenceType = SentenceTypeOption.nonStatutory,
        situation = SituationOption.bailSentence,
        applicantUserDetails = Cas1ApplicationUserDetails("applicantName", "applicantEmail", "applicantPhone"),
        caseManagerIsNotApplicant = false,
        caseManagerUserDetails = null,
        noticeType = Cas1ApplicationTimelinessCategory.standard,
        requestedPlacementDuration = 25,
        requestedPlacementPeriod = Cas1RequestedPlacementPeriod(
          arrival = LocalDate.of(2023, 2, 1),
          duration = 25,
          arrivalFlexible = null,
        ),
      )

      val application = ApprovedPremisesApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .produce()

      setupMocksForSuccess(application, defaultSubmitApprovedPremisesApplication)

      val theApplicantUserDetailsEntity = Cas1ApplicationUserDetailsEntityFactory().produce()
      every {
        mockCas1ApplicationUserDetailsRepository.save(any())
      } returns theApplicantUserDetailsEntity

      every {
        mockPlacementApplicationPlaceholderRepository.save(any())
      } returnsArgument 0

      val result =
        applicationService.submitApplication(
          applicationId,
          defaultSubmitApprovedPremisesApplication,
          user,
          apAreaId = apArea.id,
        )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.arrivalDate).isEqualTo(OffsetDateTime.parse("2023-02-01T00:00Z"))
        assertThat(it.expectedArrivalDate).isEqualTo(LocalDate.parse("2023-02-01"))
        assertThat(it.requestedPlacementDuration).isEqualTo(25)

        val placementAppPlaceholderCaptor = slot<PlacementApplicationPlaceholderEntity>()
        verify {
          mockPlacementApplicationPlaceholderRepository.save(
            capture(placementAppPlaceholderCaptor),
          )
        }

        assertThat(placementAppPlaceholderCaptor.captured.application).isEqualTo(it)
        assertThat(placementAppPlaceholderCaptor.captured.expectedArrivalDate).isEqualTo(OffsetDateTime.parse("2023-02-01T00:00Z"))
        assertThat(placementAppPlaceholderCaptor.captured.archived).isFalse
      }
    }
  }

  private fun userWithUsername(username: String) = UserEntityFactory()
    .withDeliusUsername(username)
    .withProbationRegion(
      ProbationRegionEntityFactory()
        .withApArea(ApAreaEntityFactory().produce())
        .produce(),
    )
    .produce()
}
