package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.integration.external

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.test.web.reactive.server.expectBody
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalCaseSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1SpaceBookingStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.SAS_ROLE
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas1SpaceBooking
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAPlacementApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAPlacementRequest
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnApprovedPremises
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnAssessmentForApprovedPremises
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesApplicationStatus
import java.time.LocalDate
import java.time.OffsetDateTime
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentDecision as AssessmentDecisionJpa

class Cas1ExternalApplicationsTest : IntegrationTestBase() {
  private val crn = "ABC1234"

  private val clientCredentialsJwt: String
    get() = jwtAuthHelper.createValidClientCredentialsJwt(role = SAS_ROLE)

  @Nested
  inner class CaseSummaryApplication {

    @Test
    fun `Get case summary returns application and assessment when there are no requests for placement`() {
      val (user, _) = givenAUser()
      val (_, application) = givenAnAssessmentForApprovedPremises(
        allocatedToUser = null,
        createdByUser = user,
        decision = AssessmentDecisionJpa.REJECTED,
      )
      application.status = ApprovedPremisesApplicationStatus.REJECTED
      approvedPremisesApplicationRepository.save(application)

      val summary = webTestClient.get()
        .uri("/cas1/external/cases/${application.crn}/summary")
        .header("Authorization", "Bearer $clientCredentialsJwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody<Cas1ExternalCaseSummaryDto>()
        .returnResult()
        .responseBody!!

      val response = summary.applications.single()

      assertThat(response.id).isEqualTo(application.id)
      assertThat(response.uiUrl).isEqualTo("http://frontend/applications/${application.id}")
      assertThat(response.status).isEqualTo(ApprovedPremisesApplicationStatus.REJECTED)
      assertThat(response.createdBy.username).isEqualTo(user.deliusUsername)
      val submitted = response.submittedApplication!!
      assertThat(submitted.assessment!!.decision).isEqualTo(AssessmentDecision.rejected)
      assertThat(summary.requestForPlacements).isEmpty()
      assertThat(summary.residence).isNull()
    }
  }

  @Nested
  inner class CaseSummaryResidence {

    @Test
    fun `Get case summary returns current arrived space booking`() {
      val (user, _) = givenAUser()
      val (_, application) = givenAnAssessmentForApprovedPremises(
        allocatedToUser = null,
        createdByUser = user,
        crn = crn,
      )
      givenACas1SpaceBooking(
        crn = crn,
        application = application,
        actualArrivalDate = LocalDate.of(2026, 6, 1),
        actualDepartureDate = LocalDate.of(2026, 7, 1),
      )

      givenACas1SpaceBooking(
        crn = crn,
        application = application,
        actualArrivalDate = LocalDate.of(2027, 1, 1),
        actualDepartureDate = null,
      )

      val result = webTestClient.get()
        .uri("/cas1/external/cases/$crn/summary")
        .header("Authorization", "Bearer $clientCredentialsJwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody<Cas1ExternalCaseSummaryDto>()
        .returnResult()
        .responseBody!!

      assertThat(result.residence!!.actualArrivalDate).isEqualTo(LocalDate.of(2027, 1, 1))
    }
  }

  @Nested
  inner class GetCaseSummary {

    @Test
    fun `Get case summary without JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/external/cases/$crn/summary")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Get case summary without correct JWT authority returns 403`() {
      val (_, jwt) = givenAUser()

      webTestClient.get()
        .uri("/cas1/external/cases/$crn/summary")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `Get case summary when no current application or current residence exists returns 204`() {
      webTestClient.get()
        .uri("/cas1/external/cases/$crn/summary")
        .header("Authorization", "Bearer $clientCredentialsJwt")
        .exchange()
        .expectStatus()
        .isNoContent
    }

    @Test
    fun `Get case summary returns outcomes from both applications for a CRN`() {
      val (user, _) = givenAUser()
      val (_, currentApplication) = givenAnAssessmentForApprovedPremises(
        allocatedToUser = null,
        createdByUser = user,
        crn = crn,
        decision = AssessmentDecisionJpa.ACCEPTED,
      )
      currentApplication.status = ApprovedPremisesApplicationStatus.PLACEMENT_ALLOCATED
      approvedPremisesApplicationRepository.save(currentApplication)

      val (_, otherApplication) = givenAnAssessmentForApprovedPremises(
        allocatedToUser = null,
        createdByUser = user,
        crn = crn,
        decision = AssessmentDecisionJpa.ACCEPTED,
      )
      val premises = givenAnApprovedPremises(supportsSpaceBookings = true)
      val today = LocalDate.now(clock)

      val currentPlacementApplication = givenAPlacementApplication(
        createdByUser = user,
        application = currentApplication,
        submittedAt = OffsetDateTime.now(clock),
        expectedArrival = today.plusDays(10),
        requestedDuration = 14,
      )
      val (currentRequest, _) = givenAPlacementRequest(
        createdByUser = user,
        application = currentApplication,
        placementApplication = currentPlacementApplication,
      )
      val currentBooking = givenACas1SpaceBooking(
        crn = crn,
        premises = premises,
        application = currentApplication,
        placementRequest = currentRequest,
        expectedArrivalDate = today.plusDays(11),
        expectedDepartureDate = today.plusDays(25),
      )

      val otherPlacementApplication = givenAPlacementApplication(
        createdByUser = user,
        application = otherApplication,
        submittedAt = OffsetDateTime.now(clock),
        expectedArrival = today.plusDays(30),
        requestedDuration = 21,
      )
      val (otherRequest, _) = givenAPlacementRequest(
        createdByUser = user,
        application = otherApplication,
        placementApplication = otherPlacementApplication,
      )
      val otherBooking = givenACas1SpaceBooking(
        crn = crn,
        premises = premises,
        application = otherApplication,
        placementRequest = otherRequest,
        expectedArrivalDate = today.plusDays(31),
        expectedDepartureDate = today.plusDays(52),
      )

      val summary = webTestClient.get()
        .uri("/cas1/external/cases/$crn/summary")
        .header("Authorization", "Bearer $clientCredentialsJwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody<Cas1ExternalCaseSummaryDto>()
        .returnResult()
        .responseBody!!

      assertThat(summary.applications.map { it.id }).containsExactlyInAnyOrder(currentApplication.id, otherApplication.id)
      assertThat(summary.requestForPlacements).hasSize(2)
      val currentOutcome = summary.requestForPlacements.single { it.applicationId == currentApplication.id }
      assertThat(currentOutcome.requestForPlacement.expectedArrivalDate).isEqualTo(today.plusDays(10))
      assertThat(currentOutcome.placement!!.expectedArrivalDate).isEqualTo(currentBooking.expectedArrivalDate)

      val otherOutcome = summary.requestForPlacements.single { it.applicationId == otherApplication.id }
      assertThat(otherOutcome.requestForPlacement.expectedArrivalDate).isEqualTo(today.plusDays(30))
      assertThat(otherOutcome.placement!!.expectedArrivalDate).isEqualTo(otherBooking.expectedArrivalDate)
      assertThat(otherOutcome.placement.expectedArrivalDate).isAfter(currentOutcome.placement.expectedArrivalDate)
    }

    @Test
    fun `Get case summary returns current application and current arrived space booking`() {
      val (user, _) = givenAUser()
      val (_, application) = givenAnAssessmentForApprovedPremises(
        allocatedToUser = null,
        createdByUser = user,
        decision = AssessmentDecisionJpa.ACCEPTED,
      )
      application.status = ApprovedPremisesApplicationStatus.PLACEMENT_ALLOCATED
      approvedPremisesApplicationRepository.save(application)

      val premises = givenAnApprovedPremises(supportsSpaceBookings = true)
      val today = LocalDate.now()

      // past
      val pastPlacementApplication = givenAPlacementApplication(
        createdByUser = user,
        application = application,
        submittedAt = OffsetDateTime.now(),
        expectedArrival = today.minusDays(100),
        requestedDuration = 7,
        automatic = true,
      )
      givenAPlacementRequest(
        createdByUser = user,
        application = application,
        placementApplication = pastPlacementApplication,
        expectedArrival = today.minusDays(100),
        duration = 7,
      )

      // past, arrived
      val placementApplicationWithBookings = givenAPlacementApplication(
        createdByUser = user,
        application = application,
        submittedAt = OffsetDateTime.now(),
        decision = PlacementApplicationDecision.ACCEPTED,
        expectedArrival = today.minusDays(70),
        requestedDuration = 14,
      )
      val (requestWithBookings, _) = givenAPlacementRequest(
        createdByUser = user,
        application = application,
        placementApplication = placementApplicationWithBookings,
        expectedArrival = today.minusDays(65),
        duration = 14,
      )
      val pastBooking = givenACas1SpaceBooking(
        crn = application.crn,
        premises = premises,
        application = application,
        placementRequest = requestWithBookings,
        expectedArrivalDate = today.minusDays(60),
        expectedDepartureDate = today.minusDays(46),
        actualArrivalDate = today.minusDays(59),
        actualDepartureDate = null,
      )

      // future
      givenAPlacementApplication(
        createdByUser = user,
        application = application,
        submittedAt = OffsetDateTime.now(),
        expectedArrival = today.plusDays(90),
        requestedDuration = 10,
      )

      // upcoming
      val futureBooking = givenACas1SpaceBooking(
        crn = application.crn,
        premises = premises,
        application = application,
        placementRequest = requestWithBookings,
        expectedArrivalDate = today.plusDays(30),
        expectedDepartureDate = today.plusDays(44),
      )

      val (_, newerApplication) = givenAnAssessmentForApprovedPremises(
        allocatedToUser = null,
        createdByUser = user,
        crn = application.crn,
        decision = AssessmentDecisionJpa.ACCEPTED,
      )
      val newerPlacementApplication = givenAPlacementApplication(
        createdByUser = user,
        application = newerApplication,
        submittedAt = OffsetDateTime.now(),
        expectedArrival = today.plusDays(10),
        requestedDuration = 14,
      )
      val (newerRequest, _) = givenAPlacementRequest(
        createdByUser = user,
        application = newerApplication,
        placementApplication = newerPlacementApplication,
        expectedArrival = today.plusDays(10),
        duration = 14,
      )
      val newerBooking = givenACas1SpaceBooking(
        crn = newerApplication.crn,
        premises = premises,
        application = newerApplication,
        placementRequest = newerRequest,
        expectedArrivalDate = today.plusDays(12),
        expectedDepartureDate = today.plusDays(26),
      )

      val result = webTestClient.get()
        .uri("/cas1/external/cases/${application.crn}/summary")
        .header("Authorization", "Bearer $clientCredentialsJwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody<Cas1ExternalCaseSummaryDto>()
        .returnResult()
        .responseBody!!

      assertThat(result.applications.map { it.id }).containsExactlyInAnyOrder(application.id, newerApplication.id)

      val applicationOutcomes = result.requestForPlacements.filter { it.applicationId == application.id }
      val newerApplicationOutcomes = result.requestForPlacements.filter { it.applicationId == newerApplication.id }
      assertThat(applicationOutcomes).hasSize(4)
      assertThat(newerApplicationOutcomes).hasSize(1)
      assertThat(applicationOutcomes.filter { it.placement == null }).hasSize(2)

      val upcoming = applicationOutcomes.single { it.placement?.status == Cas1SpaceBookingStatus.UPCOMING }
      assertThat(upcoming.placement!!.expectedArrivalDate).isEqualTo(futureBooking.expectedArrivalDate)
      assertThat(upcoming.requestForPlacement.expectedArrivalDate).isEqualTo(today.minusDays(70))
      assertThat(upcoming.requestForPlacement.durationDays).isEqualTo(14)

      val arrived = applicationOutcomes.single { it.placement?.status == Cas1SpaceBookingStatus.ARRIVED }
      assertThat(arrived.placement!!.expectedArrivalDate).isEqualTo(pastBooking.expectedArrivalDate)
      assertThat(arrived.placement.actualArrivalDate).isEqualTo(pastBooking.actualArrivalDate)
      assertThat(arrived.placement.premises.addressLine1).isEqualTo(premises.addressLine1)
      assertThat(arrived.requestForPlacement.expectedArrivalDate).isEqualTo(today.minusDays(70))

      val newerUpcoming = newerApplicationOutcomes.single()
      assertThat(newerUpcoming.placement!!.expectedArrivalDate).isEqualTo(newerBooking.expectedArrivalDate)
      assertThat(newerUpcoming.placement.expectedArrivalDate).isBefore(upcoming.placement.expectedArrivalDate)

      assertThat(result.residence!!.actualArrivalDate).isEqualTo(today.minusDays(59))
    }
  }
}
