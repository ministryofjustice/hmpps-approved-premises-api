package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.unit.service

import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.FullPerson
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PersonStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PersonType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SortDirection
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2CohortDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2EligibilityOverrideDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.SubmitCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2ApplicationEmailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2ApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2AssessmentService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2DomainEventService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2UserAccessService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2v2OffenderSearchResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2ApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2ApplicationSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2StatusUpdateEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationSummaryRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2LockableApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2LockableApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.ValidatableActionResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.InmateDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.SentryService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UpstreamApiException
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.PageCriteria
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.PaginationConfig
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.extractEntityFromCasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomDateBefore
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringMultiCaseWithNumbers
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

class Cas2ApplicationServiceTest {
  private val mockCas2ApplicationRepository = mockk<Cas2ApplicationRepository>()
  private val mockCas2LockableApplicationRepository = mockk<Cas2LockableApplicationRepository>()
  private val mockCas2ApplicationSummaryRepository = mockk<Cas2ApplicationSummaryRepository>()
  private val mockCas2OffenderService = mockk<Cas2OffenderService>()
  private val mockInmateDetailService = mockk<InmateDetailService>()
  private val mockCas2UserAccessService = mockk<Cas2UserAccessService>()
  private val mockDomainEventService = mockk<Cas2DomainEventService>()
  private val mockCas2AssessmentService = mockk<Cas2AssessmentService>()
  private val mockJsonMapper = mockk<JsonMapper>()
  private val mockSentryService = mockk<SentryService>()
  private val mockCaseService = mockk<CaseService>()
  private val mockCas2ApplicationEmailService = mockk<Cas2ApplicationEmailService>()

  private val cas2ApplicationService = Cas2ApplicationService(
    mockCas2ApplicationRepository,
    mockCas2LockableApplicationRepository,
    mockCas2ApplicationSummaryRepository,
    mockCas2OffenderService,
    mockInmateDetailService,
    mockCas2UserAccessService,
    mockDomainEventService,
    mockCas2AssessmentService,
    mockJsonMapper,
    mockSentryService,
    mockCaseService,
    mockCas2ApplicationEmailService,
    Clock.fixed(Instant.parse("2026-10-21T12:00:00Z"), ZoneId.of("UTC")),
    "http://frontend/applications/#id",
    "http://frontend/assess/applications/#applicationId/overview",
  )

  companion object {
    @JvmStatic
    fun inmateDetailResultsWithoutPrisonCode(): List<Arguments> = listOf(
      Arguments.of(CasResult.NotFound<InmateDetail?>("InmateDetail", "NOMS"), "Inmate Detail not found"),
      Arguments.of(CasResult.Unauthorised<InmateDetail?>(), "Inmate Detail unauthorised"),
      Arguments.of(CasResult.Success<InmateDetail?>(null), "No prison code available"),
    )
  }

  private fun applicationWithStatus(
    status: Cas2AssessmentStatus,
    createdAt: OffsetDateTime,
  ): Cas2ApplicationEntity {
    val application = Cas2ApplicationEntityFactory()
      .withCreatedByUser(Cas2UserEntityFactory().produce())
      .produce()
    application.statusUpdates = mutableListOf(
      Cas2StatusUpdateEntityFactory()
        .withApplication(application)
        .withAssessor(application.createdByUser)
        .withStatusId(status.id)
        .withCreatedAt(createdAt)
        .produce(),
    )
    return application
  }

  @Nested
  inner class IsArchived {
    @ParameterizedTest
    @CsvSource(
      "2026-09-18T23:59:59.999999Z, true",
      "2026-09-19T00:00:00Z, true",
      "2026-09-19T00:00:00.000001Z, false",
    )
    fun `archives awaiting arrival statuses at or before midnight 32 calendar days ago`(
      createdAt: OffsetDateTime,
      expected: Boolean,
    ) {
      val application = applicationWithStatus(Cas2AssessmentStatus.AWAITING_ARRIVAL, createdAt)

      assertThat(cas2ApplicationService.isArchived(application)).isEqualTo(expected)
    }

    @ParameterizedTest
    @EnumSource(Cas2AssessmentStatus::class, names = ["AWAITING_ARRIVAL"], mode = EnumSource.Mode.EXCLUDE)
    fun `does not archive other statuses even when older than the cutoff`(status: Cas2AssessmentStatus) {
      val application = applicationWithStatus(status, OffsetDateTime.parse("2026-09-01T00:00:00Z"))

      assertThat(cas2ApplicationService.isArchived(application)).isFalse()
    }

    @Test
    fun `does not archive an application with null status updates`() {
      val application = Cas2ApplicationEntityFactory()
        .withCreatedByUser(Cas2UserEntityFactory().produce())
        .produce()
      application.statusUpdates = null

      assertThat(cas2ApplicationService.isArchived(application)).isFalse()
    }

    @Test
    fun `does not archive an application with empty status updates`() {
      val application = Cas2ApplicationEntityFactory()
        .withCreatedByUser(Cas2UserEntityFactory().produce())
        .withStatusUpdates(mutableListOf())
        .produce()

      assertThat(cas2ApplicationService.isArchived(application)).isFalse()
    }

    @ParameterizedTest
    @CsvSource(
      "AWAITING_DECISION, 2026-09-18T00:00:00Z, AWAITING_ARRIVAL, false",
      "AWAITING_ARRIVAL, 2026-09-20T00:00:00Z, AWAITING_ARRIVAL, false",
      "AWAITING_ARRIVAL, 2026-09-18T00:00:00Z, AWAITING_DECISION, true",
    )
    fun `only the latest status determines whether an application is archived`(
      latestStatus: Cas2AssessmentStatus,
      latestCreatedAt: OffsetDateTime,
      olderStatus: Cas2AssessmentStatus,
      expected: Boolean,
    ) {
      val application = applicationWithStatus(latestStatus, latestCreatedAt)
      application.statusUpdates!!.add(
        Cas2StatusUpdateEntityFactory()
          .withApplication(application)
          .withAssessor(application.createdByUser)
          .withStatusId(olderStatus.id)
          .withCreatedAt(OffsetDateTime.parse("2026-09-01T00:00:00Z"))
          .produce(),
      )

      assertThat(cas2ApplicationService.isArchived(application)).isEqualTo(expected)
    }
  }

  @Nested
  inner class ArchivedDate {
    @ParameterizedTest
    @CsvSource(
      "2026-09-18T23:59:59.999999Z, 2026-10-20",
      "2026-09-19T00:00:00Z, 2026-10-21",
      "2026-09-19T00:00:00.000001Z,",
    )
    fun `returns the archive date only at or before the cutoff`(
      createdAt: OffsetDateTime,
      expectedDate: LocalDate?,
    ) {
      val application = applicationWithStatus(Cas2AssessmentStatus.AWAITING_ARRIVAL, createdAt)
      application.statusUpdates!!.add(
        Cas2StatusUpdateEntityFactory()
          .withApplication(application)
          .withAssessor(application.createdByUser)
          .withStatusId(Cas2AssessmentStatus.AWAITING_ARRIVAL.id)
          .withCreatedAt(createdAt.minusDays(1))
          .produce(),
      )

      assertThat(cas2ApplicationService.archivedDate(application)).isEqualTo(expectedDate)
    }

    @ParameterizedTest
    @EnumSource(Cas2AssessmentStatus::class, names = ["AWAITING_ARRIVAL"], mode = EnumSource.Mode.EXCLUDE)
    fun `returns null for every other status even when old`(status: Cas2AssessmentStatus) {
      val application = applicationWithStatus(status, OffsetDateTime.parse("2026-09-01T00:00:00Z"))

      assertThat(cas2ApplicationService.archivedDate(application)).isNull()
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `returns null for null or empty status history`(nullHistory: Boolean) {
      val application = applicationWithStatus(Cas2AssessmentStatus.AWAITING_ARRIVAL, OffsetDateTime.parse("2026-09-01T00:00:00Z"))
      application.statusUpdates = if (nullHistory) null else mutableListOf()

      assertThat(cas2ApplicationService.archivedDate(application)).isNull()
    }
  }

  @Nested
  inner class GetAllSubmittedCas2v2ApplicationsForAssessor {
    @Test
    fun `returns Success result with entity from db`() {
      val cas2v2ApplicationSummary = Cas2ApplicationSummaryFactory.produce(
        id = UUID.fromString("2f838a8c-dffc-48a3-9536-f0e95985e809"),
        crn = randomStringMultiCaseWithNumbers(6),
        nomsNumber = randomStringMultiCaseWithNumbers(6),
        userId = UUID.fromString("836a9460-b177-433a-a0d9-262509092c9f"),
        userName = "first last",
        createdAt = Instant.parse("2023-04-19T13:25:00+01:00"),
        submittedAt = Instant.parse("2023-04-19T13:25:30+01:00"),
        hdcEligibilityDate = LocalDate.parse("2023-04-29"),
        latestStatusUpdateLabel = null,
        latestStatusUpdateStatusId = null,
        prisonCode = "BRI",
        allocatedPomUserId = null,
        allocatedPomName = null,
        assignmentDate = null,
        currentPrisonCode = null,
      )

      PaginationConfig(defaultPageSize = 10).postInit()
      val page = mockk<Page<Cas2ApplicationSummary>>()
      val pageRequest = mockk<PageRequest>()
      val pageCriteria = PageCriteria(sortBy = "submitted_at", sortDirection = SortDirection.asc, page = 3)

      mockkStatic(PageRequest::class)

      every { PageRequest.of(2, 10, Sort.by("submitted_at").ascending()) } returns pageRequest
      every { page.content } returns listOf(cas2v2ApplicationSummary)
      every { page.totalPages } returns 10
      every { page.totalElements } returns 100

      every {
        mockCas2ApplicationSummaryRepository.findSubmittedApplications(
          Cas2ServiceOrigin.BAIL.toString(),
          PageRequest.of(
            2,
            10,
            Sort.by(Sort.Direction.ASC, "submitted_at"),
          ),
        )
      } returns page

      val (applicationSummaries, metadata) = cas2ApplicationService.getAllSubmittedCas2ApplicationsForAssessor(pageCriteria, null)

      assertThat(applicationSummaries).isEqualTo(listOf(cas2v2ApplicationSummary))
      assertThat(metadata?.currentPage).isEqualTo(3)
      assertThat(metadata?.pageSize).isEqualTo(10)
      assertThat(metadata?.totalPages).isEqualTo(10)
      assertThat(metadata?.totalResults).isEqualTo(100)
    }
  }

  @Nested
  inner class GetCas2v2ApplicationsWithPrisonCode {
    private val cas2ApplicationSummary = Cas2ApplicationSummaryFactory.produce(
      id = UUID.fromString("2f838a8c-dffc-48a3-9536-f0e95985e809"),
      crn = randomStringMultiCaseWithNumbers(6),
      nomsNumber = randomStringMultiCaseWithNumbers(6),
      userId = UUID.fromString("836a9460-b177-433a-a0d9-262509092c9f"),
      userName = "first last",
      createdAt = Instant.parse("2023-04-19T13:25:00+01:00"),
      submittedAt = Instant.parse("2023-04-19T13:25:30+01:00"),
      hdcEligibilityDate = LocalDate.parse("2023-04-29"),
      latestStatusUpdateLabel = null,
      latestStatusUpdateStatusId = null,
      prisonCode = "BRI",
      allocatedPomName = null,
      allocatedPomUserId = null,
      assignmentDate = null,
      currentPrisonCode = null,
    )
    private val page = mockk<Page<Cas2ApplicationSummary>>()
    private val pageCriteria = PageCriteria(sortBy = "submitted_at", sortDirection = SortDirection.asc, page = 3)
    private val user = Cas2UserEntityFactory()
      .withServiceOrigin(Cas2ServiceOrigin.BAIL)
      .produce()
    private val prisonCode = "BRI"

    @BeforeEach
    fun setup() {
      PaginationConfig(defaultPageSize = 10).postInit()
      every { page.content } returns listOf(cas2ApplicationSummary)
      every { page.totalPages } returns 10
      every { page.totalElements } returns 100
    }

    @ParameterizedTest
    @CsvSource(
      value = [
        "null,false,false",
        "true,true,true",
        "false,true,false",
      ],
      nullValues = ["null"],
    )
    fun `return applications for the prison filtered by submission state`(
      isSubmitted: Boolean?,
      expectedIsSubmittedProvided: Boolean,
      expectedIsSubmitted: Boolean,
    ) {
      every {
        mockCas2ApplicationSummaryRepository.findCas2ApplicationSummaries(
          serviceOrigin = Cas2ServiceOrigin.BAIL.toString(),
          userId = null,
          crnOrNomsNumber = null,
          prisonCode = prisonCode,
          applicationOrigin = null,
          isSubmittedProvided = expectedIsSubmittedProvided,
          isSubmitted = expectedIsSubmitted,
          pageable = any(),
        )
      } returns page

      val (applicationSummaries, _) = cas2ApplicationService.getCas2Applications(
        prisonCode,
        isSubmitted,
        null,
        false,
        null,
        user,
        pageCriteria,
      )

      assertThat(applicationSummaries).isEqualTo(listOf(cas2ApplicationSummary))
    }

    @Test
    fun `passes user, crn or noms number and application origin filters to the repository`() {
      every {
        mockCas2ApplicationSummaryRepository.findCas2ApplicationSummaries(
          serviceOrigin = Cas2ServiceOrigin.BAIL.toString(),
          userId = user.id,
          crnOrNomsNumber = "CRN123",
          prisonCode = null,
          applicationOrigin = ApplicationOrigin.courtBail.toString(),
          isSubmittedProvided = false,
          isSubmitted = false,
          pageable = any(),
        )
      } returns page

      val (applicationSummaries, metadata) = cas2ApplicationService.getCas2Applications(
        null,
        null,
        ApplicationOrigin.courtBail,
        true,
        "CRN123",
        user,
        pageCriteria,
      )

      assertThat(applicationSummaries).isEqualTo(listOf(cas2ApplicationSummary))
      assertThat(metadata?.currentPage).isEqualTo(3)
      assertThat(metadata?.totalResults).isEqualTo(100)
    }
  }

  @Nested
  inner class GetCas2v2ApplicationForUser {
    @Test
    fun `where cas2v2 application does not exist returns NotFound result`() {
      val user = Cas2UserEntityFactory()
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns null

      assertThat(cas2ApplicationService.getCas2ApplicationForUser(applicationId, user) is CasResult.NotFound).isTrue
    }

    @Test
    fun `where cas2v2 application is abandoned returns NotFound result`() {
      val user = Cas2UserEntityFactory()
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(any(), Cas2ServiceOrigin.BAIL) } returns
        Cas2ApplicationEntityFactory()
          .withCreatedByUser(
            Cas2UserEntityFactory()
              .withServiceOrigin(Cas2ServiceOrigin.BAIL)
              .produce(),
          )
          .withServiceOrigin(Cas2ServiceOrigin.BAIL)
          .withAbandonedAt(OffsetDateTime.now())
          .produce()

      assertThat(cas2ApplicationService.getCas2ApplicationForUser(applicationId, user) is CasResult.NotFound).isTrue
    }

    @Test
    fun `where user cannot access the cas2v2 application returns Unauthorised result`() {
      val user = Cas2UserEntityFactory()
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(any(), Cas2ServiceOrigin.BAIL) } returns
        Cas2ApplicationEntityFactory()
          .withCreatedByUser(
            Cas2UserEntityFactory()
              .withServiceOrigin(Cas2ServiceOrigin.BAIL)
              .produce(),
          )
          .withServiceOrigin(Cas2ServiceOrigin.BAIL)
          .produce()

      every { mockCas2UserAccessService.userCanViewCas2Application(any(), any()) } returns false

      assertThat(cas2ApplicationService.getCas2ApplicationForUser(applicationId, user) is CasResult.Unauthorised).isTrue
    }

    @Test
    fun `where user can access the cas2v2 application returns Success result with entity from db`() {
      val distinguishedName = "SOME PERSON"
      val userId = UUID.fromString("239b5e41-f83e-409e-8fc0-8f1e058d417e")
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")

      val userEntity = Cas2UserEntityFactory()
        .withId(userId)
        .withUsername(distinguishedName)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      val cas2ApplicationEntity = Cas2ApplicationEntityFactory()
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withCreatedByUser(userEntity)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(any(), Cas2ServiceOrigin.BAIL) } returns cas2ApplicationEntity
      every { mockCas2UserAccessService.userCanViewCas2Application(any(), any()) } returns true

      val result = cas2ApplicationService.getCas2ApplicationForUser(applicationId, userEntity)

      assertThat(result is CasResult.Success).isTrue
      val entity = extractEntityFromCasResult(result)

      assertThat(entity).isEqualTo(cas2ApplicationEntity)
    }
  }

  @Nested
  inner class CreateApplication {

    val user = Cas2UserEntityFactory()
      .withServiceOrigin(Cas2ServiceOrigin.BAIL)
      .withUserType(Cas2UserType.DELIUS)
      .produce()

    @Test
    fun `returns FieldValidationError when Offender is not found`() {
      val crn = "CRN345"
      val username = "SOME_PERSON"

      every { mockCas2OffenderService.getPersonByNomisIdOrCrn(any()) } returns Cas2v2OffenderSearchResult.NotFound(crn)

      val user = userWithUsername(username)

      val result = cas2ApplicationService.createCas2Application(crn, user)

      assertThat(result is ValidatableActionResult.FieldValidationError).isTrue
      result as ValidatableActionResult.FieldValidationError
      assertThat(result.validationMessages).containsEntry("$.crn", "doesNotExist")
    }

    @Test
    fun `returns FieldValidationError when user is not authorised to view CRN`() {
      val crn = "CRN345"
      val username = "SOME PERSON"

      every { mockCas2OffenderService.getPersonByNomisIdOrCrn(any()) } returns Cas2v2OffenderSearchResult.Forbidden(crn)

      val user = userWithUsername(username)

      val result = cas2ApplicationService.createCas2Application(crn, user)

      assertThat(result is ValidatableActionResult.FieldValidationError).isTrue
      result as ValidatableActionResult.FieldValidationError
      assertThat(result.validationMessages).containsEntry("$.crn", "userPermission")
    }

    @Test
    fun `returns Success with created Application`() {
      val crn = "CRN345"
      val username = "SOME-PERSON"
      val bailHearingDate = LocalDate.of(2024, 12, 18)

      val user = userWithUsername(username)

      every { mockCas2OffenderService.getPersonByNomisIdOrCrn(crn) } returns Cas2v2OffenderSearchResult.Success.Full(
        crn,
        FullPerson(
          name = "",
          dateOfBirth = LocalDate.now().minusYears(20).randomDateBefore(14),
          sex = "Male",
          status = PersonStatus.unknown,
          crn = crn,
          type = PersonType.fullPerson,
          isRestricted = false,
          nomsNumber = "12345",
          tier = null,
        ),
      )

      every { mockCas2ApplicationRepository.save(any()) } answers {
        it.invocation.args[0] as
          Cas2ApplicationEntity
      }

      every { mockCaseService.ensureCaseExists(any()) } returns CaseDtoFactory().produce()

      val result = cas2ApplicationService.createCas2Application(crn, user, ApplicationOrigin.prisonBail, bailHearingDate)

      assertThat(result is ValidatableActionResult.Success).isTrue
      result as ValidatableActionResult.Success
      assertThat(result.entity.crn).isEqualTo(crn)
      assertThat(result.entity.bailHearingDate).isEqualTo(bailHearingDate)
      assertThat(result.entity.applicationOrigin).isEqualTo(ApplicationOrigin.prisonBail)
      assertThat(result.entity.createdByUser).isEqualTo(user)
    }
  }

  @Nested
  inner class UpdateApplication {
    val user = Cas2UserEntityFactory()
      .withServiceOrigin(Cas2ServiceOrigin.BAIL)
      .produce()

    @Test
    fun `returns NotFound when cas2v2 application doesn't exist`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns null

      assertThat(
        cas2ApplicationService.updateCas2Application(
          applicationId = applicationId,
          data = "{}",
          user = user,
          null,
          null,
        ) is CasResult.NotFound,
      ).isTrue
    }

    @Test
    fun `returns Unauthorised when application doesn't belong to request user`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withYieldedCreatedByUser {
          Cas2UserEntityFactory()
            .withServiceOrigin(Cas2ServiceOrigin.BAIL)
            .produce()
        }
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        cas2v2Application

      assertThat(
        cas2ApplicationService.updateCas2Application(
          applicationId = applicationId,
          data = "{}",
          user = user,
          null,
          null,
        ) is CasResult.Unauthorised,
      ).isTrue
    }

    @Test
    fun `returns GeneralValidationError when cas2v2 application has already been submitted`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(OffsetDateTime.now())
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        cas2v2Application

      val result = cas2ApplicationService.updateCas2Application(
        applicationId = applicationId,
        data = "{}",
        user = user,
        null,
        null,
      )

      result as CasResult.GeneralValidationError

      assertThat(result.message).isEqualTo("This application has already been submitted")
    }

    @Test
    fun `returns GeneralValidationError when application has been abandoned`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withAbandonedAt(OffsetDateTime.now())
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns cas2v2Application

      val result = cas2ApplicationService.updateCas2Application(
        applicationId = applicationId,
        data = "{}",
        user = user,
        null,
        null,
      )

      result as CasResult.GeneralValidationError

      assertThat(result.message).isEqualTo("This application has been abandoned")
    }

    @ParameterizedTest
    @ValueSource(strings = ["<", "＜", "〈", "〈", ">", "＞", "〉", "〉", "<＜〈〈>＞〉〉"])
    fun `returns Success when an application, that contains removed malicious characters, is updated`(str: String) {
      val applicationId = UUID.fromString("dced02b1-8e3b-4ea5-bf99-1fba0ca1b87c")

      val updatedData = """
      {
        "aProperty": "val${str}ue"
      }
    """

      val application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        application

      every { mockCas2ApplicationRepository.save(any()) } answers {
        it.invocation.args[0]
          as Cas2ApplicationEntity
      }

      val result = cas2ApplicationService.updateCas2Application(
        applicationId = applicationId,
        data = updatedData,
        user = user,
        null,
        null,
      )

      result as CasResult.Success

      val cas2v2Application = extractEntityFromCasResult(result)

      assertThat(cas2v2Application.data).isEqualTo(
        """
      {
        "aProperty": "value"
      }
    """,
      )
    }

    @Test
    fun `returns Success with updated Application`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val bailHearingDate = LocalDate.of(2030, 12, 18)
      val formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
      val cohort = Cas2CohortDto.RISK_ASSESSED_RECALL_REVIEW

      val updatedData = """
      {
        "aProperty": "value",
        "bailHearingDate": "${bailHearingDate.format(formatter)}",
        "cohort": "${cohort.value}",
      }
    """

      val application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withCreatedByUser(user)
        .withCohort(Cas2Cohort.HEFR)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        application

      every { mockCas2ApplicationRepository.save(any()) } answers {
        it.invocation.args[0]
          as Cas2ApplicationEntity
      }

      val result = cas2ApplicationService.updateCas2Application(
        applicationId = applicationId,
        data = updatedData,
        user = user,
        bailHearingDate,
        Cas2CohortDto.RISK_ASSESSED_RECALL_REVIEW,
      )

      result as CasResult.Success

      val cas2v2Application = extractEntityFromCasResult(result)

      verify { mockCas2ApplicationRepository.save(application) }

      assertThat(cas2v2Application.data).isEqualTo(updatedData)
      assertThat(cas2v2Application.bailHearingDate).isEqualTo(bailHearingDate)
      assertThat(cas2v2Application.cohort).isEqualTo(Cas2Cohort.RARR)
    }
  }

  @Nested
  inner class AbandonApplication {
    val user = Cas2UserEntityFactory()
      .withServiceOrigin(Cas2ServiceOrigin.BAIL)
      .produce()

    @Test
    fun `returns NotFound when application doesn't exist`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns null

      assertThat(
        cas2ApplicationService.abandonCas2Application(
          applicationId = applicationId,
          user = user,
        ) is CasResult.NotFound,
      ).isTrue
    }

    @Test
    fun `returns Unauthorised when application doesn't belong to request user`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withYieldedCreatedByUser {
          Cas2UserEntityFactory()
            .withServiceOrigin(Cas2ServiceOrigin.BAIL)
            .produce()
        }
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        application

      assertThat(
        cas2ApplicationService.abandonCas2Application(
          applicationId = applicationId,
          user = user,
        ) is CasResult.Unauthorised,
      ).isTrue
    }

    @Test
    fun `returns Conflict Error when application has already been submitted`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withSubmittedAt(OffsetDateTime.now())
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        application

      val result = cas2ApplicationService.abandonCas2Application(
        applicationId = applicationId,
        user = user,
      )

      result as CasResult.ConflictError

      assertThat(result.message).isEqualTo("This application has already been submitted")
    }

    @Test
    fun `returns Success when application has already been abandoned`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      val application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withAbandonedAt(OffsetDateTime.now())
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        application

      val result = cas2ApplicationService.abandonCas2Application(
        applicationId = applicationId,
        user = user,
      )

      result as CasResult.Success
      assertThat(result).isNotNull
    }

    @Test
    fun `returns Success and deletes the application data`() {
      val applicationId = UUID.fromString("dced02b1-8e3b-4ea5-bf99-1fba0ca1b87c")

      val data = """
            {
              "aProperty": "value"
            }
      """

      val application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .withData(data)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns
        application

      every { mockCas2ApplicationRepository.save(any()) } answers {
        it.invocation.args[0] as Cas2ApplicationEntity
      }

      val result = cas2ApplicationService.abandonCas2Application(
        applicationId = applicationId,
        user = user,
      )

      result as CasResult.Success

      val cas2v2Application = extractEntityFromCasResult(result)

      assertThat(cas2v2Application.data).isNull()
    }
  }

  @Nested
  inner class SubmitApplication {
    val applicationId: UUID = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")
    val username = "SOME-PERSON"
    val user = Cas2UserEntityFactory()
      .withServiceOrigin(Cas2ServiceOrigin.BAIL)
      .withUsername(this.username)
      .produce()
    val hdcEligibilityDate = LocalDate.parse("2023-03-30")
    val conditionalReleaseDate = LocalDate.parse("2023-04-29")

    private val submitCas2Application = SubmitCas2Application(
      translatedDocument = {},
      applicationId = applicationId,
      preferredAreas = "Leeds | Bradford",
      hdcEligibilityDate = hdcEligibilityDate,
      conditionalReleaseDate = conditionalReleaseDate,
      telephoneNumber = "123",
      accommodationStartDate = LocalDate.parse("2025-01-21"),
      eligibilityOverride = Cas2EligibilityOverrideDto(
        reason = "the reason",
        supportingInformation = "the supporting info",
        approvingManagerName = "A Manager",
      ),
    )

    @BeforeEach
    fun setup() {
      every { mockCas2LockableApplicationRepository.acquirePessimisticLock(any()) } returns Cas2LockableApplicationEntity(UUID.randomUUID())
      every { mockJsonMapper.writeValueAsString(submitCas2Application.translatedDocument) } returns "{}"
      every { mockDomainEventService.saveApplicationSubmittedDomainEvent(any()) } just Runs
    }

    @Test
    fun `returns NotFound when application doesn't exist`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns null

      assertThat(cas2ApplicationService.submitCas2Application(submitCas2Application, user) is CasResult.NotFound).isTrue

      assertEmailAndAssessmentsWereNotCreated()
    }

    @Test
    fun `returns Unauthorised when application doesn't belong to request user`() {
      val differentUser = Cas2UserEntityFactory()
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(differentUser)
        .withApplicationOrigin(ApplicationOrigin.courtBail)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every { mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL) } returns cas2v2Application

      assertThat(cas2ApplicationService.submitCas2Application(submitCas2Application, user) is CasResult.Unauthorised).isTrue

      assertEmailAndAssessmentsWereNotCreated()
    }

    @Test
    fun `returns GeneralValidationError when application has already been submitted`() {
      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(OffsetDateTime.now())
        .withApplicationOrigin(ApplicationOrigin.courtBail)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every {
        mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)
      } returns cas2v2Application

      val result = cas2ApplicationService.submitCas2Application(submitCas2Application, user)

      assertThat(result is CasResult.GeneralValidationError).isTrue
      val validatableActionResult = result as CasResult.GeneralValidationError

      assertThat(validatableActionResult.message).isEqualTo("This application has already been submitted")

      assertEmailAndAssessmentsWereNotCreated()
    }

    @Test
    fun `returns GeneralValidationError when application has already been abandoned`() {
      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withAbandonedAt(OffsetDateTime.now())
        .withApplicationOrigin(ApplicationOrigin.courtBail)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every {
        mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)
      } returns cas2v2Application

      val result = cas2ApplicationService.submitCas2Application(submitCas2Application, user)

      assertThat(result is CasResult.GeneralValidationError).isTrue
      val validatableActionResult = result as CasResult.GeneralValidationError

      assertThat(validatableActionResult.message).isEqualTo("This application has already been abandoned")

      assertEmailAndAssessmentsWereNotCreated()
    }

    private fun assertEmailAndAssessmentsWereNotCreated() {
      verify(exactly = 0) { mockCas2AssessmentService.createCas2Assessment(any()) }
    }

    @Test
    fun `returns Success and stores event`() {
      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .withApplicationOrigin(ApplicationOrigin.courtBail)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every {
        mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)
      } returns cas2v2Application

      val inmateDetail = InmateDetailFactory()
        .withAssignedLivingUnit(
          AssignedLivingUnit(
            agencyId = "BRI",
            locationId = 1234,
            description = "description",
            agencyName = "HMP Bristol",
          ),
        )
        .produce()

      every {
        mockInmateDetailService.getInmateDetail(
          cas2v2Application.crn,
          cas2v2Application.nomsNumber.toString(),
        )
      } returns CasResult.Success(inmateDetail)

      every { mockCas2ApplicationRepository.save(any()) } answers {
        it.invocation.args[0]
          as Cas2ApplicationEntity
      }

      every { mockCas2OffenderService.getPersonByNomisIdOrCrn(cas2v2Application.crn) } returns Cas2v2OffenderSearchResult.Success.Full(
        cas2v2Application.crn,
        FullPerson(
          name = "",
          dateOfBirth = LocalDate.now().minusYears(20).randomDateBefore(14),
          sex = "Male",
          status = PersonStatus.unknown,
          crn = cas2v2Application.crn,
          type = PersonType.fullPerson,
          isRestricted = false,
          tier = null,
        ),
      )

      every { mockCas2AssessmentService.createCas2Assessment(any()) } returns any()

      every { mockCas2ApplicationEmailService.applicationSubmitted(any()) } just Runs

      val result = cas2ApplicationService.submitCas2Application(submitCas2Application, user)

      assertThat(result is CasResult.Success).isTrue
      result as CasResult.Success

      assertThat(true).isTrue
      val persistedApplication = extractEntityFromCasResult(result)

      assertThat(persistedApplication.crn).isEqualTo(cas2v2Application.crn)
      assertThat(persistedApplication.preferredAreas).isEqualTo("Leeds | Bradford")
      assertThat(persistedApplication.hdcEligibilityDate).isEqualTo(hdcEligibilityDate)
      assertThat(persistedApplication.conditionalReleaseDate).isEqualTo(conditionalReleaseDate)
      assertThat(persistedApplication.eligibilityOverrideReason).isEqualTo("the reason")
      assertThat(persistedApplication.eligibilityOverrideSupportingInformation).isEqualTo("the supporting info")
      assertThat(persistedApplication.eligibilityOverrideApprovingManagerName).isEqualTo("A Manager")

      verify { mockCas2ApplicationRepository.save(any()) }

      verify(exactly = 1) {
        mockDomainEventService.saveApplicationSubmittedDomainEvent(
          match {
            val data = it.data.eventDetails

            it.applicationId == cas2v2Application.id &&
              data.personReference.noms == cas2v2Application.nomsNumber &&
              data.personReference.crn == cas2v2Application.crn &&
              data.applicationUrl == "http://frontend/applications/${cas2v2Application.id}" &&
              data.submittedBy.staffMember.username == username &&
              data.referringPrisonCode == "BRI" &&
              data.preferredAreas == "Leeds | Bradford" &&
              data.hdcEligibilityDate == hdcEligibilityDate &&
              data.conditionalReleaseDate == conditionalReleaseDate
          },
        )
      }

      verify(exactly = 1) { mockCas2AssessmentService.createCas2Assessment(persistedApplication) }
      verify(exactly = 1) { mockCas2ApplicationEmailService.applicationSubmitted(persistedApplication) }
    }

    @Test
    fun `leaves eligibility override fields null when no override is submitted`() {
      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withApplicationOrigin(ApplicationOrigin.courtBail)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every {
        mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)
      } returns cas2v2Application

      every {
        mockInmateDetailService.getInmateDetail(cas2v2Application.crn, cas2v2Application.nomsNumber.toString())
      } returns CasResult.Success(
        InmateDetailFactory()
          .withAssignedLivingUnit(AssignedLivingUnit(agencyId = "BRI", locationId = 1234, description = "description", agencyName = "HMP Bristol"))
          .produce(),
      )

      every { mockCas2ApplicationRepository.save(any()) } answers { it.invocation.args[0] as Cas2ApplicationEntity }
      every { mockCas2AssessmentService.createCas2Assessment(any()) } returns any()
      every { mockCas2ApplicationEmailService.applicationSubmitted(any()) } just Runs

      val result = cas2ApplicationService.submitCas2Application(
        submitCas2Application.copy(eligibilityOverride = null),
        user,
      )

      val persistedApplication = extractEntityFromCasResult(result)
      assertThat(persistedApplication.eligibilityOverrideReason).isNull()
      assertThat(persistedApplication.eligibilityOverrideSupportingInformation).isNull()
      assertThat(persistedApplication.eligibilityOverrideApprovingManagerName).isNull()
    }

    @ParameterizedTest
    @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.unit.service.Cas2ApplicationServiceTest#inmateDetailResultsWithoutPrisonCode")
    fun `submits application without prison code and reports to Sentry when prison code unavailable`(
      inmateDetailResult: CasResult<InmateDetail?>,
      expectedMessage: String,
    ) {
      val cas2v2Application = Cas2ApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .withApplicationOrigin(ApplicationOrigin.courtBail)
        .withServiceOrigin(Cas2ServiceOrigin.BAIL)
        .produce()

      every {
        mockCas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)
      } returns cas2v2Application

      every {
        mockInmateDetailService.getInmateDetail(
          cas2v2Application.crn,
          cas2v2Application.nomsNumber.toString(),
        )
      } returns inmateDetailResult

      val capturedException = slot<Throwable>()
      every { mockSentryService.captureException(capture(capturedException)) } just Runs

      every { mockCas2ApplicationRepository.save(any()) } answers { it.invocation.args[0] as Cas2ApplicationEntity }
      every { mockCas2AssessmentService.createCas2Assessment(any()) } returns any()
      every { mockCas2ApplicationEmailService.applicationSubmitted(any()) } just Runs

      val result = cas2ApplicationService.submitCas2Application(submitCas2Application, user)

      assertThat(result is CasResult.Success).isTrue
      assertThat(extractEntityFromCasResult(result).referringPrisonCode).isNull()
      assertThat(capturedException.captured)
        .isInstanceOf(UpstreamApiException::class.java)
        .hasMessage(expectedMessage)
    }
  }

  @Nested
  inner class FindCompleteApplicationsByCrnAndCohorts {
    private val crn = "CRN123"
    private val cohorts = Cas2Cohort.isr()

    private fun applicationWithStatus(
      status: Cas2AssessmentStatus,
      createdAt: OffsetDateTime = OffsetDateTime.parse("2026-10-20T12:00:00Z"),
    ): Cas2ApplicationEntity {
      val application = Cas2ApplicationEntityFactory()
        .withCreatedByUser(userWithUsername("someUser"))
        .withCrn(crn)
        .withCohort(Cas2Cohort.ATCR)
        .withSubmittedAt(OffsetDateTime.parse("2026-09-01T12:00:00Z"))
        .produce()
      application.statusUpdates = mutableListOf(
        Cas2StatusUpdateEntityFactory()
          .withApplication(application)
          .withAssessor(application.createdByUser)
          .withStatusId(status.id)
          .withCreatedAt(createdAt)
          .produce(),
      )
      return application
    }

    @ParameterizedTest
    @EnumSource(Cas2AssessmentStatus::class)
    fun `filters every latest status for both recent and old updates`(status: Cas2AssessmentStatus) {
      val recent = applicationWithStatus(status)
      val old = applicationWithStatus(status, OffsetDateTime.parse("2026-09-18T00:00:00Z"))
      every {
        mockCas2ApplicationRepository.findSubmittedApplicationsByCrnAndCohorts(crn, cohorts)
      } returns listOf(recent, old)

      val result = cas2ApplicationService.findCompleteApplicationsByCrnAndCohorts(crn, cohorts)

      val expectedIds = when (status) {
        Cas2AssessmentStatus.WITHDRAWN, Cas2AssessmentStatus.OFFER_DECLINED, Cas2AssessmentStatus.CANCELLED -> listOf(recent.id, old.id)
        Cas2AssessmentStatus.AWAITING_ARRIVAL -> listOf(old.id)
        else -> emptyList()
      }
      assertThat(result.map { it.id }).containsExactlyElementsOf(expectedIds)
      verify(exactly = 1) {
        mockCas2ApplicationRepository.findSubmittedApplicationsByCrnAndCohorts(crn, cohorts)
      }
    }

    @Test
    fun `excludes applications with null or empty status updates`() {
      val nullStatuses = applicationWithStatus(Cas2AssessmentStatus.WITHDRAWN).apply { statusUpdates = null }
      val emptyStatuses = applicationWithStatus(Cas2AssessmentStatus.CANCELLED).apply { statusUpdates = mutableListOf() }
      every {
        mockCas2ApplicationRepository.findSubmittedApplicationsByCrnAndCohorts(crn, cohorts)
      } returns listOf(nullStatuses, emptyStatuses)

      val result = cas2ApplicationService.findCompleteApplicationsByCrnAndCohorts(crn, cohorts)

      assertThat(result).isEmpty()
    }

    @Test
    fun `returns empty when the repository finds no applications`() {
      every {
        mockCas2ApplicationRepository.findSubmittedApplicationsByCrnAndCohorts(crn, cohorts)
      } returns emptyList()

      val result = cas2ApplicationService.findCompleteApplicationsByCrnAndCohorts(crn, cohorts)

      assertThat(result).isEmpty()
      verify(exactly = 1) {
        mockCas2ApplicationRepository.findSubmittedApplicationsByCrnAndCohorts(crn, cohorts)
      }
    }
  }

  private fun userWithUsername(username: String) = Cas2UserEntityFactory()
    .withServiceOrigin(Cas2ServiceOrigin.BAIL)
    .withUsername(username)
    .produce()
}
