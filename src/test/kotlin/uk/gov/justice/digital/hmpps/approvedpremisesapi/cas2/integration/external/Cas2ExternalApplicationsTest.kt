package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.external

import com.fasterxml.jackson.module.kotlin.readValue
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.EventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.external.Cas2ArrivalEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.external.Cas2ArrivalEventDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.givens.givenASubmittedCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.givens.givenAnUnsubmittedCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ArrivalDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ExternalApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ExternalCaseSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ExternalSubmittedApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2MarkedAsArrived
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2StaffDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2UserTypeDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas2v2PomUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenASarClientCredentialsApiCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenASingleAccommodationServiceClientCredentialsApiCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.bodyAsObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID

class Cas2ExternalApplicationsTest : IntegrationTestBase() {
  private val crn = "ABC1234"

  @Nested
  inner class GetCurrentApplication {
    @Test
    fun `Get case summary without JWT returns 401`() {
      webTestClient.get()
        .uri("/cas2/external/cases/$crn/summary")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Get case summary without correct JWT authority returns 403`() {
      givenACas2v2PomUser { _, jwt ->
        webTestClient.get()
          .uri("/cas2/external/cases/$crn/summary")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isForbidden
      }
    }

    @Test
    fun `Get case summary returns no content if no cas2 applications exist`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        webTestClient.get()
          .uri("/cas2/external/cases/$crn/summary")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isNoContent
      }
    }

    @Test
    fun `Get case summary returns all applications including archived`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        val today = LocalDate.now()
        val latestTime = today.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS)
        val oldestTime = latestTime.minusDays(2)
        val submittedTime = OffsetDateTime.parse("2023-01-01T00:00:00Z").truncatedTo(ChronoUnit.MICROS)

        val archivedApplication = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = latestTime,
          latestStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL,
          latestStatusSet = OffsetDateTime.now().minusDays(33),
        )

        val activeApplication = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = oldestTime,
          latestStatus = Cas2AssessmentStatus.MORE_INFO_REQUESTED,
        )

        val arrivalDateTime = Instant.parse("2025-12-04T12:53:10Z")
        val arrivedByUsername = "testuser"
        listOf(arrivalDateTime, arrivalDateTime.minusSeconds(60)).forEach { timestamp ->
          val event = Cas2ArrivalEvent(
            id = UUID.randomUUID(),
            timestamp = timestamp,
            eventType = EventType.arrived,
            eventDetails = Cas2ArrivalEventDetails(
              markedAsArrivedDateTime = timestamp,
              arrivedByUsername = arrivedByUsername,
            ),
          )

          domainEventFactory.produceAndPersist {
            withApplicationId(archivedApplication.id)
            withCrn(crn)
            withType(DomainEventType.CAS2_PERSON_ARRIVED)
            withOccurredAt(timestamp.atOffset(ZoneOffset.UTC))
            withData(jsonMapper.writeValueAsString(event))
          }
        }

        val response = webTestClient.get()
          .uri("/cas2/external/cases/$crn/summary")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<Cas2ExternalCaseSummaryDto>()

        assertThat(response.applications.map { it.id }).containsExactly(archivedApplication.id, activeApplication.id)
        assertThat(response.applications.map { it.archived }).containsExactly(true, false)
        assertThat(response.applications.map { it.submittedApplication?.markedAsArrived })
          .containsExactly(Cas2MarkedAsArrived(dateTime = arrivalDateTime, arrivedByUsername = arrivedByUsername), null)
      }
    }

    @Test
    fun `Get current application without JWT returns 401`() {
      webTestClient.get()
        .uri("/cas2/external/cases/$crn/applications/current")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Get current application without correct JWT authority returns 403`() {
      givenACas2v2PomUser { _, jwt ->
        webTestClient.get()
          .uri("/cas2/external/cases/$crn/applications/current")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isForbidden
      }
    }

    @ParameterizedTest
    @MethodSource("uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.external.Cas2ExternalApplicationsTest#isrCohorts")
    fun `Get current application returns ok when status is AWAITING_ARRIVAL but not marked as arrived`(cohort: Cas2Cohort) {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        val today = LocalDate.now()
        val createAt = today.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS)

        val application = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = OffsetDateTime.parse("2023-01-01T00:00:00Z").truncatedTo(ChronoUnit.MICROS),
          cohort = cohort,
          createdAt = createAt,
          latestStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL,
        )

        val currentApplication = Cas2ExternalApplicationDto(
          uiUrl = "http://localhost:3000/applications/${application.id}/overview",
          id = application.id,
          submittedApplication = Cas2ExternalSubmittedApplicationDto(
            latestAssessmentStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL.apiName,
            submittedAt = application.submittedAt!!,
            offerDeclinedReason = null,
            cancelledReason = null,
            markedAsArrived = null,
          ),
          createdAt = application.createdAt,
          cohort = application.cohort?.apiType,
          createdBy = Cas2StaffDto(
            username = application.createdByUser.username,
            deliusStaffCode = application.createdByUser.deliusStaffCode,
            name = application.createdByUser.name,
            nomisStaffId = application.createdByUser.nomisStaffId,
            userType = Cas2UserTypeDto.valueOf(application.createdByUser.userType.name),
          ),
        )

        val response = webTestClient.get()
          .uri("/cas2/external/cases/${application.crn}/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<Cas2ExternalApplicationDto>()

        assertThat(response).isEqualTo(currentApplication)
      }
    }

    @Test
    fun `Get current application returns ok when status is AWAITING_ARRIVAL and is marked as arrived`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        val today = LocalDate.now()
        val createAt = today.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS)

        val application = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = OffsetDateTime.parse("2023-01-01T00:00:00Z").truncatedTo(ChronoUnit.MICROS),
          cohort = Cas2Cohort.HCRD,
          createdAt = createAt,
          latestStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL,
        )

        val cas2ArrivalEvent = Cas2ArrivalEvent(
          id = UUID.fromString("5c8b0804-229d-4f66-bd90-6d7262246d4d"),
          timestamp = Instant.now(),
          eventType = EventType.arrived,
          eventDetails = Cas2ArrivalEventDetails(
            markedAsArrivedDateTime = Instant.parse("2025-12-04T12:53:10Z"),
            arrivedByUsername = "testuser",
          ),
        )

        domainEventFactory.produceAndPersist {
          withApplicationId(application.id)
          withCrn(crn)
          withType(DomainEventType.CAS2_PERSON_ARRIVED)
          withData(jsonMapper.writeValueAsString(cas2ArrivalEvent))
        }

        val currentApplication = Cas2ExternalApplicationDto(
          uiUrl = "http://localhost:3000/applications/${application.id}/overview",
          id = application.id,
          submittedApplication = Cas2ExternalSubmittedApplicationDto(
            latestAssessmentStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL.apiName,
            submittedAt = application.submittedAt!!,
            offerDeclinedReason = null,
            cancelledReason = null,
            markedAsArrived = Cas2MarkedAsArrived(
              dateTime = Instant.parse("2025-12-04T12:53:10Z"),
              arrivedByUsername = "testuser",
            ),
          ),
          createdAt = application.createdAt,
          cohort = application.cohort?.apiType,
          createdBy = Cas2StaffDto(
            username = application.createdByUser.username,
            deliusStaffCode = application.createdByUser.deliusStaffCode,
            name = application.createdByUser.name,
            nomisStaffId = application.createdByUser.nomisStaffId,
            userType = Cas2UserTypeDto.valueOf(application.createdByUser.userType.name),
          ),
        )

        val response = webTestClient.get()
          .uri("/cas2/external/cases/${application.crn}/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<Cas2ExternalApplicationDto>()

        assertThat(response).isEqualTo(currentApplication)
      }
    }

    @Test
    fun `Get current application returns latest application`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        val today = LocalDate.now()
        val latestTime = today.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS)
        val oldestTime = latestTime.minusDays(2)
        val submittedTime = OffsetDateTime.parse("2023-01-01T00:00:00Z").truncatedTo(ChronoUnit.MICROS)

        val latestApplication = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = latestTime,
          latestStatus = Cas2AssessmentStatus.MORE_INFO_REQUESTED,
        )

        givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = oldestTime,
        )

        val currentApplication = Cas2ExternalApplicationDto(
          uiUrl = "http://localhost:3000/applications/${latestApplication.id}/overview",
          id = latestApplication.id,
          submittedApplication = Cas2ExternalSubmittedApplicationDto(
            latestAssessmentStatus = Cas2AssessmentStatus.MORE_INFO_REQUESTED.apiName,
            submittedAt = latestApplication.submittedAt!!,
            offerDeclinedReason = null,
            cancelledReason = null,
            markedAsArrived = null,
          ),
          createdAt = latestApplication.createdAt,
          cohort = latestApplication.cohort?.apiType,
          createdBy = Cas2StaffDto(
            username = latestApplication.createdByUser.username,
            deliusStaffCode = latestApplication.createdByUser.deliusStaffCode,
            name = latestApplication.createdByUser.name,
            nomisStaffId = latestApplication.createdByUser.nomisStaffId,
            userType = Cas2UserTypeDto.valueOf(latestApplication.createdByUser.userType.name),
          ),
        )

        val response = webTestClient.get()
          .uri("/cas2/external/cases/${latestApplication.crn}/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<Cas2ExternalApplicationDto>()
        assertThat(response).isEqualTo(currentApplication)
      }
    }

    @Test
    fun `Get current application excludes applications that have had a status of AWAITING_ARRIVAL for more than 32 days`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        val today = LocalDate.now()
        val latestTime = today.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS)
        val oldestTime = latestTime.minusDays(2)
        val submittedTime = OffsetDateTime.parse("2023-01-01T00:00:00Z").truncatedTo(ChronoUnit.MICROS)

        val olderApplicationLaterStatusUpdate = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = oldestTime,
          latestStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL,
          latestStatusSet = OffsetDateTime.now().minusDays(32),
        )

        givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = latestTime,
          latestStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL,
          latestStatusSet = OffsetDateTime.now().minusDays(33),
        )

        val currentApplication = Cas2ExternalApplicationDto(
          uiUrl = "http://localhost:3000/applications/${olderApplicationLaterStatusUpdate.id}/overview",
          id = olderApplicationLaterStatusUpdate.id,
          submittedApplication = Cas2ExternalSubmittedApplicationDto(
            latestAssessmentStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL.apiName,
            submittedAt = olderApplicationLaterStatusUpdate.submittedAt!!,
            offerDeclinedReason = null,
            cancelledReason = null,
            markedAsArrived = null,
          ),
          createdAt = olderApplicationLaterStatusUpdate.createdAt,
          cohort = olderApplicationLaterStatusUpdate.cohort?.apiType,
          createdBy = Cas2StaffDto(
            username = olderApplicationLaterStatusUpdate.createdByUser.username,
            deliusStaffCode = olderApplicationLaterStatusUpdate.createdByUser.deliusStaffCode,
            name = olderApplicationLaterStatusUpdate.createdByUser.name,
            nomisStaffId = olderApplicationLaterStatusUpdate.createdByUser.nomisStaffId,
            userType = Cas2UserTypeDto.valueOf(olderApplicationLaterStatusUpdate.createdByUser.userType.name),
          ),
        )

        val response = webTestClient.get()
          .uri("/cas2/external/cases/$crn/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<Cas2ExternalApplicationDto>()
        assertThat(response).isEqualTo(currentApplication)
      }
    }

    @Test
    fun `Get current application returns next valid application when most recent application has had a status of AWAITING_ARRIVAL for more than 32 days`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        val today = LocalDate.now()
        val latestTime = today.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime().truncatedTo(ChronoUnit.MICROS)
        val oldestTime = latestTime.minusDays(2)
        val submittedTime = OffsetDateTime.parse("2023-01-01T00:00:00Z").truncatedTo(ChronoUnit.MICROS)

        givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = latestTime,
          latestStatus = Cas2AssessmentStatus.AWAITING_ARRIVAL,
          latestStatusSet = OffsetDateTime.now().minusDays(33),
        )

        val fallbackApplication = givenASubmittedCas2Application(
          crn = crn,
          submittedAt = submittedTime,
          cohort = Cas2Cohort.ATCR,
          createdAt = oldestTime,
          latestStatus = Cas2AssessmentStatus.MORE_INFO_REQUESTED,
        )

        val currentApplication = Cas2ExternalApplicationDto(
          uiUrl = "http://localhost:3000/applications/${fallbackApplication.id}/overview",
          id = fallbackApplication.id,
          submittedApplication = Cas2ExternalSubmittedApplicationDto(
            latestAssessmentStatus = Cas2AssessmentStatus.MORE_INFO_REQUESTED.apiName,
            submittedAt = fallbackApplication.submittedAt!!,
            offerDeclinedReason = null,
            cancelledReason = null,
            markedAsArrived = null,
          ),
          createdAt = fallbackApplication.createdAt,
          cohort = fallbackApplication.cohort?.apiType,
          createdBy = Cas2StaffDto(
            username = fallbackApplication.createdByUser.username,
            deliusStaffCode = fallbackApplication.createdByUser.deliusStaffCode,
            name = fallbackApplication.createdByUser.name,
            nomisStaffId = fallbackApplication.createdByUser.nomisStaffId,
            userType = Cas2UserTypeDto.valueOf(fallbackApplication.createdByUser.userType.name),
          ),
        )

        val response = webTestClient.get()
          .uri("/cas2/external/cases/$crn/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<Cas2ExternalApplicationDto>()

        assertThat(response).isEqualTo(currentApplication)
      }
    }

    @Test
    fun `Get current application returns no content if all applications are abandoned`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->

        for (cohort in Cas2Cohort.entries) {
          givenAnUnsubmittedCas2Application(
            crn = crn,
            cohort = cohort,
            abandonedAt = OffsetDateTime.now(),
          )
        }

        webTestClient.get()
          .uri("/cas2/external/cases/$crn/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isNoContent
      }
    }

    @Test
    fun `Get current application returns no content if all applications are wrong cohort`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->

        val wrongCohorts = Cas2Cohort.entries - Cas2Cohort.isr().toSet()

        for (cohort in wrongCohorts) {
          givenASubmittedCas2Application(
            crn = crn,
            cohort = cohort,
          )
        }

        webTestClient.get()
          .uri("/cas2/external/cases/$crn/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isNoContent
      }
    }

    @Test
    fun `Get current application returns not found if no cas2 applications exist`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        webTestClient.get()
          .uri("/cas2/external/cases/$crn/applications/current")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .exchange()
          .expectStatus()
          .isNoContent
      }
    }
  }

  @Nested
  inner class Cas2ExternalArrivalsTest {

    @Test
    fun `Returns 401 unauthorised if jwt is invalid`() {
      webTestClient.post()
        .uri("/cas2/external/cases/CRN123/applications/1fd64d01-79ed-44d9-9cfe-98176fae517e/arrival")
        .header("Authorization", "Bearer invalid")
        .bodyValue(
          Cas2ArrivalDto(
            markedAsArrivedDateTime = Instant.now(),
            arrivedByUsername = "username",
          ),
        )
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Returns 403 forbidden if jwt is valid but the client does not have the right role`() {
      givenASarClientCredentialsApiCall { clientCredentialsJwt ->
        webTestClient.post()
          .uri("/cas2/external/cases/CRN123/applications/1fd64d01-79ed-44d9-9cfe-98176fae517e/arrival")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .bodyValue(
            Cas2ArrivalDto(
              markedAsArrivedDateTime = Instant.now(),
              arrivedByUsername = "username",
            ),
          )
          .exchange()
          .expectStatus()
          .isForbidden
      }
    }

    @Test
    fun `Returns 404 not found if the CRN does not exist`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->
        webTestClient.post()
          .uri("/cas2/external/cases/CRN123/applications/1fd64d01-79ed-44d9-9cfe-98176fae517e/arrival")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .bodyValue(
            Cas2ArrivalDto(
              markedAsArrivedDateTime = Instant.now(),
              arrivedByUsername = "username",
            ),
          )
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    @Test
    fun `Returns 404 not found if the application is not found`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->

        val application = givenASubmittedCas2Application(
          crn = "CRN123",
        )

        webTestClient.post()
          .uri("/cas2/external/cases/CRN456/applications/${application.id}/arrival")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .bodyValue(
            Cas2ArrivalDto(
              markedAsArrivedDateTime = Instant.now(),
              arrivedByUsername = "username",
            ),
          )
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    @Test
    fun `Returns 400 bad request if the arrival datetime is in the future`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->

        val crn = "CRN123"
        val arrivalDateTime = Instant.now().plusSeconds(3600)
        val arrivedByUsername = "username"

        val application = givenASubmittedCas2Application(crn = crn)

        cas2AssessmentEntityFactory.produceAndPersist {
          withApplication(application)
        }

        webTestClient.post()
          .uri("/cas2/external/cases/$crn/applications/${application.id}/arrival")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .bodyValue(
            Cas2ArrivalDto(
              markedAsArrivedDateTime = arrivalDateTime,
              arrivedByUsername = arrivedByUsername,
            ),
          )
          .exchange()
          .expectStatus()
          .isBadRequest
      }
    }

    @Test
    fun `Returns OK and creates a domain event when recording arrival`() {
      givenASingleAccommodationServiceClientCredentialsApiCall { clientCredentialsJwt ->

        val crn = "CRN123"
        val arrivalDateTime = Instant.parse("2025-12-04T12:53:10Z")
        val arrivedByUsername = "username"

        val application = givenASubmittedCas2Application(crn = crn)

        cas2AssessmentEntityFactory.produceAndPersist {
          withApplication(application)
        }

        webTestClient.post()
          .uri("/cas2/external/cases/$crn/applications/${application.id}/arrival")
          .header("Authorization", "Bearer $clientCredentialsJwt")
          .bodyValue(
            Cas2ArrivalDto(
              markedAsArrivedDateTime = arrivalDateTime,
              arrivedByUsername = arrivedByUsername,
            ),
          )
          .exchange()
          .expectStatus()
          .isCreated

        val persistedEvent = domainEventAsserter.assertDomainEventOfTypeStored(
          application.id,
          DomainEventType.CAS2_PERSON_ARRIVED,
        )

        assertThat(persistedEvent.crn).isEqualTo(crn)
        assertThat(persistedEvent.applicationId).isEqualTo(application.id)
        assertThat(persistedEvent.type).isEqualTo(DomainEventType.CAS2_PERSON_ARRIVED)

        val arrivalEvent = jsonMapper.readValue<Cas2ArrivalEvent>(persistedEvent.data)
        assertThat(arrivalEvent.id).isNotNull()
        assertThat(arrivalEvent.timestamp).isNotNull()
        assertThat(arrivalEvent.eventType).isEqualTo(EventType.arrived)

        val arrivalEventDetails = arrivalEvent.eventDetails
        assertThat(arrivalEventDetails.markedAsArrivedDateTime).isEqualTo(arrivalDateTime)
        assertThat(arrivalEventDetails.arrivedByUsername).isEqualTo(arrivedByUsername)
      }
    }
  }

  companion object {

    @JvmStatic
    fun isrCohorts(): List<Arguments> = Cas2Cohort.isr().map { Arguments.of(it) }
  }
}
