package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.unit.service

import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.data.repository.findByIdOrNull
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.Cas3BookingEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.Cas3CancellationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.Cas3PremisesEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.TemporaryAccommodationApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.TemporaryAccommodationAssessmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3BookingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3EligibilityOverrideDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalCurrentApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalLatestBookingDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalLatestBookingPremisesDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalPreviousBookingCancellationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalPreviousBookingDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalSubmittedApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3StaffDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.Cas3BookingStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.Cas3SubmitApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.TemporaryAccommodationAssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.service.Cas3ApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.service.Cas3BookingService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.service.Cas3DomainEventService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.transformer.Cas3ApplicationTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.community.OffenderDetailSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.community.OffenderIds
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.community.OffenderLanguages
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.community.OffenderProfile
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.factory.TierDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApAreaEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CancellationReasonEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.NameFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PersonRisksFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ProbationRegionEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ReferralRejectionReasonEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserRoleAssignmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.LockableApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.LockableApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ProbationDeliveryUnitEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ProbationDeliveryUnitRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ProbationRegionRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.TemporaryAccommodationApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.TemporaryAccommodationApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.TemporaryAccommodationApplicationSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.UserRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.Mappa
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.RiskWithStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.RoshRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.AssessmentService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderRisksService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UserAccessService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UserService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas3LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.assertThatCasResult
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

class Cas3ApplicationServiceTest {
  private val now = OffsetDateTime.now()
  private val mockApplicationRepository = mockk<ApplicationRepository>()
  private val mockTemporaryAccommodationApplicationRepository = mockk<TemporaryAccommodationApplicationRepository>()
  private val mockLockableApplicationRepository = mockk<LockableApplicationRepository>()
  private val mockProbationDeliveryUnitRepository = mockk<ProbationDeliveryUnitRepository>()
  private val mockUserRepository = mockk<UserRepository>()
  private val mockCas3BookingRepository = mockk<Cas3BookingRepository>()
  private val mockAssessmentService = mockk<AssessmentService>()
  private val mockUserAccessService = mockk<UserAccessService>()
  private val mockUserService = mockk<UserService>()
  private val mockCas3DomainEventService = mockk<Cas3DomainEventService>()
  private val mockOffenderService = mockk<OffenderService>()
  private val mockOffenderRisksService = mockk<OffenderRisksService>()
  private val mockJsonMapper = mockk<JsonMapper>()
  private val mockProbationRegionRepository = mockk<ProbationRegionRepository>()
  private val mockCas3BookingService = mockk<Cas3BookingService>()
  private val mockCas3ApplicationTransformer = mockk<Cas3ApplicationTransformer>()
  private val mockCaseService = mockk<CaseService>()

  private val cas3ApplicationService = Cas3ApplicationService(
    mockApplicationRepository,
    mockTemporaryAccommodationApplicationRepository,
    mockLockableApplicationRepository,
    mockProbationDeliveryUnitRepository,
    mockProbationRegionRepository,
    mockUserRepository,
    mockCas3BookingRepository,
    mockUserService,
    mockUserAccessService,
    mockAssessmentService,
    mockCas3DomainEventService,
    mockOffenderService,
    mockOffenderRisksService,
    mockJsonMapper,
    mockCas3BookingService,
    Clock.systemDefaultZone(),
    mockCas3ApplicationTransformer,
    mockCaseService,
  )

  private val uiUrl = "http://localhost/applications/#applicationId"

  val user = UserEntityFactory()
    .withUnitTestControlProbationRegion()
    .produce()

  val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
    .withCreatedByUser(user)
    .withProbationRegion(user.probationRegion)
    .withSubmittedAt(now)
    .produce()

  val inProgressApplication = TemporaryAccommodationApplicationEntityFactory()
    .withCreatedByUser(user)
    .withProbationRegion(user.probationRegion)
    .withSubmittedAt(null)
    .produce()

  @Nested
  inner class GetSuitableApplicationByCrn {
    val crn = "X123456"

    @Test
    fun `getSuitableApplicationByCrn where application does not exist returns null`() {
      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns emptyList()

      assertThat(
        cas3ApplicationService.getCurrentApplication(
          crn,
        ),
      ).isNull()
    }

    @Test
    fun `getSuitableApplicationByCrn returns most recently created at application`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val inProgressApplicationNewer = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withCreatedAt(now)
        .withSubmittedAt(null)
        .produce()

      val inProgressApplicationOlder = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withCreatedAt(now.minusDays(10))
        .produce()

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = inProgressApplicationNewer.id,
        createdAt = inProgressApplicationNewer.createdAt,
        applicationStatus = ApplicationStatus.inProgress,
        applicationSubmittedDate = null,
        createdBy = Cas3StaffDto(
          inProgressApplicationNewer.createdByUser.name,
          inProgressApplicationNewer.createdByUser.deliusUsername,
          inProgressApplicationNewer.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = null,
        assessmentStatus = null,
        bookingStatus = null,
        bookingProvisionalOfferSentDate = null,
        previousBookings = null,
        premises = null,
        uiUrl = uiUrl.replace("#applicationId", inProgressApplicationNewer.id.toString()),
        submittedApplication = null,
      )

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        inProgressApplicationNewer,
        inProgressApplicationOlder,
      )
      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(inProgressApplicationNewer, emptyList()) } returns suitableApplication
      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(inProgressApplicationNewer.id) } returns emptyList()

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }

    @Test
    fun `getSuitableApplicationByCrn does not return draft applications older than 2 months`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val inProgressApplicationOlderThanTwoMonths = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withCreatedAt(now.minusMonths(2))
        .withSubmittedAt(null)
        .produce()

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        inProgressApplicationOlderThanTwoMonths,
      )

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isNull()
    }

    @Test
    fun `getSuitableApplicationByCrn returns newest application with an arrival date in the future`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication1 = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withArrivalDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()
      val submittedApplication2 = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withArrivalDate(LocalDate.now().plusMonths(3))
        .withCreatedAt(now.minusMonths(3))
        .withSubmittedAt(now.minusMonths(3))
        .produce()
      val submittedApplication3 = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withArrivalDate(LocalDate.now().plusMonths(1))
        .withCreatedAt(now.minusMonths(5))
        .withSubmittedAt(now.minusMonths(5))
        .produce()

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication2,
        submittedApplication1,
        submittedApplication3,
      )

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = submittedApplication2.id,
        createdAt = submittedApplication2.createdAt,
        applicationStatus = ApplicationStatus.submitted,
        applicationSubmittedDate = submittedApplication2.submittedAt!!.toLocalDate(),
        createdBy = Cas3StaffDto(
          submittedApplication2.createdByUser.name,
          submittedApplication2.createdByUser.deliusUsername,
          submittedApplication2.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = null,
        assessmentStatus = null,
        bookingStatus = null,
        bookingProvisionalOfferSentDate = null,
        previousBookings = null,
        premises = null,
        uiUrl = uiUrl.replace("#applicationId", submittedApplication2.id.toString()),
        submittedApplication = Cas3ExternalSubmittedApplicationDto(
          submittedDate = submittedApplication2.submittedAt!!.toLocalDate(),
          submittedBy = Cas3StaffDto(
            submittedApplication2.createdByUser.name,
            submittedApplication2.createdByUser.deliusUsername,
            submittedApplication2.createdByUser.deliusStaffCode,
          ),
          assessmentStatus = null,
          assessmentRejectionReason = null,
          latestBooking = null,
          previousBookings = null,
        ),
      )

      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(submittedApplication2.id) } returns emptyList()
      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(submittedApplication2, emptyList()) } returns suitableApplication

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }

    @Test
    fun `getSuitableApplicationByCrn returns newest application with a personal release date in the future`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication1 = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()
      val submittedApplication2 = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(3))
        .withCreatedAt(now.minusMonths(3))
        .withSubmittedAt(now.minusMonths(3))
        .produce()
      val submittedApplication3 = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(1))
        .withCreatedAt(now.minusMonths(5))
        .withSubmittedAt(now.minusMonths(5))
        .produce()

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication2,
        submittedApplication1,
        submittedApplication3,
      )

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = submittedApplication2.id,
        createdAt = submittedApplication2.createdAt,
        applicationStatus = ApplicationStatus.submitted,
        applicationSubmittedDate = submittedApplication2.submittedAt!!.toLocalDate(),
        createdBy = Cas3StaffDto(
          submittedApplication2.createdByUser.name,
          submittedApplication2.createdByUser.deliusUsername,
          submittedApplication2.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = null,
        assessmentStatus = null,
        bookingStatus = null,
        bookingProvisionalOfferSentDate = null,
        previousBookings = null,
        premises = null,
        uiUrl = uiUrl.replace("#applicationId", submittedApplication2.id.toString()),
        submittedApplication = Cas3ExternalSubmittedApplicationDto(
          submittedDate = submittedApplication2.submittedAt!!.toLocalDate(),
          submittedBy = Cas3StaffDto(
            submittedApplication2.createdByUser.name,
            submittedApplication2.createdByUser.deliusUsername,
            submittedApplication2.createdByUser.deliusStaffCode,
          ),
          assessmentStatus = null,
          assessmentRejectionReason = null,
          latestBooking = null,
          previousBookings = null,
        ),
      )

      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(submittedApplication2.id) } returns emptyList()
      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(submittedApplication2, emptyList()) } returns suitableApplication

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }

    @Test
    fun `getSuitableApplicationByCrn returns newest application and includes assessment status`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()

      val latestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(submittedApplication)
        .withCreatedAt(now.minusDays(2))
        .produce()

      submittedApplication.assessments = mutableListOf(latestAssessment)

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = submittedApplication.id,
        createdAt = submittedApplication.createdAt,
        applicationStatus = ApplicationStatus.submitted,
        applicationSubmittedDate = submittedApplication.submittedAt!!.toLocalDate(),
        createdBy = Cas3StaffDto(
          submittedApplication.createdByUser.name,
          submittedApplication.createdByUser.deliusUsername,
          submittedApplication.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = null,
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        bookingStatus = null,
        bookingProvisionalOfferSentDate = null,
        previousBookings = null,
        premises = null,
        uiUrl = uiUrl.replace("#applicationId", submittedApplication.id.toString()),
        submittedApplication = Cas3ExternalSubmittedApplicationDto(
          submittedDate = submittedApplication.submittedAt!!.toLocalDate(),
          submittedBy = Cas3StaffDto(
            submittedApplication.createdByUser.name,
            submittedApplication.createdByUser.deliusUsername,
            submittedApplication.createdByUser.deliusStaffCode,
          ),
          assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
          assessmentRejectionReason = null,
          latestBooking = null,
          previousBookings = null,
        ),
      )

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication,
      )
      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(submittedApplication.id) } returns emptyList()
      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(submittedApplication, emptyList()) } returns suitableApplication

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }

    @Test
    fun `getSuitableApplicationByCrn returns newest application and includes rejected assessment status and reason`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()

      val latestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(submittedApplication)
        .withCreatedAt(now.minusDays(2))
        .withReferralRejectionReason(
          ReferralRejectionReasonEntityFactory()
            .withName("Some reason")
            .produce(),
        )
        .produce()

      submittedApplication.assessments = mutableListOf(latestAssessment)

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = submittedApplication.id,
        createdAt = submittedApplication.createdAt,
        applicationStatus = ApplicationStatus.submitted,
        applicationSubmittedDate = submittedApplication.submittedAt!!.toLocalDate(),
        createdBy = Cas3StaffDto(
          submittedApplication.createdByUser.name,
          submittedApplication.createdByUser.deliusUsername,
          submittedApplication.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = "Some reason",
        assessmentStatus = TemporaryAccommodationAssessmentStatus.rejected,
        bookingStatus = null,
        bookingProvisionalOfferSentDate = null,
        previousBookings = null,
        premises = null,
        uiUrl = uiUrl.replace("#applicationId", submittedApplication.id.toString()),
        submittedApplication = Cas3ExternalSubmittedApplicationDto(
          submittedDate = submittedApplication.submittedAt!!.toLocalDate(),
          submittedBy = Cas3StaffDto(
            submittedApplication.createdByUser.name,
            submittedApplication.createdByUser.deliusUsername,
            submittedApplication.createdByUser.deliusStaffCode,
          ),
          assessmentStatus = TemporaryAccommodationAssessmentStatus.rejected,
          assessmentRejectionReason = "Some reason",
          latestBooking = null,
          previousBookings = null,
        ),
      )

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication,
      )
      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(submittedApplication.id) } returns emptyList()
      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(submittedApplication, emptyList()) } returns suitableApplication

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }

    @Test
    fun `getSuitableApplicationByCrn returns newest application and includes assessment status and booking status`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()

      val latestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(submittedApplication)
        .withCreatedAt(now.minusDays(2))
        .produce()

      submittedApplication.assessments = mutableListOf(latestAssessment)

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication,
      )

      val premises = Cas3PremisesEntityFactory()
        .produce()

      val booking = Cas3BookingEntityFactory()
        .withDefaults()
        .withStatus(Cas3BookingStatus.provisional)
        .withPremises(premises)
        .withArrivalDate(LocalDate.now().plusMonths(1))
        .withDepartureDate(LocalDate.now().plusMonths(2))
        .produce()

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = submittedApplication.id,
        createdAt = submittedApplication.createdAt,
        applicationStatus = ApplicationStatus.submitted,
        applicationSubmittedDate = submittedApplication.submittedAt!!.toLocalDate(),
        createdBy = Cas3StaffDto(
          submittedApplication.createdByUser.name,
          submittedApplication.createdByUser.deliusUsername,
          submittedApplication.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = null,
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        bookingStatus = Cas3BookingStatus.provisional,
        bookingProvisionalOfferSentDate = booking.createdAt.toLocalDate(),
        previousBookings = null,
        premises = Cas3ExternalLatestBookingPremisesDto(
          startDate = booking.arrivalDate,
          endDate = booking.departureDate,
          name = booking.premises.name,
          addressLine1 = booking.premises.addressLine1,
          addressLine2 = booking.premises.addressLine2,
          town = booking.premises.town,
          postcode = booking.premises.postcode,
        ),
        uiUrl = uiUrl.replace("#applicationId", submittedApplication.id.toString()),
        submittedApplication = Cas3ExternalSubmittedApplicationDto(
          submittedDate = submittedApplication.submittedAt!!.toLocalDate(),
          submittedBy = Cas3StaffDto(
            submittedApplication.createdByUser.name,
            submittedApplication.createdByUser.deliusUsername,
            submittedApplication.createdByUser.deliusStaffCode,
          ),
          assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
          assessmentRejectionReason = null,
          latestBooking = Cas3ExternalLatestBookingDto(
            status = booking.status,
            premises = Cas3ExternalLatestBookingPremisesDto(
              startDate = booking.arrivalDate,
              endDate = booking.departureDate,
              name = booking.premises.name,
              addressLine1 = booking.premises.addressLine1,
              addressLine2 = booking.premises.addressLine2,
              town = booking.premises.town,
              postcode = booking.premises.postcode,
            ),
            provisionalOfferSentDate = booking.createdAt.toLocalDate(),
            cancellation = null,
          ),
          previousBookings = null,
        ),
      )

      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(submittedApplication, listOf(booking)) } returns suitableApplication
      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(submittedApplication.id) } returns listOf(booking)

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }

    @Test
    fun `getSuitableApplicationByCrn returns newest application and includes assessment status and latest booking status`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()

      val latestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(submittedApplication)
        .withCreatedAt(now.minusDays(2))
        .produce()

      submittedApplication.assessments = mutableListOf(latestAssessment)

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication,
      )

      val laterPremises = Cas3PremisesEntityFactory()
        .produce()

      val earlierPremises = Cas3PremisesEntityFactory()
        .produce()

      val laterBooking = Cas3BookingEntityFactory()
        .withDefaults()
        .withStatus(Cas3BookingStatus.provisional)
        .withPremises(laterPremises)
        .withArrivalDate(LocalDate.now().plusMonths(1))
        .withDepartureDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(OffsetDateTime.now().minusDays(1))
        .produce()

      val previousBooking = Cas3BookingEntityFactory()
        .withDefaults()
        .withStatus(Cas3BookingStatus.closed)
        .withPremises(earlierPremises)
        .withArrivalDate(LocalDate.now().plusMonths(1))
        .withDepartureDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(OffsetDateTime.now().minusDays(2))
        .produce()

      val cancelledPreviousBooking = Cas3BookingEntityFactory()
        .withDefaults()
        .withStatus(Cas3BookingStatus.cancelled)
        .withPremises(earlierPremises)
        .withArrivalDate(LocalDate.now().plusMonths(1))
        .withDepartureDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(OffsetDateTime.now().minusDays(3))
        .produce()

      val previousBookingCancellation = Cas3CancellationEntityFactory()
        .withBooking(cancelledPreviousBooking)
        .withReason(CancellationReasonEntityFactory().produce())
        .produce()

      val suitableApplication = Cas3ExternalCurrentApplicationDto(
        id = submittedApplication.id,
        createdAt = submittedApplication.createdAt,
        applicationStatus = ApplicationStatus.submitted,
        applicationSubmittedDate = submittedApplication.submittedAt!!.toLocalDate(),
        createdBy = Cas3StaffDto(
          submittedApplication.createdByUser.name,
          submittedApplication.createdByUser.deliusUsername,
          submittedApplication.createdByUser.deliusStaffCode,
        ),
        applicationRejectedReason = null,
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        bookingStatus = Cas3BookingStatus.provisional,
        bookingProvisionalOfferSentDate = laterBooking.createdAt.toLocalDate(),
        previousBookings = listOf(
          Cas3ExternalPreviousBookingDto(bookingStatus = previousBooking.status, cancellation = null),
          Cas3ExternalPreviousBookingDto(
            bookingStatus = cancelledPreviousBooking.status,
            cancellation =
            Cas3ExternalPreviousBookingCancellationDto(
              cancellationDate = previousBookingCancellation.createdAt.toLocalDate(),
              cancellationReason = previousBookingCancellation.reason.name,
            ),
          ),
        ),
        premises = Cas3ExternalLatestBookingPremisesDto(
          startDate = laterBooking.arrivalDate,
          endDate = laterBooking.departureDate,
          name = laterBooking.premises.name,
          addressLine1 = laterBooking.premises.addressLine1,
          addressLine2 = laterBooking.premises.addressLine2,
          town = laterBooking.premises.town,
          postcode = laterBooking.premises.postcode,
        ),
        uiUrl = uiUrl.replace("#applicationId", submittedApplication.id.toString()),
        submittedApplication = Cas3ExternalSubmittedApplicationDto(
          submittedDate = submittedApplication.submittedAt!!.toLocalDate(),
          submittedBy = Cas3StaffDto(
            submittedApplication.createdByUser.name,
            submittedApplication.createdByUser.deliusUsername,
            submittedApplication.createdByUser.deliusStaffCode,
          ),
          assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
          assessmentRejectionReason = null,
          latestBooking = Cas3ExternalLatestBookingDto(
            status = laterBooking.status,
            premises = Cas3ExternalLatestBookingPremisesDto(
              startDate = laterBooking.arrivalDate,
              endDate = laterBooking.departureDate,
              name = laterBooking.premises.name,
              addressLine1 = laterBooking.premises.addressLine1,
              addressLine2 = laterBooking.premises.addressLine2,
              town = laterBooking.premises.town,
              postcode = laterBooking.premises.postcode,
            ),
            provisionalOfferSentDate = laterBooking.createdAt.toLocalDate(),
            cancellation = null,
          ),
          previousBookings = listOf(
            Cas3ExternalPreviousBookingDto(bookingStatus = previousBooking.status, cancellation = null),
            Cas3ExternalPreviousBookingDto(
              bookingStatus = cancelledPreviousBooking.status,
              cancellation =
              Cas3ExternalPreviousBookingCancellationDto(
                cancellationDate = previousBookingCancellation.createdAt.toLocalDate(),
                cancellationReason = previousBookingCancellation.reason.name,
              ),
            ),
          ),
        ),
      )

      every { mockCas3ApplicationTransformer.transformToExternalCurrentApplicationDto(submittedApplication, listOf(previousBooking, cancelledPreviousBooking)) } returns suitableApplication
      every { mockCas3BookingRepository.findAllBookingEntityCreatedAtDesc(submittedApplication.id) } returns listOf(previousBooking, cancelledPreviousBooking)

      assertThat(
        cas3ApplicationService.getCurrentApplication(crn),
      ).isEqualTo(suitableApplication)
    }
  }

  @Nested
  inner class GetCurrentPremisesByCrn {
    val crn = "X123456"

    @Test
    fun `getCurrentPremisesByCrn where application does not exist returns null`() {
      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns emptyList()

      assertThat(
        cas3ApplicationService.getCurrentPremisesByCrn(
          crn,
        ),
      ).isNull()
    }

    @Test
    fun `getCurrentPremisesByCrn returns null when no current premises`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()

      val latestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(submittedApplication)
        .withCreatedAt(now.minusDays(2))
        .produce()

      submittedApplication.assessments = mutableListOf(latestAssessment)

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        submittedApplication,
      )

      every { mockCas3BookingService.getLatestArrivedBooking(submittedApplication.id) } returns null

      assertThat(
        cas3ApplicationService.getCurrentPremisesByCrn(crn),
      ).isNull()
    }

    @Test
    fun `getCurrentPremisesByCrn returns newest application and includes assessment status and latest current premises status`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val submittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(4))
        .withSubmittedAt(now.minusMonths(4))
        .produce()

      val latestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(submittedApplication)
        .withCreatedAt(now.minusDays(2))
        .produce()

      submittedApplication.assessments = mutableListOf(latestAssessment)

      val mostRecentSubmittedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withPersonReleaseDate(LocalDate.now().plusMonths(2))
        .withCreatedAt(now.minusMonths(1))
        .withSubmittedAt(now.minusMonths(2))
        .produce()

      val mostRecentLatestAssessment = TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(mostRecentSubmittedApplication)
        .withCreatedAt(now.minusDays(1))
        .produce()

      mostRecentSubmittedApplication.assessments = mutableListOf(mostRecentLatestAssessment)

      every { mockTemporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn) } returns listOf(
        mostRecentSubmittedApplication,
        submittedApplication,
      )

      val premises = Cas3PremisesEntityFactory()
        .produce()

      val booking = Cas3BookingEntityFactory()
        .withDefaults()
        .withStatus(Cas3BookingStatus.arrived)
        .withPremises(premises)
        .withArrivalDate(LocalDate.now().plusMonths(1))
        .withDepartureDate(LocalDate.now().plusMonths(2))
        .produce()

      val currentPremises = Cas3ExternalLatestBookingPremisesDto(
        startDate = booking.arrivalDate,
        endDate = booking.departureDate,
        name = booking.premises.name,
        addressLine1 = booking.premises.addressLine1,
        addressLine2 = booking.premises.addressLine2,
        town = booking.premises.town,
        postcode = booking.premises.postcode,
      )

      every { mockCas3BookingService.getLatestArrivedBooking(mostRecentSubmittedApplication.id) } returns null
      every { mockCas3BookingService.getLatestArrivedBooking(submittedApplication.id) } returns booking
      every { mockCas3ApplicationTransformer.transformToCas3PremisesSummary(booking) } returns currentPremises

      assertThat(
        cas3ApplicationService.getCurrentPremisesByCrn(crn),
      ).isEqualTo(currentPremises)
    }
  }

  @Nested
  inner class GetApplicationForUsername {
    @Test
    fun `getApplicationForUsername where application does not exist returns NotFound result`() {
      val distinguishedName = "SOMEPERSON"
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")

      val probationRegion = ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()
      val deletedApplication = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withYieldedCreatedByUser {
          UserEntityFactory()
            .withProbationRegion(probationRegion)
            .produce()
        }
        .withProbationRegion(probationRegion)
        .withDeletedAt(now.minusDays(10))
        .produce()

      every { mockTemporaryAccommodationApplicationRepository.findByIdOrNull(applicationId) } returns deletedApplication

      assertThat(
        cas3ApplicationService.getApplicationForUsername(
          applicationId,
          distinguishedName,
        ) is CasResult.NotFound,
      ).isTrue
    }

    @Test
    fun `getApplicationForUsername where application was deleted returns NotFound result`() {
      val distinguishedName = "SOMEPERSON"
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")

      every { mockTemporaryAccommodationApplicationRepository.findByIdOrNull(applicationId) } returns null

      assertThat(
        cas3ApplicationService.getApplicationForUsername(
          applicationId,
          distinguishedName,
        ) is CasResult.NotFound,
      ).isTrue
    }

    @Test
    fun `getApplicationForUsername where user cannot access the application returns Unauthorised result`() {
      val distinguishedName = "SOMEPERSON"
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")
      val probationRegion = ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()

      every { mockUserRepository.findByDeliusUsername(any()) } returns UserEntityFactory()
        .withDeliusUsername(distinguishedName)
        .withYieldedProbationRegion { probationRegion }
        .produce()

      every { mockTemporaryAccommodationApplicationRepository.findByIdOrNull(any()) } returns TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(
          UserEntityFactory()
            .withYieldedProbationRegion { probationRegion }
            .produce(),
        )
        .withProbationRegion(probationRegion)
        .produce()

      every { mockUserAccessService.userCanViewCas3Application(any(), any()) } returns false

      assertThat(
        cas3ApplicationService.getApplicationForUsername(
          applicationId,
          distinguishedName,
        ) is CasResult.Unauthorised,
      ).isTrue
    }

    @Test
    fun `getApplicationForUsername where user can access the application returns Success result with entity from db`() {
      val distinguishedName = "SOMEPERSON"
      val userId = UUID.fromString("239b5e41-f83e-409e-8fc0-8f1e058d417e")
      val applicationId = UUID.fromString("c1750938-19fc-48a1-9ae9-f2e119ffc1f4")
      val probationRegion = ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()

      val userEntity = UserEntityFactory()
        .withId(userId)
        .withDeliusUsername(distinguishedName)
        .withYieldedProbationRegion { probationRegion }
        .produce()

      val applicationEntity = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(userEntity)
        .withProbationRegion(probationRegion)
        .produce()

      every { mockTemporaryAccommodationApplicationRepository.findByIdOrNull(any()) } returns applicationEntity
      every { mockUserRepository.findByDeliusUsername(any()) } returns userEntity
      every { mockUserAccessService.userCanViewCas3Application(any(), any()) } returns true

      val result = cas3ApplicationService.getApplicationForUsername(applicationId, distinguishedName)

      assertThat(result is CasResult.Success).isTrue
      result as CasResult.Success

      assertThat(result.value).isEqualTo(applicationEntity)
    }
  }

  @Nested
  inner class GetApplicationSummaries {
    @Test
    fun `Get all applications where Probation Officer exists returns applications returned from repository`() {
      val userId = UUID.fromString("8a0624b8-8e92-47ce-b645-b65ea5a197d0")
      val deliusUsername = "SOMEPERSON"
      val userEntity = UserEntityFactory()
        .withId(userId)
        .withDeliusUsername(deliusUsername)
        .withYieldedProbationRegion {
          ProbationRegionEntityFactory()
            .withYieldedApArea { ApAreaEntityFactory().produce() }
            .produce()
        }
        .produce()

      val applicationSummaries = listOf(
        object : TemporaryAccommodationApplicationSummary {
          override fun getRiskRatings(): String? = null
          override fun getId(): UUID = UUID.fromString("8ecbbd9c-3c66-4f0b-8f21-87f537676422")
          override fun getCrn(): String = "CRN123"
          override fun getCreatedByUserId(): UUID = UUID.fromString("60d0a768-1d05-4538-a6fd-78eb723dd310")
          override fun getCreatedAt(): Instant = Instant.parse("2023-04-20T10:11:00+01:00")
          override fun getSubmittedAt(): Instant? = null
          override fun getLatestAssessmentSubmittedAt(): Instant? = null
          override fun getLatestAssessmentDecision(): AssessmentDecision? = null
          override fun getLatestAssessmentHasClarificationNotesWithoutResponse(): Boolean = false
          override fun getHasBooking(): Boolean = false
        },
      )

      every { mockUserRepository.findByDeliusUsername(deliusUsername) } returns userEntity
      every { mockApplicationRepository.findAllTemporaryAccommodationSummariesCreatedByUser(userId) } returns applicationSummaries

      assertThat(
        cas3ApplicationService.getApplicationSummariesForUser(userEntity),
      ).containsAll(applicationSummaries)
    }
  }

  @SuppressWarnings("UnusedPrivateProperty")
  @Nested
  inner class ApplicationSubmission {
    val applicationId: UUID = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")
    val username = "SOMEPERSON"
    val user = UserEntityFactory()
      .withDeliusUsername(this.username)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withYieldedApArea { ApAreaEntityFactory().produce() }
          .produce()
      }
      .produce()

    private val submitApplication = Cas3SubmitApplication(
      translatedDocument = {},
      arrivalDate = LocalDate.now(),
      summaryData = {
        val num = 50
        val text = "Hello world!"
      },
      probationDeliveryUnitId = UUID.randomUUID(),
    )

    private val submitTemporaryAccommodationApplicationWithMiReportingData = Cas3SubmitApplication(
      translatedDocument = {},
      arrivalDate = LocalDate.now(),
      summaryData = {
        val num = 50
        val text = "Hello world!"
      },
      isRegisteredSexOffender = true,
      needsAccessibleProperty = true,
      hasHistoryOfArson = true,
      isDutyToReferSubmitted = true,
      dutyToReferSubmissionDate = LocalDate.now().minusDays(7),
      dutyToReferOutcome = "Accepted – Prevention/ Relief Duty",
      isApplicationEligible = true,
      eligibilityReason = "homelessFromApprovedPremises",
      dutyToReferLocalAuthorityAreaName = "Aberdeen City",
      personReleaseDate = LocalDate.now().plusDays(1),
      isHistoryOfSexualOffence = true,
      probationDeliveryUnitId = UUID.randomUUID(),
      isConcerningSexualBehaviour = true,
      isConcerningArsonBehaviour = true,
      prisonReleaseTypes = listOf(
        "Standard recall",
        "ECSL",
        "PSS",
      ),
    )

    @BeforeEach
    fun setup() {
      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      every { mockJsonMapper.writeValueAsString(submitApplication.translatedDocument) } returns "{}"
      every { mockJsonMapper.writeValueAsString(submitTemporaryAccommodationApplicationWithMiReportingData.translatedDocument) } returns "{}"
    }

    @Test
    fun `submitApplication returns NotFound when application doesn't exist`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns null

      assertThat(
        cas3ApplicationService.submitApplication(
          applicationId,
          submitApplication,
        ) is CasResult.NotFound,
      ).isTrue
    }

    @Test
    fun `submitApplication returns Unauthorised when application doesn't belong to request user`() {
      val user = UserEntityFactory()
        .withDefaults()
        .produce()

      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockUserService.getUserForRequest() } returns UserEntityFactory()
        .withDeliusUsername(username)
        .withYieldedProbationRegion {
          ProbationRegionEntityFactory()
            .withYieldedApArea { ApAreaEntityFactory().produce() }
            .produce()
        }
        .produce()
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      assertThat(
        cas3ApplicationService.submitApplication(
          applicationId,
          submitApplication,
        ) is CasResult.Unauthorised,
      ).isTrue
    }

    @Test
    fun `submitApplication returns GeneralValidationError when application has already been submitted`() {
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(now)
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      val result = cas3ApplicationService.submitApplication(
        applicationId,
        submitApplication,
      )

      assertThat(result is CasResult.GeneralValidationError).isTrue
      val validatableActionResult = result as CasResult.GeneralValidationError

      assertThat(validatableActionResult.message).isEqualTo("This application has already been submitted")
    }

    @Test
    fun `submitApplication returns GeneralValidationError when application has already been deleted`() {
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withDeletedAt(now.minusDays(22))
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      val result = cas3ApplicationService.submitApplication(
        applicationId,
        submitApplication,
      )

      assertThat(result is CasResult.GeneralValidationError).isTrue
      val validatableActionResult = result as CasResult.GeneralValidationError

      assertThat(validatableActionResult.message).isEqualTo("This application has already been deleted")
    }

    @Test
    fun `submitApplication returns Success and creates assessment`() {
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockProbationDeliveryUnitRepository.findByIdOrNull(any()) } returns null
      every {
        mockAssessmentService.createTemporaryAccommodationAssessment(
          application,
          submitApplication.summaryData,
        )
      } returns TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(application)
        .withSummaryData("""{"num":50,"text":"Hello world!"}""")
        .produce()

      every { mockCas3DomainEventService.saveReferralSubmittedEvent(any()) } just Runs

      val result = cas3ApplicationService.submitApplication(
        applicationId,
        submitApplication,
      )

      assertThat(result is CasResult.Success).isTrue

      val validatableActionResult = result as CasResult.Success
      val persistedApplication = validatableActionResult.value as TemporaryAccommodationApplicationEntity
      assertThat(persistedApplication.arrivalDate).isEqualTo(
        OffsetDateTime.of(
          submitApplication.arrivalDate,
          LocalTime.MIDNIGHT,
          ZoneOffset.UTC,
        ),
      )
      assertThat(persistedApplication.eligibilityOverrideReason).isNull()
      assertThat(persistedApplication.eligibilityOverrideSupportingInformation).isNull()
      assertThat(persistedApplication.eligibilityOverrideApprovingManagerName).isNull()

      verify { mockApplicationRepository.save(any()) }
      verify(exactly = 1) {
        mockAssessmentService.createTemporaryAccommodationAssessment(
          application,
          submitApplication.summaryData,
        )
      }

      verify(exactly = 1) {
        mockCas3DomainEventService.saveReferralSubmittedEvent(application)
      }
    }

    @Test
    fun `submitApplication records eligibility override when supplied`() {
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .withProbationRegion(user.probationRegion)
        .produce()

      val submitWithOverride = submitApplication.copy(
        eligibilityOverride = Cas3EligibilityOverrideDto(
          reason = "the reason",
          supportingInformation = "the supporting info",
          approvingManagerName = "A Manager",
        ),
      )

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockProbationDeliveryUnitRepository.findByIdOrNull(any()) } returns null
      every {
        mockAssessmentService.createTemporaryAccommodationAssessment(application, submitWithOverride.summaryData)
      } returns TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(application)
        .withSummaryData("""{"num":50,"text":"Hello world!"}""")
        .produce()
      every { mockCas3DomainEventService.saveReferralSubmittedEvent(any()) } just Runs

      val result = cas3ApplicationService.submitApplication(applicationId, submitWithOverride)

      val persistedApplication = (result as CasResult.Success).value as TemporaryAccommodationApplicationEntity
      assertThat(persistedApplication.eligibilityOverrideReason).isEqualTo("the reason")
      assertThat(persistedApplication.eligibilityOverrideSupportingInformation).isEqualTo("the supporting info")
      assertThat(persistedApplication.eligibilityOverrideApprovingManagerName).isEqualTo("A Manager")
    }

    @Test
    fun `submitApplication records MI reporting data when supplied`() {
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(null)
        .withProbationRegion(user.probationRegion)
        .withName(user.name)
        .produce()

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockProbationDeliveryUnitRepository.findByIdOrNull(any()) } returns null
      every {
        mockAssessmentService.createTemporaryAccommodationAssessment(
          application,
          submitTemporaryAccommodationApplicationWithMiReportingData.summaryData,
        )
      } returns TemporaryAccommodationAssessmentEntityFactory()
        .withApplication(application)
        .withSummaryData("""{"num":50,"text":"Hello world!"}""")
        .produce()

      every { mockCas3DomainEventService.saveReferralSubmittedEvent(any()) } just Runs

      val result = cas3ApplicationService.submitApplication(
        applicationId,
        submitTemporaryAccommodationApplicationWithMiReportingData,
      )

      assertThat(result is CasResult.Success).isTrue

      val validatableActionResult = result as CasResult.Success
      val persistedApplication = validatableActionResult.value as TemporaryAccommodationApplicationEntity
      assertThat(persistedApplication.arrivalDate).isEqualTo(
        OffsetDateTime.of(
          submitApplication.arrivalDate,
          LocalTime.MIDNIGHT,
          ZoneOffset.UTC,
        ),
      )
      assertThat(persistedApplication.isRegisteredSexOffender).isEqualTo(true)
      assertThat(persistedApplication.needsAccessibleProperty).isEqualTo(true)
      assertThat(persistedApplication.hasHistoryOfArson).isEqualTo(true)
      assertThat(persistedApplication.isDutyToReferSubmitted).isEqualTo(true)
      assertThat(persistedApplication.dutyToReferSubmissionDate).isEqualTo(LocalDate.now().minusDays(7))
      assertThat(persistedApplication.isEligible).isEqualTo(true)
      assertThat(persistedApplication.eligibilityReason).isEqualTo("homelessFromApprovedPremises")
      assertThat(persistedApplication.dutyToReferLocalAuthorityAreaName).isEqualTo("Aberdeen City")
      assertThat(persistedApplication.personReleaseDate).isEqualTo(submitTemporaryAccommodationApplicationWithMiReportingData.personReleaseDate)
      assertThat(persistedApplication.probationDeliveryUnit?.id).isNull()
      assertThat(persistedApplication.name).isEqualTo(user.name)
      assertThat(persistedApplication.isHistoryOfSexualOffence).isEqualTo(true)
      assertThat(persistedApplication.isConcerningSexualBehaviour).isEqualTo(true)
      assertThat(persistedApplication.isConcerningArsonBehaviour).isEqualTo(true)
      assertThat(persistedApplication.dutyToReferOutcome).isEqualTo("Accepted – Prevention/ Relief Duty")
      assertThat(persistedApplication.prisonReleaseTypes).isEqualTo("Standard recall,ECSL,PSS")

      verify { mockApplicationRepository.save(any()) }
      verify(exactly = 1) {
        mockAssessmentService.createTemporaryAccommodationAssessment(
          application,
          submitTemporaryAccommodationApplicationWithMiReportingData.summaryData,
        )
      }
    }
  }

  @Nested
  inner class CreateApplication {
    @Test
    fun `createApplication returns Unauthorised when user doesn't have CAS3_REFERRER role`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val inmateDetail = createInmateDetail(InmateStatus.IN, "Bristol Prison")
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )
      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_ASSESSOR)
            .produce(),
        )
      }

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isUnauthorised()
    }

    @Test
    fun `createApplication returns FieldValidationError when CRN does not exist`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val inmateDetail = createInmateDetail(InmateStatus.IN, "Bristol Prison")
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.NotFound(crn)

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isFieldValidationError()
        .hasMessage("$.crn", "doesNotExist")
    }

    @Test
    fun `createApplication returns FieldValidationError when CRN is LAO restricted`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val inmateDetail = createInmateDetail(InmateStatus.IN, "Bristol Prison")
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.Success.Restricted(crn, "noms123", TierDtoFactory().produce())

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isFieldValidationError()
        .hasMessage("$.crn", "userPermission")
    }

    @Test
    fun `createApplication returns FieldValidationError when convictionId, eventNumber or offenceId are null`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val inmateDetail = createInmateDetail(InmateStatus.IN, "HMP Bristol")
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.Success.Full(
        crn = crn,
        summary = CaseSummaryFactory().produce(),
        tier = TierDtoFactory().produce(),
      )

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        null,
        null,
        null,
        personInfo = personInfo,
      )

      assertThatCasResult(result).isFieldValidationError()
        .hasMessage("$.convictionId", "empty")
        .hasMessage("$.deliusEventNumber", "empty")
        .hasMessage("$.offenceId", "empty")
    }

    @Test
    fun `createApplication returns Success with created Application + persisted Risk data`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val agencyName = "HMP Bristol"
      val inmateDetail = createInmateDetail(InmateStatus.IN, agencyName)
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.Success.Full(
        crn = crn,
        summary = CaseSummaryFactory()
          .withName(NameFactory().withForename("John").withSurname("Jonson").produce())
          .withNomsId("NOMS5511")
          .produce(),
        tier = TierDtoFactory().produce(),
      )

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockCaseService.ensureCaseExists(any()) } returns CaseDtoFactory().produce()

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

      val caseDto = CaseDtoFactory().withCrn(crn).produce()
      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.name).isEqualTo("John Jonson")
        assertThat(it.nomsNumber).isEqualTo("NOMS5511")
        assertThat(it.riskRatings).isEqualTo(riskRatings)
        assertThat(it.prisonNameOnCreation).isEqualTo(agencyName)
      }
    }

    @Test
    fun `createApplication returns Success with created Application with prison name when person status is TRN`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val agencyName = "HMP Bristol"
      val inmateDetail = createInmateDetail(InmateStatus.TRN, agencyName)
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.Success.Full(
        crn = crn,
        summary = CaseSummaryFactory().produce(),
        tier = TierDtoFactory().produce(),
      )

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockCaseService.ensureCaseExists(any()) } returns CaseDtoFactory().produce()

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

      val caseDto = CaseDtoFactory().withCrn(crn).produce()
      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.riskRatings).isEqualTo(riskRatings)
        assertThat(it.prisonNameOnCreation).isEqualTo(agencyName)
      }
    }

    @Test
    fun `createApplication returns Success with created Application without prison name when person status is Out`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val inmateDetail = createInmateDetail(InmateStatus.OUT, "HMP Bristol")
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.Success.Full(
        crn = crn,
        summary = CaseSummaryFactory().produce(),
        tier = TierDtoFactory().produce(),
      )

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockCaseService.ensureCaseExists(any()) } returns CaseDtoFactory().produce()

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

      val caseDto = CaseDtoFactory().withCrn(crn).produce()
      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isSuccess().with {
        val temporaryAccommodationApplication = it
        assertThat(temporaryAccommodationApplication.riskRatings).isEqualTo(riskRatings)
        assertThat(temporaryAccommodationApplication.prisonNameOnCreation).isNull()
      }
    }

    @Test
    fun `createApplication returns Success with created Application without prison name when assignedLivingUnit is null`() {
      val crn = "CRN345"
      val username = "SOMEPERSON"
      val offenderDetailSummary = createOffenderDetailsSummary(crn)
      val inmateDetail = createInmateDetail(InmateStatus.IN, null)
      val personInfo = PersonInfoResult.Success.Full(
        crn = crn,
        offenderDetailSummary = offenderDetailSummary,
        inmateDetail = inmateDetail,
        tier = null,
      )

      val user = userWithUsername(username).apply {
        this.roles.add(
          UserRoleAssignmentEntityFactory()
            .withUser(this)
            .withRole(UserRole.CAS3_REFERRER)
            .produce(),
        )
      }

      every { mockOffenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false) } returns PersonSummaryInfoResult.Success.Full(
        crn = crn,
        summary = CaseSummaryFactory().produce(),
        tier = TierDtoFactory().produce(),
      )

      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }
      every { mockCaseService.ensureCaseExists(any()) } returns CaseDtoFactory().produce()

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

      val caseDto = CaseDtoFactory().withCrn(crn).produce()
      every { mockCaseService.ensureCaseExists(crn) } returns caseDto
      every { mockOffenderRisksService.getPersonRisks(caseDto) } returns riskRatings

      val result = cas3ApplicationService.createApplication(
        crn,
        user,
        123,
        "1",
        "A12HI",
        personInfo = personInfo,
      )

      assertThatCasResult(result).isSuccess().with {
        assertThat(it.riskRatings).isEqualTo(riskRatings)
        assertThat(it.prisonNameOnCreation).isNull()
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

    private fun createInmateDetail(
      status: InmateStatus,
      agencyName: String?,
    ) = InmateDetail(
      offenderNo = "NOMS321",
      assignedLivingUnit = agencyName?.let {
        AssignedLivingUnit(
          agencyId = "BRI",
          locationId = 5,
          description = "B-2F-004",
          agencyName = it,
        )
      },
      custodyStatus = status,
      bookingId = null,
    )

    private fun createOffenderDetailsSummary(crn: String) = OffenderDetailSummary(
      offenderId = 547839,
      title = "Mr",
      firstName = "Greggory",
      middleNames = listOf(),
      surname = "Someone",
      previousSurname = null,
      preferredName = null,
      dateOfBirth = LocalDate.parse("1980-09-12"),
      gender = "Male",
      otherIds = OffenderIds(
        crn = crn,
        croNumber = null,
        immigrationNumber = null,
        mostRecentPrisonNumber = null,
        niNumber = null,
        nomsNumber = "NOMS321",
        pncNumber = "PNC456",
      ),
      offenderProfile = OffenderProfile(
        ethnicity = "White and Asian",
        nationality = "Spanish",
        secondaryNationality = null,
        notes = null,
        immigrationStatus = null,
        offenderLanguages = OffenderLanguages(
          primaryLanguage = null,
          otherLanguages = listOf(),
          languageConcerns = null,
          requiresInterpreter = null,
        ),
        religion = "Sikh",
        sexualOrientation = null,
        offenderDetails = null,
        remandStatus = null,
        riskColour = null,
        disabilities = listOf(),
        genderIdentity = null,
        selfDescribedGender = null,
      ),
      softDeleted = null,
      currentDisposal = "",
      partitionArea = null,
      currentRestriction = false,
      currentExclusion = false,
      isActiveProbationManagedSentence = false,
    )
  }

  @Nested
  inner class UpdateApplication {
    @Test
    fun `updateApplication returns NotFound when application doesn't exist`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")

      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns null

      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      assertThat(
        cas3ApplicationService.updateApplication(
          applicationId = applicationId,
          data = "{}",
        ) is CasResult.NotFound,
      ).isTrue
    }

    @Test
    fun `updateApplication returns Unauthorised when application doesn't belong to request user`() {
      val applicationId = UUID.fromString("fa6e97ce-7b9e-473c-883c-83b1c2af773d")
      val username = "SOMEPERSON"

      val probationRegion = ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withYieldedCreatedByUser {
          UserEntityFactory()
            .withProbationRegion(probationRegion)
            .produce()
        }
        .withProbationRegion(probationRegion)
        .produce()

      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      every { mockUserService.getUserForRequest() } returns UserEntityFactory()
        .withDeliusUsername(username)
        .withYieldedProbationRegion {
          ProbationRegionEntityFactory()
            .withYieldedApArea { ApAreaEntityFactory().produce() }
            .produce()
        }
        .produce()
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      assertThat(
        cas3ApplicationService.updateApplication(
          applicationId = applicationId,
          data = "{}",
        ) is CasResult.Unauthorised,
      ).isTrue
    }

    @Test
    fun `updateApplication returns GeneralValidationError when application has already been submitted`() {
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

      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withSubmittedAt(now)
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      val result = cas3ApplicationService.updateApplication(
        applicationId = applicationId,
        data = "{}",
      )

      assertThat(result is CasResult.GeneralValidationError).isTrue
      result as CasResult.GeneralValidationError

      assertThat(result.message).isEqualTo("This application has already been submitted")
    }

    @Test
    fun `updateApplication returns GeneralValidationError when application has already been deleted`() {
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

      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withDeletedAt(now.minusDays(7))
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application

      val result = cas3ApplicationService.updateApplication(
        applicationId = applicationId,
        data = "{}",
      )

      assertThat(result is CasResult.GeneralValidationError).isTrue
      result as CasResult.GeneralValidationError

      assertThat(result.message).isEqualTo("This application has already been deleted")
    }

    @Test
    fun `updateApplication returns Success with updated Application`() {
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

      val application = TemporaryAccommodationApplicationEntityFactory()
        .withId(applicationId)
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .produce()

      every { mockLockableApplicationRepository.acquirePessimisticLock(any()) } returns LockableApplicationEntity(UUID.randomUUID())
      every { mockUserService.getUserForRequest() } returns user
      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns application
      every { mockApplicationRepository.save(any()) } answers { it.invocation.args[0] as ApplicationEntity }

      val result = cas3ApplicationService.updateApplication(
        applicationId = applicationId,
        data = updatedData,
      )

      assertThat(result is CasResult.Success).isTrue
      result as CasResult.Success

      val approvedPremisesApplication = result.value

      assertThat(approvedPremisesApplication.data).isEqualTo(updatedData)
    }
  }

  @Nested
  inner class SoftDeleteCas3Application {

    @Test
    fun `softDeleteCas3Application returns NotFound if Application does not exist`() {
      val applicationId = UUID.fromString("6504a40f-e52e-4f6b-b340-f87b480bf41d")

      every { mockApplicationRepository.findByIdOrNull(applicationId) } returns null

      every { mockUserService.getUserForRequest() } returns user
      every { mockUserAccessService.userCanAccessTemporaryAccommodationApplication(any(), any()) } returns true

      val result = cas3ApplicationService.markApplicationAsDeleted(applicationId)

      assertThat(result is CasResult.NotFound).isTrue

      verify(exactly = 0) {
        mockCas3DomainEventService.saveDraftReferralDeletedEvent(inProgressApplication, user)
      }
    }

    @Test
    fun `softDeleteCas3Application returns GeneralValidationError if Application is already submitted`() {
      every { mockApplicationRepository.findByIdOrNull(submittedApplication.id) } returns submittedApplication
      every { mockUserService.getUserForRequest() } returns user
      every { mockUserAccessService.userCanAccessTemporaryAccommodationApplication(user, submittedApplication) } returns true

      val result = cas3ApplicationService.markApplicationAsDeleted(submittedApplication.id)

      assertThat(result is CasResult.GeneralValidationError).isTrue
      val generalValidationError = (result as CasResult.GeneralValidationError).message

      assertThat(generalValidationError).isEqualTo("Cannot mark as deleted: temporary accommodation application already submitted.")

      verify(exactly = 0) {
        mockCas3DomainEventService.saveDraftReferralDeletedEvent(inProgressApplication, user)
      }
    }

    @Test
    fun `softDelete inProgress cas3 application returns success`() {
      every { mockApplicationRepository.findByIdOrNull(inProgressApplication.id) } returns inProgressApplication
      every { mockUserService.getUserForRequest() } returns user
      every { mockUserAccessService.userCanAccessTemporaryAccommodationApplication(user, inProgressApplication) } returns true
      every { mockApplicationRepository.saveAndFlush(any()) } answers { it.invocation.args[0] as ApplicationEntity }

      every { mockCas3DomainEventService.saveDraftReferralDeletedEvent(inProgressApplication, user) } just Runs

      val result = cas3ApplicationService.markApplicationAsDeleted(inProgressApplication.id)

      assertThat(result is CasResult.Success).isTrue

      verify {
        mockApplicationRepository.saveAndFlush(
          match {
            it.id == inProgressApplication.id
          },
        )
      }

      verify(exactly = 1) {
        mockCas3DomainEventService.saveDraftReferralDeletedEvent(inProgressApplication, user)
      }
    }
  }

  @Nested
  inner class OutOfRegionFields {

    @Test
    fun `should persist and retrieve both out of region probation region and PDU fields when set`() {
      val outOfRegionProbationRegion = ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()

      val mainPdu = mockk<ProbationDeliveryUnitEntity>()
      every { mainPdu.id } returns UUID.randomUUID()
      every { mainPdu.name } returns "Main PDU"

      val outOfRegionPdu = mockk<ProbationDeliveryUnitEntity>()
      every { outOfRegionPdu.id } returns UUID.randomUUID()
      every { outOfRegionPdu.name } returns "Out Of Region PDU"

      val application = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withProbationDeliveryUnit(mainPdu)
        .withOutOfRegionProbationRegion(outOfRegionProbationRegion)
        .withoutOfRegionProbationDeliveryUnit(outOfRegionPdu)
        .produce()

      every { mockApplicationRepository.save(any()) } returns application

      val savedApplication = mockApplicationRepository.save(application)

      assertThat(savedApplication.previousReferralProbationRegion).isNotNull
      assertThat(savedApplication.previousReferralProbationRegion!!.id).isEqualTo(outOfRegionProbationRegion.id)
      assertThat(savedApplication.previousReferralProbationDeliveryUnit).isNotNull
      assertThat(savedApplication.previousReferralProbationDeliveryUnit!!.id).isEqualTo(outOfRegionPdu.id)
      assertThat(savedApplication.previousReferralProbationDeliveryUnit!!.name).isEqualTo("Out Of Region PDU")

      verify { mockApplicationRepository.save(application) }
    }

    @Test
    fun `should persist and retrieve null out of region fields when not set`() {
      val application = TemporaryAccommodationApplicationEntityFactory()
        .withCreatedByUser(user)
        .withProbationRegion(user.probationRegion)
        .withOutOfRegionProbationRegion(null)
        .withoutOfRegionProbationDeliveryUnit(null)
        .produce()

      every { mockApplicationRepository.save(any()) } returns application

      val savedApplication = mockApplicationRepository.save(application)

      assertThat(savedApplication.previousReferralProbationRegion).isNull()
      assertThat(savedApplication.previousReferralProbationDeliveryUnit).isNull()

      assertThat(savedApplication.probationRegion).isNotNull
      assertThat(savedApplication.probationRegion.id).isEqualTo(user.probationRegion.id)

      verify { mockApplicationRepository.save(application) }
    }
  }
}
