package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.transformer

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ReleaseTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacementStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.RequestForPlacementType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SentenceTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SituationOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1SpaceBookingShortSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ReleaseType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1SpaceBookingEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1SpaceBookingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationWithdrawalReason
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1WithdrawableService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PlacementApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PlacementRequestEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.cas1.Cas1StaffDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.RequestForPlacementTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.Cas1AssessmentTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.Cas1SpaceBookingTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomOf
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

class RequestForPlacementTransformerTest {
  private val jsonMapper = mockk<JsonMapper>()
  private val cas1AssessmentTransformer = mockk<Cas1AssessmentTransformer>()
  private val cas1WithdrawableService = mockk<Cas1WithdrawableService>()
  private val cas1SpaceBookingRepository = mockk<Cas1SpaceBookingRepository>()
  private val cas1SpaceBookingTransformer = mockk<Cas1SpaceBookingTransformer>()
  private val requestForPlacementTransformer = RequestForPlacementTransformer(
    jsonMapper,
    cas1AssessmentTransformer,
    cas1WithdrawableService,
    cas1SpaceBookingRepository,
    cas1SpaceBookingTransformer,
  )

  @BeforeEach
  fun setupObjectMapperMock() {
    every { jsonMapper.readTree(any<String>()) } returns mockk()
  }

  companion object {
    private val user = UserEntityFactory()
      .withDefaults()
      .produce()
  }

  @Nested
  inner class TransformPlacementApplicationEntityToApi {
    @Test
    fun `Transforms the placement application correctly`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .withSubmittedAt(OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS))
        .withDecisionMadeAt(OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS))
        .withWithdrawalReason(randomOf(PlacementApplicationWithdrawalReason.entries))
        .withExpectedArrival(LocalDate.of(2012, 9, 9))
        .withExpectedArrivalFlexible(false)
        .withRequestedDuration(47)
        .withRequestedDuration(48)
        .withDecision(PlacementApplicationDecision.ACCEPTED)
        .withAuthorisedDuration(49)
        .withSentenceType(SentenceTypeOption.bailPlacement.name)
        .withReleaseType(Cas1ReleaseType.licence)
        .withSituation(SituationOption.bailSentence.name)
        .produce()
      every { cas1AssessmentTransformer.transformToStaffDto(placementApplication.createdByUser) } returns Cas1StaffDtoFactory()
        .withName(placementApplication.createdByUser.name)
        .withUsername(placementApplication.createdByUser.deliusUsername)
        .withStaffCode(placementApplication.createdByUser.deliusStaffCode)
        .produce()
      every { cas1WithdrawableService.isDirectlyWithdrawable(placementApplication, user) } returns true

      val result = requestForPlacementTransformer.transformPlacementApplicationEntityToApi(placementApplication, user)

      assertThat(result.id).isEqualTo(placementApplication.id)
      assertThat(result.createdByUserId).isEqualTo(placementApplication.createdByUser.id)
      assertThat(result.createdAt).isEqualTo(placementApplication.createdAt.toInstant())
      assertThat(result.isWithdrawn).isEqualTo(placementApplication.isWithdrawn)
      assertThat(result.canBeDirectlyWithdrawn).isTrue
      assertThat(result.type).isEqualTo(RequestForPlacementType.manual)
      assertThat(result.submittedAt).isEqualTo(placementApplication.submittedAt?.toInstant())
      assertThat(result.requestReviewedAt).isEqualTo(placementApplication.decisionMadeAt?.toInstant())
      assertThat(result.document).isNotNull
      assertThat(result.withdrawalReason).isEqualTo(placementApplication.withdrawalReason?.apiValue)
      assertThat(result.sentenceType).isEqualTo(SentenceTypeOption.bailPlacement)
      assertThat(result.releaseType).isEqualTo(ReleaseTypeOption.licence)
      assertThat(result.situation).isEqualTo(SituationOption.bailSentence)
      assertThat(result.requestedPlacementPeriod.arrival).isEqualTo(LocalDate.of(2012, 9, 9))
      assertThat(result.requestedPlacementPeriod.arrivalFlexible).isFalse
      assertThat(result.requestedPlacementPeriod.duration).isEqualTo(48)
      assertThat(result.authorisedPlacementPeriod!!.arrival).isEqualTo(LocalDate.of(2012, 9, 9))
      assertThat(result.authorisedPlacementPeriod.arrivalFlexible).isFalse
      assertThat(result.authorisedPlacementPeriod.duration).isEqualTo(49)
      assertThat(result.decision).isEqualTo(PlacementApplicationDecision.ACCEPTED)
      assertThat(result.submittedBy?.name).isEqualTo(placementApplication.createdByUser.name)
      assertThat(result.placements).isEmpty()

      assertThat(result.status).isEqualTo(RequestForPlacementStatus.awaitingMatch)
      assertThat(result.statusSetDate).isEqualTo(placementApplication.decisionMadeAt!!.toLocalDate())
      assertThat(result.statusSetDateTime).isEqualTo(placementApplication.decisionMadeAt!!.toLocalDateTime())

      verify(exactly = 1) { jsonMapper.readTree(placementApplication.document) }
      verify(exactly = 0) { cas1SpaceBookingRepository.findByPlacementRequestId(any()) }
    }

    @Test
    fun `Populates placements from the linked placement request bookings`() {
      val placementRequest = PlacementRequestEntityFactory().withDefaults().produce()
      val placementApplication = PlacementApplicationEntityFactory()
        .withSubmittedDefaults()
        .withPlacementRequest(placementRequest)
        .produce()
      val spaceBookings = List(2) { mockk<Cas1SpaceBookingEntity>() }
      val summaries = List(2) { mockk<Cas1SpaceBookingShortSummary>() }

      every { cas1AssessmentTransformer.transformToStaffDto(placementApplication.createdByUser) } returns Cas1StaffDtoFactory().produce()
      every { cas1SpaceBookingRepository.findByPlacementRequestId(placementRequest.id) } returns spaceBookings
      spaceBookings.zip(summaries).forEach { (booking, summary) ->
        every { cas1SpaceBookingTransformer.transformToCas1SpaceBookingShortSummary(booking) } returns summary
      }

      val result = requestForPlacementTransformer.transformPlacementApplicationEntityToApi(placementApplication, null)

      assertThat(result.placements).containsExactlyElementsOf(summaries)
      verify(exactly = 1) { cas1SpaceBookingRepository.findByPlacementRequestId(placementRequest.id) }
      spaceBookings.forEach { booking ->
        verify(exactly = 1) { cas1SpaceBookingTransformer.transformToCas1SpaceBookingShortSummary(booking) }
      }
    }

    @Test
    fun `Derives the correct type for an automatic placement application`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .withSubmittedAt(OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS))
        .withExpectedArrival(LocalDate.of(2012, 9, 9))
        .withRequestedDuration(47)
        .withAutomatic(true)
        .produce()
      every { cas1AssessmentTransformer.transformToStaffDto(placementApplication.createdByUser) } returns Cas1StaffDtoFactory()
        .withName(placementApplication.createdByUser.name)
        .withUsername(placementApplication.createdByUser.deliusUsername)
        .withStaffCode(placementApplication.createdByUser.deliusStaffCode)
        .produce()
      every { cas1WithdrawableService.isDirectlyWithdrawable(placementApplication, user) } returns true

      val result = requestForPlacementTransformer.transformPlacementApplicationEntityToApi(placementApplication, user)

      assertThat(result.type).isEqualTo(RequestForPlacementType.automatic)
    }

    @ParameterizedTest
    @CsvSource("true", "false")
    fun `canBeDirectlyWithdrawn is determined for the provided user`(canBeDirectlyWithdrawn: Boolean) {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .withSubmittedAt(OffsetDateTime.now())
        .withExpectedArrival(LocalDate.now())
        .withRequestedDuration(5)
        .withRequestedDuration(6)
        .withAuthorisedDuration(7)
        .withAutomatic(false)
        .produce()

      every { cas1AssessmentTransformer.transformToStaffDto(placementApplication.createdByUser) } returns Cas1StaffDtoFactory()
        .withName(placementApplication.createdByUser.name)
        .withUsername(placementApplication.createdByUser.deliusUsername)
        .withStaffCode(placementApplication.createdByUser.deliusStaffCode)
        .produce()

      every { cas1WithdrawableService.isDirectlyWithdrawable(placementApplication, user) } returns canBeDirectlyWithdrawn

      val result = requestForPlacementTransformer.transformPlacementApplicationEntityToApi(placementApplication, user)

      assertThat(result.canBeDirectlyWithdrawn).isEqualTo(canBeDirectlyWithdrawn)
    }

    @Test
    fun `canBeDirectlyWithdrawn is false when no user is provided`() {
      val application = ApprovedPremisesApplicationEntityFactory()
        .withCreatedByUser(user)
        .produce()

      val placementApplication = PlacementApplicationEntityFactory()
        .withDefaults()
        .withApplication(application)
        .withSubmittedAt(OffsetDateTime.now())
        .withExpectedArrival(LocalDate.now())
        .withRequestedDuration(5)
        .produce()

      every { cas1AssessmentTransformer.transformToStaffDto(placementApplication.createdByUser) } returns Cas1StaffDtoFactory().produce()

      val result = requestForPlacementTransformer.transformPlacementApplicationEntityToApi(placementApplication, null)

      assertThat(result.canBeDirectlyWithdrawn).isFalse
      verify(exactly = 0) { cas1WithdrawableService.isDirectlyWithdrawable(any<PlacementApplicationEntity>(), any()) }
    }
  }
}
