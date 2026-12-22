package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.cas1

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.NullNode
import com.fasterxml.jackson.module.kotlin.readValue
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.data.repository.findByIdOrNull
import org.springframework.test.web.reactive.server.returnResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.NewPlacementApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ReleaseTypeOption
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.WithdrawPlacementRequestReason
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1PlacementApplicationDecisionAcceptanceDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1RequestedPlacementPeriod
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.PlacementApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.PlacementApplicationDecisionDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.PlacementApplicationDecisionEnvelope
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.SubmitPlacementApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.UpdatePlacementApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequirementsEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.community.OffenderDetailSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.Cas1NotifyTemplates
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseAccessFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.cas1.Cas1AuthorisedPlacementPeriodFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAPlacementApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAProbationRegion
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenASubmittedApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnAssessmentForApprovedPremises
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnOffender
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextUserAccessAddCase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.govUKBankHolidaysAPIMockSuccessfullCallWithEmptyResponse
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.isWithinTheLastMinute
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

class Cas1PlacementApplicationsTest : IntegrationTestBase() {

  @BeforeEach
  fun setupBankHolidays() {
    govUKBankHolidaysAPIMockSuccessfullCallWithEmptyResponse()
  }

  @Nested
  inner class CreatePlacementApplicationTest {
    @Test
    fun `creating a placement application JWT returns 401`() {
      webTestClient.post()
        .uri("/cas1/placement-applications")
        .bodyValue(
          NewPlacementApplication(
            applicationId = UUID.randomUUID(),
          ),
        )
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `creating a placement application when the application does not exist returns 404`() {
      givenAUser { _, jwt ->
        webTestClient.post()
          .uri("/cas1/placement-applications")
          .header("Authorization", "Bearer $jwt")
          .bodyValue(
            NewPlacementApplication(
              applicationId = UUID.randomUUID(),
            ),
          )
          .exchange()
          .expectStatus()
          .isNotFound()
      }
    }

    @Test
    fun `creating a placement application when the application cannot be viewed by the user returns 401`() {
      givenAUser { _, jwt ->
        givenAUser { otherUser, _ ->
          val offender = givenAnOffender(
            offenderDetailsConfigBlock = {
              withCurrentRestriction(true)
            },
          ).first
          givenASubmittedApplication(
            createdByUser = otherUser,
            crn = offender.otherIds.crn,
          ) { application ->
            webTestClient.post()
              .uri("/cas1/placement-applications")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                NewPlacementApplication(
                  applicationId = application.id,
                ),
              )
              .exchange()
              .expectStatus()
              .isForbidden()
          }
        }
      }
    }

    @Test
    fun `creating a placement application when the application does not have an assessment returns an error`() {
      givenAUser { user, jwt ->
        givenASubmittedApplication(createdByUser = user) { application ->
          webTestClient.post()
            .uri("/cas1/placement-applications")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              NewPlacementApplication(
                applicationId = application.id,
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest()
        }
      }
    }

    @Test
    fun `creating a placement application when the assessment has been rejected returns an error`() {
      givenAUser { user, jwt ->
        givenAnAssessmentForApprovedPremises(decision = AssessmentDecision.REJECTED, allocatedToUser = user, createdByUser = user) { _, application ->
          webTestClient.post()
            .uri("/cas1/placement-applications")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              NewPlacementApplication(
                applicationId = application.id,
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest()
        }
      }
    }

    @Test
    fun `creating a placement application for an expired application returns an error`() {
      givenAUser { user, jwt ->
        givenAnAssessmentForApprovedPremises(decision = AssessmentDecision.ACCEPTED, allocatedToUser = user, createdByUser = user, submittedAt = OffsetDateTime.now()) { _, application ->
          application.status = ApprovedPremisesApplicationStatus.EXPIRED
          approvedPremisesApplicationRepository.save(application)

          webTestClient.post()
            .uri("/cas1/placement-applications")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              NewPlacementApplication(
                applicationId = application.id,
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
            .expectBody()
            .jsonPath("$.detail").isEqualTo("Placement requests cannot be made for an expired application")
        }
      }
    }

    @Test
    fun `creating a placement application when the application belongs to the user returns successfully`() {
      givenAUser { user, jwt ->
        givenAnAssessmentForApprovedPremises(decision = AssessmentDecision.ACCEPTED, allocatedToUser = user, createdByUser = user, submittedAt = OffsetDateTime.now()) { _, application ->
          val rawResult = webTestClient.post()
            .uri("/cas1/placement-applications")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              NewPlacementApplication(
                applicationId = application.id,
              ),
            )
            .exchange()
            .expectStatus()
            .isOk
            .returnResult<String>()
            .responseBody
            .blockFirst()

          val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

          assertThat(body.applicationId).isEqualTo(application.id)
          assertThat(body.applicationId).isEqualTo(application.id)
          assertThat(body.createdAt).isNotNull()
        }
      }
    }
  }

  @Nested
  inner class GetPlacementApplicationTest {
    @Test
    fun `getting a placement request application JWT returns 401`() {
      givenAUser { user, _ ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->
          webTestClient.get()
            .uri("/placement-request-applications/${placementApplicationEntity.id}")
            .exchange()
            .expectStatus()
            .isUnauthorized
        }
      }
    }

    @Test
    fun `getting a nonexistent placement request application returns 404`() {
      givenAUser { _, jwt ->
        webTestClient.get()
          .uri("/cas1/placement-applications/${UUID.randomUUID()}")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    @Test
    fun `getting a placement application where the Offender is LAO but user does not pass LAO check or have LAO qualification returns 403`() {
      givenAUser { user, jwt ->
        givenAnOffender(
          offenderDetailsConfigBlock = {
            withCurrentExclusion(true)
          },
        ) { offenderDetails, _ ->
          givenAPlacementApplication(
            crn = offenderDetails.otherIds.crn,
            createdByUser = user,
          ) { placementApplicationEntity ->
            webTestClient.get()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isForbidden
          }
        }
      }
    }

    @Test
    fun `getting a placement application where the Offender is LAO, does not have LAO qualification but does pass LAO check or returns 200`() {
      givenAUser { user, jwt ->
        givenAnOffender(
          offenderDetailsConfigBlock = {
            withCurrentExclusion(true)
          },
        ) { offenderDetails, _ ->
          givenAPlacementApplication(
            crn = offenderDetails.otherIds.crn,
            createdByUser = user,
          ) { placementApplicationEntity ->
            apDeliusContextUserAccessAddCase(
              listOf(
                CaseAccessFactory()
                  .withCrn(offenderDetails.otherIds.crn)
                  .produce(),
              ),
              user.deliusUsername,
            )

            val rawResult = webTestClient.get()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

            assertThat(body.id).isEqualTo(placementApplicationEntity.id)
            assertThat(body.applicationId).isEqualTo(placementApplicationEntity.application.id)
            assertThat(body.createdByUserId).isEqualTo(placementApplicationEntity.createdByUser.id)
            assertThat(body.createdAt).isEqualTo(placementApplicationEntity.createdAt.toInstant())
            assertThat(body.submittedAt).isNull()
          }
        }
      }
    }

    @Test
    fun `getting a placement application where the Offender is LAO, does not pass LAO check but does have LAO qualification returns 200`() {
      givenAUser(qualifications = listOf(UserQualification.LAO)) { user, jwt ->
        givenAnOffender(
          offenderDetailsConfigBlock = {
            withCurrentExclusion(true)
          },
        ) { offenderDetails, _ ->
          givenAPlacementApplication(
            crn = offenderDetails.otherIds.crn,
            createdByUser = user,
          ) { placementApplicationEntity ->
            val rawResult = webTestClient.get()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

            assertThat(body.id).isEqualTo(placementApplicationEntity.id)
            assertThat(body.applicationId).isEqualTo(placementApplicationEntity.application.id)
            assertThat(body.createdByUserId).isEqualTo(placementApplicationEntity.createdByUser.id)
            assertThat(body.createdAt).isEqualTo(placementApplicationEntity.createdAt.toInstant())
            assertThat(body.submittedAt).isNull()
          }
        }
      }
    }

    @Test
    fun `getting a placement application returns the transformed object`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->

          apDeliusContextUserAccessAddCase(
            listOf(
              CaseAccessFactory()
                .withCrn(placementApplicationEntity.application.crn)
                .produce(),
            ),
            user.deliusUsername,
          )

          val rawResult = webTestClient.get()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
            .header("Authorization", "Bearer $jwt")
            .exchange()
            .expectStatus()
            .isOk
            .returnResult<String>()
            .responseBody
            .blockFirst()

          val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

          assertThat(body.id).isEqualTo(placementApplicationEntity.id)
          assertThat(body.applicationId).isEqualTo(placementApplicationEntity.application.id)
          assertThat(body.createdByUserId).isEqualTo(placementApplicationEntity.createdByUser.id)
          assertThat(body.createdAt).isEqualTo(placementApplicationEntity.createdAt.toInstant())
          assertThat(body.submittedAt).isNull()
        }
      }
    }
  }

  @Nested
  inner class UpdatePlacementApplicationTest {
    @Test
    fun `updating a placement request application without a JWT returns 401`() {
      webTestClient.put()
        .uri("/cas1/placement-applications/${UUID.randomUUID()}")
        .bodyValue(
          UpdatePlacementApplication(
            data = mapOf("thingId" to 123),
          ),
        )
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `updating a submitted placement request application returns an error`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
          submittedAt = OffsetDateTime.now(),
        ) { placementApplicationEntity ->
          webTestClient.put()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              UpdatePlacementApplication(
                data = mapOf("thingId" to 123),
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
        }
      }
    }

    @Test
    fun `updating a placement request application created by a different user returns an error`() {
      givenAUser { _, jwt ->
        givenAPlacementApplication(
          createdByUser = userEntityFactory.produceAndPersist {
            withYieldedProbationRegion { givenAProbationRegion() }
          },
          submittedAt = OffsetDateTime.now(),
        ) { placementApplicationEntity ->
          webTestClient.put()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              UpdatePlacementApplication(
                data = mapOf("thingId" to 123),
              ),
            )
            .exchange()
            .expectStatus()
            .isForbidden
        }
      }
    }

    @Test
    fun `updating a placement request application with an outdated schema returns an error`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
          submittedAt = OffsetDateTime.now(),
        ) { placementApplicationEntity ->
          webTestClient.put()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              UpdatePlacementApplication(
                data = mapOf("thingId" to 123),
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
        }
      }
    }

    @Test
    fun `updating a placement request application for an expired application returns an error`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->

          var application = placementApplicationEntity.application
          application.status = ApprovedPremisesApplicationStatus.EXPIRED
          approvedPremisesApplicationRepository.save(application)

          webTestClient.put()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              UpdatePlacementApplication(
                data = mapOf("thingId" to 123),
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
            .expectBody()
            .jsonPath("$.detail").isEqualTo("Placement requests cannot be made for an expired application")
        }
      }
    }

    @Test
    fun `updating an in-progress placement request application returns successfully and updates the application`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->
          val rawResult = webTestClient.put()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              UpdatePlacementApplication(
                data = mapOf("thingId" to 123),
              ),
            )
            .exchange()
            .expectStatus()
            .isOk
            .returnResult<String>()
            .responseBody
            .blockFirst()

          val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)
          val expectedUpdatedPlacementApplication = placementApplicationEntity.copy(
            data = "{\"thingId\":123}",
          )

          assertThat(body).matches {
            expectedUpdatedPlacementApplication.id == it.id &&
              expectedUpdatedPlacementApplication.application.id == it.applicationId &&
              expectedUpdatedPlacementApplication.createdByUser.id == it.createdByUserId &&
              expectedUpdatedPlacementApplication.createdAt.toInstant() == it.createdAt &&
              serializableToJsonNode(expectedUpdatedPlacementApplication.data) == serializableToJsonNode(it.data)
          }

          val updatedPlacementApplication = placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)

          assertThat(updatedPlacementApplication!!.data).isEqualTo(expectedUpdatedPlacementApplication.data)
        }
      }
    }
  }

  @Nested
  inner class SubmitPlacementApp {
    @Test
    fun `submitting a placement request application without a JWT returns 401`() {
      webTestClient.post()
        .uri("/cas1/placement-applications/${UUID.randomUUID()}/submission")
        .bodyValue(
          SubmitPlacementApplication(
            translatedDocument = mapOf("thingId" to 123),
            requestedPlacementPeriods = listOf(
              Cas1RequestedPlacementPeriod(
                arrival = LocalDate.now(),
                arrivalFlexible = false,
                duration = 12,
              ),
            ),
            releaseType = ReleaseTypeOption.licence,
            sentenceType = null,
            situationType = null,
          ),
        )
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `submitting an already submitted placement request application returns an error`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
          submittedAt = OffsetDateTime.now(),
        ) { placementApplicationEntity ->
          webTestClient.post()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              SubmitPlacementApplication(
                translatedDocument = mapOf("thingId" to 123),
                requestedPlacementPeriods = listOf(
                  Cas1RequestedPlacementPeriod(
                    arrival = LocalDate.now(),
                    arrivalFlexible = false,
                    duration = 12,
                  ),
                ),
                releaseType = ReleaseTypeOption.licence,
                sentenceType = null,
                situationType = null,
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
        }
      }
    }

    @Test
    fun `submitting a placement request for an expired application returns an error`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->

          var application = placementApplicationEntity.application
          application.status = ApprovedPremisesApplicationStatus.EXPIRED
          approvedPremisesApplicationRepository.save(application)

          webTestClient.post()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              SubmitPlacementApplication(
                translatedDocument = mapOf("thingId" to 123),
                requestedPlacementPeriods = listOf(
                  Cas1RequestedPlacementPeriod(
                    arrival = LocalDate.now(),
                    arrivalFlexible = false,
                    duration = 12,
                  ),
                ),
                releaseType = ReleaseTypeOption.licence,
                sentenceType = null,
                situationType = null,
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
            .expectBody()
            .jsonPath("$.detail").isEqualTo("Placement requests cannot be made for an expired application")
        }
      }
    }

    @Test
    fun `submitting a placement request application created by a different user returns an error`() {
      givenAUser { _, jwt ->
        givenAPlacementApplication(
          createdByUser = userEntityFactory.produceAndPersist {
            withYieldedProbationRegion { givenAProbationRegion() }
          },
          submittedAt = OffsetDateTime.now(),
        ) { placementApplicationEntity ->
          webTestClient.post()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              SubmitPlacementApplication(
                translatedDocument = mapOf("thingId" to 123),
                requestedPlacementPeriods = listOf(
                  Cas1RequestedPlacementPeriod(
                    arrival = LocalDate.now(),
                    arrivalFlexible = false,
                    duration = 12,
                  ),
                ),
                releaseType = ReleaseTypeOption.licence,
                sentenceType = null,
                situationType = null,
              ),
            )
            .exchange()
            .expectStatus()
            .isForbidden
        }
      }
    }

    @Test
    fun `submitting a placement request application without dates returns an error`() {
      givenAUser { _, jwt ->
        givenAPlacementApplication(
          createdByUser = userEntityFactory.produceAndPersist {
            withYieldedProbationRegion { givenAProbationRegion() }
          },
          submittedAt = OffsetDateTime.now(),
        ) { placementApplicationEntity ->
          webTestClient.post()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              SubmitPlacementApplication(
                translatedDocument = mapOf("thingId" to 123),
                requestedPlacementPeriods = emptyList(),
                releaseType = ReleaseTypeOption.licence,
                sentenceType = null,
                situationType = null,
              ),
            )
            .exchange()
            .expectStatus()
            .isBadRequest
            .expectBody()
            .jsonPath("$.detail").isEqualTo("At least 1 requested placement periods is required")
        }
      }
    }

    @Test
    fun `submitting a placement application with a single date sends emails, raises domain event and updates the application`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->
          givenAnOffender(
            offenderDetailsConfigBlock = {
              withCrn(placementApplicationEntity.application.crn)
            },
          ) { _, _ ->
            govUKBankHolidaysAPIMockSuccessfullCallWithEmptyResponse()

            val cas1RequestedPlacementPeriod = listOf(
              Cas1RequestedPlacementPeriod(
                arrival = LocalDate.of(2025, 3, 10),
                duration = 12,
                arrivalFlexible = true,
              ),
            )
            val rawResult = webTestClient.post()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                SubmitPlacementApplication(
                  translatedDocument = mapOf("thingId" to 123),
                  requestedPlacementPeriods = cas1RequestedPlacementPeriod,
                  releaseType = ReleaseTypeOption.licence,
                  sentenceType = null,
                  situationType = null,
                  calculatedPlacementDuration = 84,
                ),
              )
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val body = jsonMapper.readValue<List<PlacementApplication>>(rawResult!!)
            assertThat(body).hasSize(1)

            val expectedUpdatedPlacementApplication = placementApplicationEntity.copy(
              document = "{\"thingId\":123}",
            )

            assertThat(body[0]).matches {
              expectedUpdatedPlacementApplication.id == it.id &&
                expectedUpdatedPlacementApplication.application.id == it.applicationId &&
                expectedUpdatedPlacementApplication.createdByUser.id == it.createdByUserId &&
                expectedUpdatedPlacementApplication.createdAt.toInstant() == it.createdAt &&
                serializableToJsonNode(expectedUpdatedPlacementApplication.document) == serializableToJsonNode(it.document)
            }

            val updatedPlacementApplication =
              placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

            assertThat(updatedPlacementApplication.document).isEqualTo(expectedUpdatedPlacementApplication.document)
            assertThat(updatedPlacementApplication.submittedAt).isNotNull()
            assertThat(updatedPlacementApplication.allocatedToUser).isNull()
            assertThat(updatedPlacementApplication.requestedDuration).isEqualTo(cas1RequestedPlacementPeriod[0].duration)
            assertThat(updatedPlacementApplication.calculatedPlacementDuration).isEqualTo(84)
            assertThat(updatedPlacementApplication.expectedArrival).isEqualTo(cas1RequestedPlacementPeriod[0].arrival)
            assertThat(updatedPlacementApplication.expectedArrivalFlexible).isTrue

            domainEventAsserter.assertDomainEventOfTypeStored(
              placementApplicationEntity.application.id,
              DomainEventType.APPROVED_PREMISES_REQUEST_FOR_PLACEMENT_CREATED,
            )

            val recipient = placementApplicationEntity.createdByUser.email!!
            val templates = Cas1NotifyTemplates

            emailAsserter.assertEmailsRequestedCount(1)
            emailAsserter.assertEmailRequested(recipient, templates.PLACEMENT_REQUEST_SUBMITTED_V2, mapOf("startDate" to "2025-03-10"))
          }
        }
      }
    }

    @Test
    fun `submitting a placement application with a single date with no duration sends emails, raises domain event and updates the application`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->
          givenAnOffender(
            offenderDetailsConfigBlock = {
              withCrn(placementApplicationEntity.application.crn)
            },
          ) { _, _ ->
            govUKBankHolidaysAPIMockSuccessfullCallWithEmptyResponse()

            mockFeatureFlagService.setFlag("use-tier-v3", true)

            val cas1RequestedPlacementPeriod = listOf(
              Cas1RequestedPlacementPeriod(
                arrival = LocalDate.of(2025, 3, 10),
                duration = null,
                arrivalFlexible = true,
              ),
            )
            val rawResult = webTestClient.post()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                SubmitPlacementApplication(
                  translatedDocument = mapOf("thingId" to 123),
                  requestedPlacementPeriods = cas1RequestedPlacementPeriod,
                  releaseType = ReleaseTypeOption.licence,
                  sentenceType = null,
                  situationType = null,
                  calculatedPlacementDuration = null,
                ),
              )
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val body = jsonMapper.readValue<List<PlacementApplication>>(rawResult!!)
            assertThat(body).hasSize(1)

            val expectedUpdatedPlacementApplication = placementApplicationEntity.copy(
              document = "{\"thingId\":123}",
            )

            assertThat(body[0]).matches {
              expectedUpdatedPlacementApplication.id == it.id &&
                expectedUpdatedPlacementApplication.application.id == it.applicationId &&
                expectedUpdatedPlacementApplication.createdByUser.id == it.createdByUserId &&
                expectedUpdatedPlacementApplication.createdAt.toInstant() == it.createdAt &&
                serializableToJsonNode(expectedUpdatedPlacementApplication.document) == serializableToJsonNode(it.document)
            }

            val updatedPlacementApplication =
              placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

            assertThat(updatedPlacementApplication.document).isEqualTo(expectedUpdatedPlacementApplication.document)
            assertThat(updatedPlacementApplication.submittedAt).isNotNull()
            assertThat(updatedPlacementApplication.allocatedToUser).isNull()
            assertThat(updatedPlacementApplication.requestedDuration).isNull()
            assertThat(updatedPlacementApplication.calculatedPlacementDuration).isNull()
            assertThat(updatedPlacementApplication.expectedArrival).isEqualTo(cas1RequestedPlacementPeriod[0].arrival)
            assertThat(updatedPlacementApplication.expectedArrivalFlexible).isTrue

            domainEventAsserter.assertDomainEventOfTypeStored(
              placementApplicationEntity.application.id,
              DomainEventType.APPROVED_PREMISES_REQUEST_FOR_PLACEMENT_CREATED,
            )

            val recipient = placementApplicationEntity.createdByUser.email!!
            val templates = Cas1NotifyTemplates

            emailAsserter.assertEmailsRequestedCount(1)
            emailAsserter.assertEmailRequested(recipient, templates.PLACEMENT_REQUEST_SUBMITTED_V2, mapOf("startDate" to "2025-03-10"))
          }
        }
      }
    }

    @Test
    fun `submitting a placement application with multiple requested placement periods produces multiple placement apps`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
        ) { placementApplicationEntity ->
          givenAnOffender(
            offenderDetailsConfigBlock = {
              withCrn(placementApplicationEntity.application.crn)
            },
          ) { _, _ ->
            govUKBankHolidaysAPIMockSuccessfullCallWithEmptyResponse()

            val arrival1 = LocalDate.of(2024, 1, 2)
            val duration1 = 12
            val arrival2 = LocalDate.of(2024, 2, 3)
            val duration2 = 10
            val arrival3 = LocalDate.of(2024, 3, 4)
            val duration3 = 15

            val requestedPlacementPeriod = listOf(
              Cas1RequestedPlacementPeriod(
                arrival = arrival1,
                duration = duration1,
                arrivalFlexible = false,
              ),
              Cas1RequestedPlacementPeriod(
                arrival = arrival2,
                duration = duration2,
                arrivalFlexible = true,
              ),
              Cas1RequestedPlacementPeriod(
                arrival = arrival3,
                duration = duration3,
                arrivalFlexible = false,
              ),
            )
            val rawResult = webTestClient.post()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}/submission")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                SubmitPlacementApplication(
                  translatedDocument = mapOf("thingId" to 123),
                  requestedPlacementPeriods = requestedPlacementPeriod,
                  releaseType = ReleaseTypeOption.licence,
                  sentenceType = null,
                  situationType = null,
                ),
              )
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val body = jsonMapper.readValue<List<PlacementApplication>>(rawResult!!)
            assertThat(body).hasSize(3)

            val createdApp1Id = body[0].id
            val updatedEntity1 = placementApplicationRepository.findByIdOrNull(createdApp1Id)!!
            assertThat(updatedEntity1.expectedArrival).isEqualTo(arrival1)
            assertThat(updatedEntity1.requestedDuration).isEqualTo(duration1)
            assertThat(updatedEntity1.calculatedPlacementDuration).isNull()
            assertThat(updatedEntity1.expectedArrivalFlexible).isFalse
            assertThat(updatedEntity1.submittedAt).isNotNull()
            assertThat(updatedEntity1.allocatedToUser).isNull()

            val createdApp2Id = body[1].id
            val updatedEntity2 = placementApplicationRepository.findByIdOrNull(createdApp2Id)!!
            assertThat(updatedEntity2.expectedArrival).isEqualTo(arrival2)
            assertThat(updatedEntity2.requestedDuration).isEqualTo(duration2)
            assertThat(updatedEntity2.calculatedPlacementDuration).isNull()
            assertThat(updatedEntity2.expectedArrivalFlexible).isTrue
            assertThat(updatedEntity2.submittedAt).isNotNull()
            assertThat(updatedEntity1.allocatedToUser).isNull()

            val createdApp3Id = body[2].id
            val updatedEntity3 = placementApplicationRepository.findByIdOrNull(createdApp3Id)!!
            assertThat(updatedEntity3.expectedArrival).isEqualTo(arrival3)
            assertThat(updatedEntity3.requestedDuration).isEqualTo(duration3)
            assertThat(updatedEntity3.calculatedPlacementDuration).isNull()
            assertThat(updatedEntity3.expectedArrivalFlexible).isFalse
            assertThat(updatedEntity3.submittedAt).isNotNull()
            assertThat(updatedEntity1.allocatedToUser).isNull()

            val recipient = placementApplicationEntity.createdByUser.email!!
            val templates = Cas1NotifyTemplates

            domainEventAsserter.assertDomainEventsOfTypeStored(
              applicationId = placementApplicationEntity.application.id,
              eventType = DomainEventType.APPROVED_PREMISES_REQUEST_FOR_PLACEMENT_CREATED,
              expectedCount = 3,
            )

            emailAsserter.assertEmailsRequestedCount(3)
            emailAsserter.assertEmailRequested(recipient, templates.PLACEMENT_REQUEST_SUBMITTED_V2, mapOf("startDate" to "2024-01-02"))
            emailAsserter.assertEmailRequested(recipient, templates.PLACEMENT_REQUEST_SUBMITTED_V2, mapOf("startDate" to "2024-02-03"))
            emailAsserter.assertEmailRequested(recipient, templates.PLACEMENT_REQUEST_SUBMITTED_V2, mapOf("startDate" to "2024-03-04"))
          }
        }
      }
    }
  }

  @Nested
  inner class SubmitDecisionForPlacementApplication {

    @Test
    fun `submitting a decision without a JWT returns 401`() {
      webTestClient.post()
        .uri("/cas1/placement-applications/${UUID.randomUUID()}/decision")
        .bodyValue(
          PlacementApplicationDecisionEnvelope(
            decision = PlacementApplicationDecisionDto.accepted,
            summaryOfChanges = "ChangeSummary",
            decisionSummary = "DecisionSummary",
          ),
        )
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `submitting a decision for a placement application that does not exist returns 404`() {
      givenAUser { _, jwt ->
        webTestClient.post()
          .uri("/cas1/placement-applications/${UUID.randomUUID()}/decision")
          .header("Authorization", "Bearer $jwt")
          .bodyValue(
            PlacementApplicationDecisionEnvelope(
              decision = PlacementApplicationDecisionDto.accepted,
              summaryOfChanges = "ChangeSummary",
              decisionSummary = "DecisionSummary",
            ),
          )
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    @Test
    fun `submitting a decision when a decision already set returns an error`() {
      givenAUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          `Given a submitted Placement Application`(
            allocatedToUser = user,
            offenderDetails = offenderDetails,
            decision = PlacementApplicationDecision.REJECTED,
            expectedArrival = LocalDate.now().plusDays(5),
            requestedDuration = 12,
          ) { placementApplicationEntity ->
            webTestClient.post()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}/decision")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                PlacementApplicationDecisionEnvelope(
                  decision = PlacementApplicationDecisionDto.accepted,
                  summaryOfChanges = "ChangeSummary",
                  decisionSummary = "DecisionSummary",
                ),
              )
              .exchange()
              .expectStatus()
              .isBadRequest
          }
        }
      }
    }

    @Test
    fun `accepting a placement application decision when the placement requirements do not exist returns 500 and does not update the decision`() {
      givenAUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          `Given a submitted Placement Application`(
            allocatedToUser = user,
            offenderDetails = offenderDetails,
            expectedArrival = LocalDate.now().plusDays(5),
            requestedDuration = 12,
          ) { placementApplicationEntity ->
            webTestClient.post()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}/decision")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                PlacementApplicationDecisionEnvelope(
                  decision = PlacementApplicationDecisionDto.accepted,
                  summaryOfChanges = "ChangeSummary",
                  decisionSummary = "DecisionSummary",
                ),
              )
              .exchange()
              .expectStatus()
              .is5xxServerError

            val updatedPlacementApplication =
              placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

            assertThat(updatedPlacementApplication.decision).isEqualTo(null)
          }
        }
      }
    }

    @ParameterizedTest
    @CsvSource("ROTL,false", "ADDITIONAL_PLACEMENT,false", "RELEASE_FOLLOWING_DECISION,true")
    fun `submitting an acceptance records the decision, creates a placement request and sends an email`(placementType: PlacementType, isParole: Boolean) {
      givenAUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          `Given a submitted Placement Application`(
            allocatedToUser = user,
            offenderDetails = offenderDetails,
            placementType = placementType,
            expectedArrival = LocalDate.now().plusDays(5),
            requestedDuration = 12,
          ) { placementApplicationEntity ->
            `Given placement requirements`(placementApplicationEntity = placementApplicationEntity, createdAt = OffsetDateTime.now()) { placementRequirements ->
              `Given placement requirements`(placementApplicationEntity = placementApplicationEntity, createdAt = OffsetDateTime.now().minusDays(4)) { _ ->

                webTestClient.post()
                  .uri("/cas1/placement-applications/${placementApplicationEntity.id}/decision")
                  .header("Authorization", "Bearer $jwt")
                  .bodyValue(
                    PlacementApplicationDecisionEnvelope(
                      decision = PlacementApplicationDecisionDto.accepted,
                      summaryOfChanges = "ChangeSummary",
                      decisionSummary = "DecisionSummary",
                      acceptance = Cas1PlacementApplicationDecisionAcceptanceDto(
                        Cas1AuthorisedPlacementPeriodFactory()
                          .withDuration(12)
                          .withArrival(LocalDate.now().plusDays(5))
                          .withArrivalFlexible(placementApplicationEntity.expectedArrivalFlexible)
                          .produce(),
                      ),
                    ),
                  )
                  .exchange()
                  .expectStatus()
                  .isOk

                val updatedPlacementApplication =
                  placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

                assertThat(updatedPlacementApplication.decision).isEqualTo(PlacementApplicationDecision.ACCEPTED)
                assertThat(updatedPlacementApplication.decisionMadeAt).isWithinTheLastMinute()
                assertThat(updatedPlacementApplication.decisionSummary).isEqualTo("DecisionSummary")

                val createdPlacementRequests =
                  placementRequestTestRepository.findAllByApplication(placementApplicationEntity.application)

                assertThat(createdPlacementRequests.size).isEqualTo(1)

                val placementRequest = createdPlacementRequests[0]

                assertThat(placementRequest.application.id).isEqualTo(placementApplicationEntity.application.id)
                assertThat(placementRequest.expectedArrival).isEqualTo(LocalDate.now().plusDays(5))
                assertThat(placementRequest.duration).isEqualTo(12)
                assertThat(placementRequest.isParole).isEqualTo(isParole)
                assertThat(placementRequest.placementRequirements.id).isEqualTo(placementRequirements.id)
                assertThat(updatedPlacementApplication.decisionSummary).isEqualTo("DecisionSummary")

                emailAsserter.assertEmailsRequestedCount(1)
                emailAsserter.assertEmailRequested(placementApplicationEntity.createdByUser.email!!, Cas1NotifyTemplates.PLACEMENT_REQUEST_DECISION_ACCEPTED_V2)

                domainEventAsserter.assertDomainEventOfTypeStored(
                  applicationId = placementApplicationEntity.application.id,
                  DomainEventType.APPROVED_PREMISES_REQUEST_FOR_PLACEMENT_ASSESSED,
                )
              }
            }
          }
        }
      }
    }

    @ParameterizedTest
    @CsvSource("ROTL,false", "ADDITIONAL_PLACEMENT,false", "RELEASE_FOLLOWING_DECISION,true")
    fun `submitting an acceptance records the decision, creates a placement request and sends an email, when requested duration is null`(placementType: PlacementType, isParole: Boolean) {
      givenAUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          `Given a submitted Placement Application`(
            allocatedToUser = user,
            offenderDetails = offenderDetails,
            placementType = placementType,
            expectedArrival = LocalDate.now().plusDays(5),
            requestedDuration = null,
          ) { placementApplicationEntity ->
            `Given placement requirements`(placementApplicationEntity = placementApplicationEntity, createdAt = OffsetDateTime.now()) { placementRequirements ->
              `Given placement requirements`(placementApplicationEntity = placementApplicationEntity, createdAt = OffsetDateTime.now().minusDays(4)) { _ ->

                webTestClient.post()
                  .uri("/cas1/placement-applications/${placementApplicationEntity.id}/decision")
                  .header("Authorization", "Bearer $jwt")
                  .bodyValue(
                    PlacementApplicationDecisionEnvelope(
                      decision = PlacementApplicationDecisionDto.accepted,
                      summaryOfChanges = "ChangeSummary",
                      decisionSummary = "DecisionSummary",
                      acceptance = Cas1PlacementApplicationDecisionAcceptanceDto(
                        Cas1AuthorisedPlacementPeriodFactory()
                          .withDuration(12)
                          .withArrival(LocalDate.now().plusDays(5))
                          .withArrivalFlexible(placementApplicationEntity.expectedArrivalFlexible)
                          .produce(),
                      ),
                    ),
                  )
                  .exchange()
                  .expectStatus()
                  .isOk

                val updatedPlacementApplication =
                  placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

                assertThat(updatedPlacementApplication.decision).isEqualTo(PlacementApplicationDecision.ACCEPTED)
                assertThat(updatedPlacementApplication.decisionMadeAt).isWithinTheLastMinute()
                assertThat(updatedPlacementApplication.decisionSummary).isEqualTo("DecisionSummary")
                assertThat(updatedPlacementApplication.authorisedDuration).isEqualTo(12)

                val createdPlacementRequests =
                  placementRequestTestRepository.findAllByApplication(placementApplicationEntity.application)

                assertThat(createdPlacementRequests.size).isEqualTo(1)

                val placementRequest = createdPlacementRequests[0]

                assertThat(placementRequest.application.id).isEqualTo(placementApplicationEntity.application.id)
                assertThat(placementRequest.expectedArrival).isEqualTo(LocalDate.now().plusDays(5))
                assertThat(placementRequest.duration).isEqualTo(12)
                assertThat(placementRequest.isParole).isEqualTo(isParole)
                assertThat(placementRequest.placementRequirements.id).isEqualTo(placementRequirements.id)
                assertThat(updatedPlacementApplication.decisionSummary).isEqualTo("DecisionSummary")

                emailAsserter.assertEmailsRequestedCount(1)
                emailAsserter.assertEmailRequested(placementApplicationEntity.createdByUser.email!!, Cas1NotifyTemplates.PLACEMENT_REQUEST_DECISION_ACCEPTED_V2)

                domainEventAsserter.assertDomainEventOfTypeStored(
                  applicationId = placementApplicationEntity.application.id,
                  DomainEventType.APPROVED_PREMISES_REQUEST_FOR_PLACEMENT_ASSESSED,
                )
              }
            }
          }
        }
      }
    }

    @ParameterizedTest
    @CsvSource("ROTL", "ADDITIONAL_PLACEMENT", "RELEASE_FOLLOWING_DECISION")
    fun `submitting a rejection records the decision and sends an email`(placementType: PlacementType) {
      givenAUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          `Given a submitted Placement Application`(
            allocatedToUser = user,
            offenderDetails = offenderDetails,
            placementType = placementType,
            expectedArrival = LocalDate.now(),
            requestedDuration = 12,
          ) { placementApplicationEntity ->
            `Given placement requirements`(placementApplicationEntity = placementApplicationEntity, createdAt = OffsetDateTime.now()) { placementRequirements ->
              `Given placement requirements`(placementApplicationEntity = placementApplicationEntity, createdAt = OffsetDateTime.now().minusDays(4)) { _ ->

                webTestClient.post()
                  .uri("/cas1/placement-applications/${placementApplicationEntity.id}/decision")
                  .header("Authorization", "Bearer $jwt")
                  .bodyValue(
                    PlacementApplicationDecisionEnvelope(
                      decision = PlacementApplicationDecisionDto.rejected,
                      summaryOfChanges = "ChangeSummary",
                      decisionSummary = "DecisionSummary",
                    ),
                  )
                  .exchange()
                  .expectStatus()
                  .isOk

                val updatedPlacementApplication =
                  placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

                assertThat(updatedPlacementApplication.decision).isEqualTo(PlacementApplicationDecision.REJECTED)
                assertThat(updatedPlacementApplication.decisionMadeAt).isWithinTheLastMinute()
                assertThat(updatedPlacementApplication.decisionSummary).isEqualTo("DecisionSummary")
                assertThat(updatedPlacementApplication.authorisedDuration).isNull()

                val createdPlacementRequests =
                  placementRequestTestRepository.findAllByApplication(placementApplicationEntity.application)
                assertThat(createdPlacementRequests).isEmpty()

                emailAsserter.assertEmailsRequestedCount(1)
                emailAsserter.assertEmailRequested(placementApplicationEntity.createdByUser.email!!, Cas1NotifyTemplates.PLACEMENT_REQUEST_DECISION_REJECTED_V2)
              }
            }
          }
        }
      }
    }

    private fun `Given a submitted Placement Application`(
      allocatedToUser: UserEntity,
      offenderDetails: OffenderDetailSummary,
      decision: PlacementApplicationDecision? = null,
      placementType: PlacementType? = PlacementType.ADDITIONAL_PLACEMENT,
      expectedArrival: LocalDate,
      requestedDuration: Int?,
      block: (placementApplicationEntity: PlacementApplicationEntity) -> Unit,
    ) {
      val placementApplication = givenAPlacementApplication(
        allocatedToUser = allocatedToUser,
        createdByUser = userEntityFactory.produceAndPersist {
          withYieldedProbationRegion { givenAProbationRegion() }
        },
        submittedAt = OffsetDateTime.now(),
        crn = offenderDetails.otherIds.crn,
        decision = decision,
        reallocated = false,
        placementType = placementType,
        expectedArrival = expectedArrival,
        requestedDuration = requestedDuration,
      )

      block(placementApplication)
    }

    private fun `Given placement requirements`(
      placementApplicationEntity: PlacementApplicationEntity,
      createdAt: OffsetDateTime = OffsetDateTime.now(),
      block: (placementRequirements: PlacementRequirementsEntity) -> Unit,
    ) {
      val placementRequirements = placementRequirementsFactory.produceAndPersist {
        withApplication(placementApplicationEntity.application)
        withAssessment(placementApplicationEntity.application.getLatestAssessment()!! as ApprovedPremisesAssessmentEntity)
        withPostcodeDistrict(postCodeDistrictFactory.produceAndPersist())
        withDesirableCriteria(
          cas1CharacteristicEntityFactory.produceAndPersistMultiple(5),
        )
        withEssentialCriteria(
          cas1CharacteristicEntityFactory.produceAndPersistMultiple(3),
        )
        withCreatedAt(createdAt)
      }

      block(placementRequirements)
    }
  }

  /**
   * Note - Withdrawal cascading is tested in [Cas1WithdrawalTest]
   */
  @Nested
  inner class WithdrawPlacementApplication {

    @Test
    fun `withdrawing a placement application JWT returns 401`() {
      webTestClient.post()
        .uri("/cas1/placement-applications/${UUID.randomUUID()}/withdraw")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `withdrawing a placement application decision when the placement application does not exist returns 404`() {
      givenAUser { _, jwt ->
        webTestClient.post()
          .uri("/cas1/placement-applications/${UUID.randomUUID()}/withdraw")
          .header("Authorization", "Bearer $jwt")
          .bodyValue(
            uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.WithdrawPlacementApplication(
              WithdrawPlacementRequestReason.duplicatePlacementRequest,
            ),
          )
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    @Test
    fun `withdrawing a placement application created by a different user returns an error`() {
      givenAUser { _, jwt ->
        givenAPlacementApplication(
          createdByUser = userEntityFactory.produceAndPersist {
            withYieldedProbationRegion { givenAProbationRegion() }
          },
          submittedAt = OffsetDateTime.now(),
          expectedArrival = LocalDate.now(),
          requestedDuration = 5,
        ) { placementApplicationEntity ->

          webTestClient.post()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}/withdraw")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.WithdrawPlacementApplication(
                WithdrawPlacementRequestReason.duplicatePlacementRequest,
              ),
            )
            .exchange()
            .expectStatus()
            .isForbidden
        }
      }
    }

    @Test
    fun `withdrawing an in-progress placement application returns successfully and updates decision field`() {
      givenAUser { user, jwt ->
        givenAPlacementApplication(
          createdByUser = user,
          submittedAt = OffsetDateTime.now(),
          expectedArrival = LocalDate.now(),
          requestedDuration = 5,
        ) { placementApplicationEntity ->
          val rawResult = webTestClient.post()
            .uri("/cas1/placement-applications/${placementApplicationEntity.id}/withdraw")
            .header("Authorization", "Bearer $jwt")
            .bodyValue(
              uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.WithdrawPlacementApplication(
                WithdrawPlacementRequestReason.duplicatePlacementRequest,
              ),
            )
            .exchange()
            .expectStatus()
            .isOk
            .returnResult<String>()
            .responseBody
            .blockFirst()

          val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

          assertThat(body).matches {
            placementApplicationEntity.id == it.id &&
              placementApplicationEntity.application.id == it.applicationId &&
              placementApplicationEntity.createdByUser.id == it.createdByUserId &&
              placementApplicationEntity.createdAt.toInstant() == it.createdAt &&
              serializableToJsonNode(placementApplicationEntity.document) == serializableToJsonNode(it.document)
          }

          val updatedPlacementApplication =
            placementApplicationRepository.findByIdOrNull(placementApplicationEntity.id)!!

          assertThat(updatedPlacementApplication.isWithdrawn).isTrue()
          assertThat(updatedPlacementApplication.withdrawalOccurredAt).isNotNull()
        }
      }
    }

    @Test
    fun `withdrawing a submitted placement application as the applicant sends emails, raises a domain event and returns successfully`() {
      givenAUser { applicant, jwt ->

        givenAUser { assessor, _ ->
          givenAPlacementApplication(
            createdByUser = applicant,
            decision = null,
            submittedAt = OffsetDateTime.now(),
            expectedArrival = LocalDate.now(),
            requestedDuration = 5,
            allocatedToUser = assessor,
          ) { placementApplicationEntity ->

            val application = placementApplicationEntity.application

            val rawResult = webTestClient.post()
              .uri("/cas1/placement-applications/${placementApplicationEntity.id}/withdraw")
              .header("Authorization", "Bearer $jwt")
              .bodyValue(
                uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.WithdrawPlacementApplication(
                  WithdrawPlacementRequestReason.duplicatePlacementRequest,
                ),
              )
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

            assertThat(body).matches {
              placementApplicationEntity.id == it.id &&
                application.id == it.applicationId &&
                placementApplicationEntity.createdByUser.id == it.createdByUserId &&
                placementApplicationEntity.createdAt.toInstant() == it.createdAt &&
                serializableToJsonNode(placementApplicationEntity.document) == serializableToJsonNode(it.document)
            }

            domainEventAsserter.assertDomainEventOfTypeStored(application.id, DomainEventType.APPROVED_PREMISES_PLACEMENT_APPLICATION_WITHDRAWN)

            emailAsserter.assertEmailsRequestedCount(3)
            emailAsserter.assertEmailRequested(
              placementApplicationEntity.application.createdByUser.email!!,
              Cas1NotifyTemplates.PLACEMENT_REQUEST_WITHDRAWN_V2,
            )
            emailAsserter.assertEmailRequested(
              placementApplicationEntity.createdByUser.email!!,
              Cas1NotifyTemplates.PLACEMENT_REQUEST_WITHDRAWN_V2,
            )
            emailAsserter.assertEmailRequested(
              placementApplicationEntity.allocatedToUser!!.email!!,
              Cas1NotifyTemplates.PLACEMENT_REQUEST_WITHDRAWN_V2,
            )
          }
        }
      }
    }

    @Test
    fun `withdrawing a submitted placement application as someone other than applicant raises a domain event and returns successfully`() {
      givenAUser { applicant, _ ->
        givenAUser { assessor, _ ->
          givenAUser(roles = listOf(UserRole.CAS1_CRU_MEMBER)) { _, jwt ->
            givenAPlacementApplication(
              createdByUser = applicant,
              decision = null,
              submittedAt = OffsetDateTime.now(),
              expectedArrival = LocalDate.now(),
              requestedDuration = 5,
              allocatedToUser = assessor,
            ) { placementApplicationEntity ->

              val application = placementApplicationEntity.application

              val rawResult = webTestClient.post()
                .uri("/cas1/placement-applications/${placementApplicationEntity.id}/withdraw")
                .header("Authorization", "Bearer $jwt")
                .bodyValue(
                  uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.WithdrawPlacementApplication(
                    WithdrawPlacementRequestReason.duplicatePlacementRequest,
                  ),
                )
                .exchange()
                .expectStatus()
                .isOk
                .returnResult<String>()
                .responseBody
                .blockFirst()

              val body = jsonMapper.readValue(rawResult, PlacementApplication::class.java)

              assertThat(body).matches {
                placementApplicationEntity.id == it.id &&
                  application.id == it.applicationId &&
                  placementApplicationEntity.createdByUser.id == it.createdByUserId &&
                  placementApplicationEntity.createdAt.toInstant() == it.createdAt &&
                  serializableToJsonNode(placementApplicationEntity.document) == serializableToJsonNode(it.document)
              }

              domainEventAsserter.assertDomainEventOfTypeStored(application.id, DomainEventType.APPROVED_PREMISES_PLACEMENT_APPLICATION_WITHDRAWN)

              emailAsserter.assertEmailsRequestedCount(3)
              emailAsserter.assertEmailRequested(
                placementApplicationEntity.application.createdByUser.email!!,
                Cas1NotifyTemplates.PLACEMENT_REQUEST_WITHDRAWN_V2,
              )
              emailAsserter.assertEmailRequested(
                placementApplicationEntity.createdByUser.email!!,
                Cas1NotifyTemplates.PLACEMENT_REQUEST_WITHDRAWN_V2,
              )
              emailAsserter.assertEmailRequested(
                placementApplicationEntity.allocatedToUser!!.email!!,
                Cas1NotifyTemplates.PLACEMENT_REQUEST_WITHDRAWN_V2,
              )
            }
          }
        }
      }
    }
  }

  private fun serializableToJsonNode(serializable: Any?): JsonNode {
    if (serializable == null) return NullNode.instance
    if (serializable is String) return jsonMapper.readTree(serializable)

    return jsonMapper.readTree(jsonMapper.writeValueAsString(serializable))
  }
}
