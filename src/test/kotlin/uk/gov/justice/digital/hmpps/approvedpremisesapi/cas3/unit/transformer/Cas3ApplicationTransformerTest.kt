package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.unit.transformer

import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.Person
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PersonSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.Cas3BookingEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.Cas3CancellationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.Cas3PremisesEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.TemporaryAccommodationApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.factory.TemporaryAccommodationAssessmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalCurrentApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalLatestBookingDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalLatestBookingPremisesDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalPreviousBookingCancellationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalPreviousBookingDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalSubmittedApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3StaffDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.Cas3BookingStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.TemporaryAccommodationAssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.transformer.Cas3ApplicationTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.TemporaryAccommodationApplicationSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApAreaEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.AssessmentClarificationNoteEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CancellationReasonEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PersonRisksFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ProbationRegionEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ReferralRejectionReasonEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PersonTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.RisksTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util.JsonMapperFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomDateTimeBefore
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringMultiCaseWithNumbers
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.AssessmentDecision as AssessmentDecisionApi

class Cas3ApplicationTransformerTest {
  private val mockPersonTransformer = mockk<PersonTransformer>()
  private val mockRisksTransformer = mockk<RisksTransformer>()

  private val jsonMapper = JsonMapperFactory.createJackson3JsonMapper()

  private val user = UserEntityFactory()
    .withYieldedProbationRegion {
      ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()
    }
    .produce()

  private val allocatedToUser = UserEntityFactory()
    .withYieldedProbationRegion {
      ProbationRegionEntityFactory()
        .withYieldedApArea { ApAreaEntityFactory().produce() }
        .produce()
    }
    .produce()

  private val temporaryAccommodationApplicationEntityFactory = TemporaryAccommodationApplicationEntityFactory()
    .withCreatedByUser(user)

  private val submittedTemporaryAccommodationApplicationFactory = temporaryAccommodationApplicationEntityFactory
    .withArrivalDate(OffsetDateTime.now().toLocalDate().plusDays(7))
    .withSubmittedAt(OffsetDateTime.now())

  private val awaitingClarificationNoteFactory = AssessmentClarificationNoteEntityFactory()
    .withCreatedBy(allocatedToUser)

  private val completedClarificationNoteFactory = AssessmentClarificationNoteEntityFactory()
    .withResponse("Response")
    .withCreatedBy(allocatedToUser)

  private val assessmentFactory = TemporaryAccommodationAssessmentEntityFactory()
    .withAllocatedToUser(allocatedToUser)

  private val uiUrl = "http://frontend.cas3/referrals/#applicationId/full"
  private val draftUiUrl = "http://frontend.cas3/referrals/#applicationId"

  private val cas3ApplicationsTransformer =
    Cas3ApplicationTransformer(jsonMapper, mockPersonTransformer, mockRisksTransformer, uiUrl, draftUiUrl)

  @BeforeEach
  fun setup() {
    every { mockPersonTransformer.personInfoResultToPerson(any()) } returns mockk<Person>()
    every { mockPersonTransformer.personSummaryInfoResultToPersonSummary(any()) } returns mockk<PersonSummary>()
    every { mockRisksTransformer.transformDomainToApi(any<PersonRisks>(), any<String>()) } returns mockk()
  }

  @Test
  fun `unsubmitted referrals link to the task list instead of the full referral view`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(null)
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(ApAreaEntityFactory().produce())
          .produce()
      }
      .produce()

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, null)

    assertThat(result.id).isEqualTo(application.id)
    assertThat(result.createdAt).isEqualTo(application.createdAt)
    assertThat(result.applicationStatus).isEqualTo(ApplicationStatus.inProgress)
    assertThat(result.submittedApplication).isNull()
    assertThat(result.applicationSubmittedDate).isNull()
    assertThat(result.uiUrl).isEqualTo("http://frontend.cas3/referrals/${application.id}")
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly without a booking`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .produce()

    application.assessments = mutableListOf(assessment)

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = null,
      assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
      bookingStatus = null,
      bookingProvisionalOfferSentDate = null,
      previousBookings = null,
      premises = null,
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        assessmentRejectionReason = null,
        latestBooking = null,
        previousBookings = null,
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, null)

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly without a booking - rejected status`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .withDecision(AssessmentDecision.REJECTED)
      .withReferralRejectionReason(
        ReferralRejectionReasonEntityFactory()
          .withName("Rejected reason")
          .produce(),
      )
      .produce()

    application.assessments = mutableListOf(assessment)

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = "Rejected reason",
      assessmentStatus = TemporaryAccommodationAssessmentStatus.rejected,
      bookingStatus = null,
      bookingProvisionalOfferSentDate = null,
      previousBookings = null,
      premises = null,
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.rejected,
        assessmentRejectionReason = "Rejected reason",
        latestBooking = null,
        previousBookings = null,
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, null)

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly with a booking`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .produce()

    application.assessments = mutableListOf(assessment)
    val premises = Cas3PremisesEntityFactory().produce()
    val booking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.arrived)
      .produce()

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = null,
      assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
      bookingStatus = Cas3BookingStatus.arrived,
      bookingProvisionalOfferSentDate = null,
      previousBookings = emptyList(),
      premises = Cas3ExternalLatestBookingPremisesDto(
        startDate = booking.arrivalDate,
        endDate = booking.departureDate,
        name = premises.name,
        addressLine1 = premises.addressLine1,
        addressLine2 = premises.addressLine2,
        town = premises.town,
        postcode = premises.postcode,
      ),
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        assessmentRejectionReason = null,
        latestBooking = Cas3ExternalLatestBookingDto(
          status = booking.status,
          premises = Cas3ExternalLatestBookingPremisesDto(
            startDate = booking.arrivalDate,
            endDate = booking.departureDate,
            name = premises.name,
            addressLine1 = premises.addressLine1,
            addressLine2 = premises.addressLine2,
            town = premises.town,
            postcode = premises.postcode,
          ),
          provisionalOfferSentDate = null,
          cancellation = null,
        ),
        previousBookings = emptyList(),
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, listOf(booking))

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly with a cancelled booking`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .produce()

    application.assessments = mutableListOf(assessment)
    val premises = Cas3PremisesEntityFactory().produce()
    val booking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.cancelled)
      .produce()

    val cancellation = Cas3CancellationEntityFactory()
      .withReason(
        CancellationReasonEntityFactory()
          .withName("Oops! I made a mistake")
          .produce(),
      )
      .withBooking(booking)
      .withDate(LocalDate.now())
      .produce()

    booking.cancellations.add(cancellation)

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = null,
      assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
      bookingStatus = Cas3BookingStatus.cancelled,
      bookingProvisionalOfferSentDate = null,
      previousBookings = emptyList(),
      premises = Cas3ExternalLatestBookingPremisesDto(
        startDate = booking.arrivalDate,
        endDate = booking.departureDate,
        name = premises.name,
        addressLine1 = premises.addressLine1,
        addressLine2 = premises.addressLine2,
        town = premises.town,
        postcode = premises.postcode,
      ),
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        assessmentRejectionReason = null,
        latestBooking = Cas3ExternalLatestBookingDto(
          status = booking.status,
          premises = Cas3ExternalLatestBookingPremisesDto(
            startDate = booking.arrivalDate,
            endDate = booking.departureDate,
            name = premises.name,
            addressLine1 = premises.addressLine1,
            addressLine2 = premises.addressLine2,
            town = premises.town,
            postcode = premises.postcode,
          ),
          provisionalOfferSentDate = null,
          cancellation = Cas3ExternalPreviousBookingCancellationDto(
            cancellationDate = booking.cancellations.first().date,
            cancellationReason = booking.cancellations.first().reason.name,
          ),
        ),
        previousBookings = emptyList(),
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, listOf(booking))

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly with a provisional booking`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .produce()

    application.assessments = mutableListOf(assessment)
    val premises = Cas3PremisesEntityFactory().produce()
    val booking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.provisional)
      .produce()

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = null,
      assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
      bookingStatus = Cas3BookingStatus.provisional,
      bookingProvisionalOfferSentDate = booking.createdAt.toLocalDate(),
      previousBookings = emptyList(),
      premises = Cas3ExternalLatestBookingPremisesDto(
        startDate = booking.arrivalDate,
        endDate = booking.departureDate,
        name = premises.name,
        addressLine1 = premises.addressLine1,
        addressLine2 = premises.addressLine2,
        town = premises.town,
        postcode = premises.postcode,
      ),
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        assessmentRejectionReason = null,
        latestBooking = Cas3ExternalLatestBookingDto(
          status = booking.status,
          premises = Cas3ExternalLatestBookingPremisesDto(
            startDate = booking.arrivalDate,
            endDate = booking.departureDate,
            name = premises.name,
            addressLine1 = premises.addressLine1,
            addressLine2 = premises.addressLine2,
            town = premises.town,
            postcode = premises.postcode,
          ),
          provisionalOfferSentDate = booking.createdAt.toLocalDate(),
          cancellation = null,
        ),
        previousBookings = emptyList(),
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, listOf(booking))

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly with a previous closed booking`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .produce()

    application.assessments = mutableListOf(assessment)
    val premises = Cas3PremisesEntityFactory().produce()
    val booking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.arrived)
      .withCreatedAt(OffsetDateTime.now().minusDays(1))
      .produce()

    val previousBooking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.closed)
      .withCreatedAt(OffsetDateTime.now().minusDays(2))
      .produce()

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = null,
      assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
      bookingStatus = Cas3BookingStatus.arrived,
      bookingProvisionalOfferSentDate = null,
      previousBookings = listOf(Cas3ExternalPreviousBookingDto(bookingStatus = Cas3BookingStatus.closed, cancellation = null)),
      premises = Cas3ExternalLatestBookingPremisesDto(
        startDate = booking.arrivalDate,
        endDate = booking.departureDate,
        name = premises.name,
        addressLine1 = premises.addressLine1,
        addressLine2 = premises.addressLine2,
        town = premises.town,
        postcode = premises.postcode,
      ),
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        assessmentRejectionReason = null,
        latestBooking = Cas3ExternalLatestBookingDto(
          status = booking.status,
          premises = Cas3ExternalLatestBookingPremisesDto(
            startDate = booking.arrivalDate,
            endDate = booking.departureDate,
            name = premises.name,
            addressLine1 = premises.addressLine1,
            addressLine2 = premises.addressLine2,
            town = premises.town,
            postcode = premises.postcode,
          ),
          provisionalOfferSentDate = null,
          cancellation = null,
        ),
        previousBookings = listOf(Cas3ExternalPreviousBookingDto(bookingStatus = Cas3BookingStatus.closed, cancellation = null)),
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, listOf(booking, previousBooking))

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformToCas3SuitableApplication transforms correctly with a previous closed booking and previous cancelled booking`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(OffsetDateTime.now())
      .withArrivalDate(null)
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val assessment = TemporaryAccommodationAssessmentEntityFactory()
      .withApplication(application)
      .produce()

    application.assessments = mutableListOf(assessment)
    val premises = Cas3PremisesEntityFactory().produce()
    val booking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.arrived)
      .withCreatedAt(OffsetDateTime.now().minusDays(1))
      .produce()

    val previousBooking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.closed)
      .withCreatedAt(OffsetDateTime.now().minusDays(2))
      .produce()

    val previousCancelledBooking = Cas3BookingEntityFactory()
      .withApplication(application)
      .withDefaults()
      .withPremises(premises)
      .withStatus(Cas3BookingStatus.cancelled)
      .withCreatedAt(OffsetDateTime.now().minusDays(4))
      .produce()

    val cancellation = Cas3CancellationEntityFactory()
      .withDefaults()
      .withBooking(previousCancelledBooking)
      .withDate(LocalDate.now().minusDays(3))
      .produce()

    previousCancelledBooking.cancellations = mutableListOf(cancellation)

    val expected = Cas3ExternalCurrentApplicationDto(
      id = application.id,
      createdAt = application.createdAt,
      applicationStatus = ApplicationStatus.submitted,
      applicationSubmittedDate = application.submittedAt!!.toLocalDate(),
      createdBy = Cas3StaffDto(
        application.createdByUser.name,
        application.createdByUser.deliusUsername,
        application.createdByUser.deliusStaffCode,
      ),
      applicationRejectedReason = null,
      assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
      bookingStatus = Cas3BookingStatus.arrived,
      bookingProvisionalOfferSentDate = null,
      previousBookings = listOf(
        Cas3ExternalPreviousBookingDto(bookingStatus = Cas3BookingStatus.closed, cancellation = null),
        Cas3ExternalPreviousBookingDto(
          bookingStatus = Cas3BookingStatus.cancelled,
          cancellation = Cas3ExternalPreviousBookingCancellationDto(
            cancellationDate = cancellation.date,
            cancellationReason = cancellation.reason.name,
          ),
        ),
      ),
      premises = Cas3ExternalLatestBookingPremisesDto(
        startDate = booking.arrivalDate,
        endDate = booking.departureDate,
        name = premises.name,
        addressLine1 = premises.addressLine1,
        addressLine2 = premises.addressLine2,
        town = premises.town,
        postcode = premises.postcode,
      ),
      uiUrl = uiUrl.replace("#applicationId", application.id.toString()),
      submittedApplication = Cas3ExternalSubmittedApplicationDto(
        submittedDate = application.submittedAt!!.toLocalDate(),
        submittedBy = Cas3StaffDto(
          application.createdByUser.name,
          application.createdByUser.deliusUsername,
          application.createdByUser.deliusStaffCode,
        ),
        assessmentStatus = TemporaryAccommodationAssessmentStatus.readyToPlace,
        assessmentRejectionReason = null,
        latestBooking = Cas3ExternalLatestBookingDto(
          status = booking.status,
          premises = Cas3ExternalLatestBookingPremisesDto(
            startDate = booking.arrivalDate,
            endDate = booking.departureDate,
            name = premises.name,
            addressLine1 = premises.addressLine1,
            addressLine2 = premises.addressLine2,
            town = premises.town,
            postcode = premises.postcode,
          ),
          provisionalOfferSentDate = null,
          cancellation = null,
        ),
        previousBookings = listOf(
          Cas3ExternalPreviousBookingDto(bookingStatus = Cas3BookingStatus.closed, cancellation = null),
          Cas3ExternalPreviousBookingDto(
            bookingStatus = Cas3BookingStatus.cancelled,
            cancellation = Cas3ExternalPreviousBookingCancellationDto(
              cancellationDate = cancellation.date,
              cancellationReason = cancellation.reason.name,
            ),
          ),
        ),
      ),
    )

    val result = cas3ApplicationsTransformer.transformToExternalCurrentApplicationDto(application, listOf(booking, previousBooking, previousCancelledBooking))

    assertThat(result).isEqualTo(expected)
  }

  @Test
  fun `transformJpaToApi transforms an in progress application correctly`() {
    val application = temporaryAccommodationApplicationEntityFactory
      .withSubmittedAt(null)
      .withArrivalDate(null)
      .withReferredBy("Probation")
      .withReferralContext("Duty to refer")
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.id).isEqualTo(application.id)
    assertThat(result.createdByUserId).isEqualTo(user.id)
    assertThat(result.status).isEqualTo(ApplicationStatus.inProgress)
    assertThat(result.risks).isNotNull
    assertThat(result.arrivalDate).isNull()
    assertThat(result.offenceId).isEqualTo(application.offenceId)
    assertThat(result.assessmentId).isNull()
    assertThat(result.referredBy).isEqualTo("Probation")
    assertThat(result.referralContext).isEqualTo("Duty to refer")
  }

  @Test
  fun `transformJpaToApi populates assessmentId`() {
    val application = temporaryAccommodationApplicationEntityFactory.withDefaults().produce()
    val assessment = TemporaryAccommodationAssessmentEntityFactory().withApplication(application).produce()
    application.assessments = mutableListOf(assessment)
    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.assessmentId).isEqualTo(assessment.id)
    assertThat(result.assessmentDecision).isEqualTo(AssessmentDecisionApi.accepted)
  }

  @Test
  fun `transformJpaToApi transforms a submitted application correctly`() {
    val application = submittedTemporaryAccommodationApplicationFactory
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()

    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.status).isEqualTo(ApplicationStatus.submitted)
    assertThat(result.arrivalDate).isEqualTo(application.arrivalDate!!.toInstant())
    assertThat(result.offenceId).isEqualTo(application.offenceId)
  }

  @Test
  fun `transformJpaToApi sets status as 'requested further information' when transforming a application with requested clarification notes`() {
    val application = submittedTemporaryAccommodationApplicationFactory
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()
    val assessment = assessmentFactory.withApplication(application).produce()

    application.assessments = mutableListOf(assessment)
    assessment.clarificationNotes = mutableListOf(
      completedClarificationNoteFactory
        .withAssessment(assessment)
        .produce(),
      awaitingClarificationNoteFactory
        .withAssessment(assessment)
        .produce(),
    )

    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.status).isEqualTo(ApplicationStatus.requestedFurtherInformation)
  }

  @Test
  fun `transformJpaToApi sets status as 'submitted' when transforming application with a completed clarification note`() {
    val application = submittedTemporaryAccommodationApplicationFactory
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()
    val assessment = assessmentFactory.withApplication(application).produce()

    assessment.clarificationNotes = mutableListOf(
      completedClarificationNoteFactory
        .withAssessment(assessment)
        .produce(),
    )

    application.assessments = mutableListOf(assessment)

    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.status).isEqualTo(ApplicationStatus.submitted)
  }

  @Test
  fun `transformJpaToApi uses the latest assessment`() {
    val application = submittedTemporaryAccommodationApplicationFactory
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()
    val oldAssessment = assessmentFactory.withApplication(application)
      .withCreatedAt(OffsetDateTime.parse("2022-09-01T12:34:56.789Z"))
      .produce()
    val latestAssessment = assessmentFactory.withApplication(application)
      .withCreatedAt(OffsetDateTime.now())
      .produce()

    oldAssessment.clarificationNotes = mutableListOf(
      awaitingClarificationNoteFactory
        .withAssessment(oldAssessment)
        .produce(),
    )

    latestAssessment.clarificationNotes = mutableListOf(
      completedClarificationNoteFactory
        .withAssessment(latestAssessment)
        .produce(),
    )

    application.assessments = mutableListOf(oldAssessment, latestAssessment)

    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.status).isEqualTo(ApplicationStatus.submitted)
  }

  @Test
  fun `transformJpaToApi uses the latest assessment when assessment decision is accepted`() {
    val application = submittedTemporaryAccommodationApplicationFactory
      .withYieldedProbationRegion {
        ProbationRegionEntityFactory()
          .withApArea(
            ApAreaEntityFactory()
              .produce(),
          )
          .produce()
      }
      .produce()
    val oldAssessment = assessmentFactory.withApplication(application)
      .withCreatedAt(OffsetDateTime.parse("2022-09-01T12:34:56.789Z"))
      .withDecision(AssessmentDecision.REJECTED)
      .produce()
    val latestAssessment = assessmentFactory.withApplication(application)
      .withDecision(AssessmentDecision.ACCEPTED)
      .withCreatedAt(OffsetDateTime.now())
      .produce()

    oldAssessment.clarificationNotes = mutableListOf(
      awaitingClarificationNoteFactory
        .withAssessment(oldAssessment)
        .produce(),
    )

    latestAssessment.clarificationNotes = mutableListOf(
      completedClarificationNoteFactory
        .withAssessment(latestAssessment)
        .produce(),
    )

    application.assessments = mutableListOf(oldAssessment, latestAssessment)

    val result = cas3ApplicationsTransformer.transformJpaToApi(application, mockk())

    assertThat(result.status).isEqualTo(ApplicationStatus.submitted)
    assertThat(result.assessmentDecision).isEqualTo(AssessmentDecisionApi.accepted)
  }

  @Test
  fun `transformJpaToApiSummary transforms an in progress application correctly`() {
    val application = object : TemporaryAccommodationApplicationSummary {
      override fun getRiskRatings() = jsonMapper.writeValueAsString(PersonRisksFactory().produce())
      override fun getId() = UUID.fromString("2f838a8c-dffc-48a3-9536-f0e95985e809")
      override fun getCrn() = randomStringMultiCaseWithNumbers(6)
      override fun getCreatedByUserId() = UUID.fromString("836a9460-b177-433a-a0d9-262509092c9f")
      override fun getCreatedAt() = Instant.now().randomDateTimeBefore(10)
      override fun getSubmittedAt() = null
      override fun getLatestAssessmentSubmittedAt() = null
      override fun getLatestAssessmentDecision() = null
      override fun getLatestAssessmentHasClarificationNotesWithoutResponse() = false
      override fun getHasBooking() = false
    }

    val result = cas3ApplicationsTransformer.transformDomainToCas3ApplicationSummary(
      application,
      mockk(),
    )

    assertThat(result.id).isEqualTo(application.getId())
    assertThat(result.createdByUserId).isEqualTo(application.getCreatedByUserId())
    assertThat(result.status).isEqualTo(ApplicationStatus.inProgress)
    assertThat(result.risks).isNotNull
  }

  @Test
  fun `transformJpaToApiSummary transforms a submitted application correctly`() {
    val application = object : TemporaryAccommodationApplicationSummary {
      override fun getRiskRatings() = jsonMapper.writeValueAsString(PersonRisksFactory().produce())
      override fun getId() = UUID.fromString("2f838a8c-dffc-48a3-9536-f0e95985e809")
      override fun getCrn() = randomStringMultiCaseWithNumbers(6)
      override fun getCreatedByUserId() = UUID.fromString("836a9460-b177-433a-a0d9-262509092c9f")
      override fun getCreatedAt() = Instant.now().randomDateTimeBefore(30)
      override fun getSubmittedAt() = Instant.now().randomDateTimeBefore(3)
      override fun getLatestAssessmentSubmittedAt() = null
      override fun getLatestAssessmentDecision() = null
      override fun getLatestAssessmentHasClarificationNotesWithoutResponse() = false
      override fun getHasBooking() = false
    }

    val result = cas3ApplicationsTransformer.transformDomainToCas3ApplicationSummary(
      application,
      mockk(),
    )

    assertThat(result.id).isEqualTo(application.getId())
    assertThat(result.createdByUserId).isEqualTo(application.getCreatedByUserId())
    assertThat(result.status).isEqualTo(ApplicationStatus.submitted)
    assertThat(result.risks).isNotNull
  }

  @Test
  fun `transformJpaToApiSummary transforms application with rejected assessment correctly`() {
    val application = object : TemporaryAccommodationApplicationSummary {
      override fun getRiskRatings() = jsonMapper.writeValueAsString(PersonRisksFactory().produce())
      override fun getId() = UUID.fromString("2f838a8c-dffc-48a3-9536-f0e95985e809")
      override fun getCrn() = randomStringMultiCaseWithNumbers(6)
      override fun getCreatedByUserId() = UUID.fromString("836a9460-b177-433a-a0d9-262509092c9f")
      override fun getCreatedAt() = Instant.parse("2025-04-19T13:25:00+01:00")
      override fun getSubmittedAt() = Instant.parse("2025-04-19T13:25:30+01:00")
      override fun getLatestAssessmentSubmittedAt() = Instant.parse("2025-04-23T09:01:31+05:00")
      override fun getLatestAssessmentDecision() = AssessmentDecision.REJECTED
      override fun getLatestAssessmentHasClarificationNotesWithoutResponse() = false
      override fun getHasBooking() = false
    }

    val result = cas3ApplicationsTransformer.transformDomainToCas3ApplicationSummary(
      application,
      mockk(),
    )

    assertThat(result.id).isEqualTo(application.getId())
    assertThat(result.createdByUserId).isEqualTo(application.getCreatedByUserId())
    assertThat(result.status).isEqualTo(ApplicationStatus.rejected)
    assertThat(result.risks).isNotNull
  }
}
