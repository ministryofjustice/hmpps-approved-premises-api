package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.cas1

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApArea
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApprovedPremisesUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.NamedId
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ProbationRegion
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.controller.Cas1PersonalTimeline
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationTimeline
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1CsraHistoryEntryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1TimelineEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1TimelineEventAssociatedUrl
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1TimelineEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1TimelineEventUrlType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi.CsraHistory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi.CsraHistoryRecord
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.Address
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.CaseDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.Name
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.RelationshipType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.health.CodeDescriptionDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.health.DietAndAllergyResponse
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.health.ValueWithMetadata
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.hmppstier.Tier
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.CsraSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.CaseEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseAccessFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseDetailOffenceFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.DietAndAllergyDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.DietAndAllergyResponseFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.DietaryItemDtoFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.MappaDetailFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.NameFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PersonalContactFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PrisonerFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ProfileFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.RegistrationFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.RoshRatingsFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.SentenceFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.TierFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.InitialiseDatabasePerClassTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas1Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnOffender
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnOfflineApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apAndOASysMockSuccessfulRoshRatingsCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextCaseSummariesEmptyResponseForCrn
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextCaseSummariesMultipleCases
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextMockSuccessfulCaseDetailCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextMockUnsuccesfullCaseDetailCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextUserAccessAddCase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.csraApiMockNotFoundCsraHistoryCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.csraApiMockSuccessfulCsraHistoryCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.healthAndMedicationMockForbiddenDietAndAllergyCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.healthAndMedicationMockNotFoundDietAndAllergyCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.healthAndMedicationMockSuccessfulDietAndAllergyCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.hmppsTierMockSuccessfulTierCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonAPIMockNotFoundCsraSummariesCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonAPIMockSuccessfulCsraSummariesCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonerSearchAPIMockNotFoundPrisonerCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonerSearchAPIMockSuccessfulPrisonerCall
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.prisonerSearchAPIVerifyPrisonerCalls
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.UserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.SentryService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PersonTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.bodyAsListOfObjects
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.bodyAsObject
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.roundNanosToMillisToAccountForLossOfPrecisionInPostgres
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.collections.listOf

class Cas1PeopleTest : InitialiseDatabasePerClassTestBase() {
  @Autowired
  lateinit var personTransformer: PersonTransformer

  @Autowired
  lateinit var sentryService: SentryService

  @Nested
  inner class GetTimelineForCrn {

    @Test
    fun `Getting a personal timeline for a CRN without a JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/people/CRN/timeline")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Getting a personal timeline for a CRN that does not exist returns 404`() {
      givenAUser { _, jwt ->
        apDeliusContextCaseSummariesEmptyResponseForCrn("CRN1")

        webTestClient.get()
          .uri("/cas1/people/CRN1/timeline")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    @Test
    fun `Getting a personal timeline for a CRN returns OK with correct body`() {
      givenAUser { userEntity, jwt ->
        givenAnOffender { offenderDetails, inmateDetails ->
          givenAnApplication(
            userEntity,
            crn = offenderDetails.otherIds.crn,
            submittedAt = null,
          )
          givenAnApplication(
            userEntity,
            crn = offenderDetails.otherIds.crn,
            submittedAt = OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres(),
          ) { submittedApplication ->
            val domainEvents = domainEventFactory.produceAndPersistMultiple(2) {
              withCrn(offenderDetails.otherIds.crn)
              withApplicationId(submittedApplication.id)
            }

            val personInfoResult = PersonInfoResult.Success.Full(
              crn = offenderDetails.otherIds.crn,
              offenderDetailSummary = offenderDetails,
              inmateDetail = inmateDetails,
              tier = null,
            )

            val apArea = userEntity.apArea!!

            webTestClient.get()
              .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isOk
              .expectBody()
              .json(
                jsonMapper.writeValueAsString(
                  Cas1PersonalTimeline(
                    person = personTransformer.personInfoResultToPerson(personInfoResult),
                    applications = listOf(
                      Cas1ApplicationTimeline(
                        id = submittedApplication.id,
                        createdAt = submittedApplication.createdAt.toInstant(),
                        submittedAt = submittedApplication.submittedAt?.toInstant(),
                        status = Cas1ApplicationStatus.started,
                        isOfflineApplication = false,
                        createdBy = ApprovedPremisesUser(
                          qualifications = emptyList(),
                          roles = emptyList(),
                          permissions = emptyList(),
                          apArea = ApArea(
                            id = apArea.id,
                            identifier = apArea.identifier,
                            name = apArea.name,
                          ),
                          service = "CAS1",
                          id = userEntity.id,
                          name = userEntity.name,
                          deliusUsername = userEntity.deliusUsername,
                          region = ProbationRegion(
                            id = userEntity.probationRegion.id,
                            name = userEntity.probationRegion.name,
                            hptEmail = userEntity.probationRegion.hptEmail,
                          ),
                          email = userEntity.email,
                          telephoneNumber = userEntity.telephoneNumber,
                          isActive = userEntity.isActive,
                          version = 993,
                          cruManagementArea = NamedId(
                            id = userEntity.cruManagementArea!!.id,
                            name = userEntity.cruManagementArea!!.name,
                          ),
                          cruManagementAreaDefault = NamedId(
                            id = apArea.defaultCruManagementArea.id,
                            name = apArea.defaultCruManagementArea.name,
                          ),
                          cruManagementAreaOverride = null,
                        ),
                        timelineEvents = listOf(
                          Cas1TimelineEvent(
                            type = Cas1TimelineEventType.applicationSubmitted,
                            id = domainEvents[0].id.toString(),
                            occurredAt = domainEvents[0].occurredAt.toInstant(),
                            content = "The application was submitted",
                            associatedUrls = listOf(
                              Cas1TimelineEventAssociatedUrl(
                                type = Cas1TimelineEventUrlType.application,
                                url = "http://frontend/applications/${submittedApplication.id}",
                              ),
                            ),
                          ),
                          Cas1TimelineEvent(
                            type = Cas1TimelineEventType.applicationSubmitted,
                            id = domainEvents[1].id.toString(),
                            occurredAt = domainEvents[1].occurredAt.toInstant(),
                            content = "The application was submitted",
                            associatedUrls = listOf(
                              Cas1TimelineEventAssociatedUrl(
                                type = Cas1TimelineEventUrlType.application,
                                url = "http://frontend/applications/${submittedApplication.id}",
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              )
          }
        }
      }
    }

    @Test
    fun `Applications are returned in created at order, descending`() {
      val (user, jwt) = givenAUser()
      val (offenderDetails, _) = givenAnOffender()

      val crn = offenderDetails.otherIds.crn

      val appA = givenACas1Application(
        createdByUser = user,
        crn = crn,
        createdAt = OffsetDateTime.now().minusDays(5),
        submittedAt = OffsetDateTime.now(),
      )

      val appB = givenACas1Application(
        createdByUser = user,
        crn = crn,
        createdAt = OffsetDateTime.now().minusDays(3),
        submittedAt = OffsetDateTime.now(),
      )

      val appC = givenACas1Application(
        createdByUser = user,
        crn = crn,
        createdAt = OffsetDateTime.now().minusDays(7),
        submittedAt = OffsetDateTime.now(),
      )

      val appD = givenAnOfflineApplication(
        crn = offenderDetails.otherIds.crn,
        createdAt = OffsetDateTime.now().minusDays(4),
      )

      val result = webTestClient.get()
        .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
        .bodyAsObject<Cas1PersonalTimeline>()

      assertThat(result.applications.map { it.id }).containsExactly(
        appB.id,
        appD.id,
        appA.id,
        appC.id,
      )
    }

    @Test
    fun `Getting a personal timeline for a CRN is limited to 50 entries`() {
      val (user, jwt) = givenAUser()
      val (offenderDetails, _) = givenAnOffender()

      repeat(60) {
        givenAnApplication(
          user,
          crn = offenderDetails.otherIds.crn,
          submittedAt = OffsetDateTime.now(),
        )
      }

      val result = webTestClient.get()
        .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
        .bodyAsObject<Cas1PersonalTimeline>()

      assertThat(result.applications).hasSize(50)
    }

    @Test
    fun `Getting a personal timeline for a CRN with no applications returns OK with correct body`() {
      givenAUser { _, jwt ->
        givenAnOffender { offenderDetails, inmateDetails ->
          val personInfoResult = PersonInfoResult.Success.Full(
            crn = offenderDetails.otherIds.crn,
            offenderDetailSummary = offenderDetails,
            inmateDetail = inmateDetails,
            tier = null,
          )

          webTestClient.get()
            .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
            .header("Authorization", "Bearer $jwt")
            .exchange()
            .expectStatus()
            .isOk
            .expectBody()
            .json(
              jsonMapper.writeValueAsString(
                Cas1PersonalTimeline(
                  person = personTransformer.personInfoResultToPerson(personInfoResult),
                  applications = emptyList(),
                ),
              ),
            )
        }
      }
    }

    @Test
    fun `Getting a personal timeline for a CRN without a NomsNumber returns OK with correct body`() {
      givenAUser { userEntity, jwt ->
        givenAnOffender(
          offenderDetailsConfigBlock = {
            withNomsNumber(null)
          },
        ) { offenderDetails, _ ->
          givenAnApplication(
            userEntity,
            crn = offenderDetails.otherIds.crn,
            submittedAt = OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres(),
          ) { application ->
            val domainEvents = domainEventFactory.produceAndPersistMultiple(2) {
              withCrn(offenderDetails.otherIds.crn)
              withApplicationId(application.id)
            }

            val personInfoResult = PersonInfoResult.Success.Full(
              crn = offenderDetails.otherIds.crn,
              offenderDetailSummary = offenderDetails,
              inmateDetail = null,
              tier = null,
            )

            val apArea = userEntity.apArea!!

            webTestClient.get()
              .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isOk
              .expectBody()
              .json(
                jsonMapper.writeValueAsString(
                  Cas1PersonalTimeline(
                    person = personTransformer.personInfoResultToPerson(personInfoResult),
                    applications = listOf(
                      Cas1ApplicationTimeline(
                        id = application.id,
                        createdAt = application.createdAt.toInstant(),
                        submittedAt = application.submittedAt?.toInstant(),
                        status = Cas1ApplicationStatus.started,
                        isOfflineApplication = false,
                        createdBy = ApprovedPremisesUser(
                          qualifications = emptyList(),
                          roles = emptyList(),
                          permissions = emptyList(),
                          apArea = ApArea(
                            id = apArea.id,
                            identifier = apArea.identifier,
                            name = apArea.name,
                          ),
                          service = "CAS1",
                          id = userEntity.id,
                          name = userEntity.name,
                          deliusUsername = userEntity.deliusUsername,
                          region = ProbationRegion(
                            id = userEntity.probationRegion.id,
                            name = userEntity.probationRegion.name,
                            hptEmail = userEntity.probationRegion.hptEmail,
                          ),
                          email = userEntity.email,
                          telephoneNumber = userEntity.telephoneNumber,
                          isActive = userEntity.isActive,
                          version = 993,
                          cruManagementArea = NamedId(
                            id = userEntity.cruManagementArea!!.id,
                            name = userEntity.cruManagementArea!!.name,
                          ),
                          cruManagementAreaDefault = NamedId(
                            id = apArea.defaultCruManagementArea.id,
                            name = apArea.defaultCruManagementArea.name,
                          ),
                          cruManagementAreaOverride = null,
                        ),
                        timelineEvents = listOf(
                          Cas1TimelineEvent(
                            type = Cas1TimelineEventType.applicationSubmitted,
                            id = domainEvents[0].id.toString(),
                            occurredAt = domainEvents[0].occurredAt.toInstant(),
                            content = "The application was submitted",
                            associatedUrls = listOf(
                              Cas1TimelineEventAssociatedUrl(
                                type = Cas1TimelineEventUrlType.application,
                                url = "http://frontend/applications/${application.id}",
                              ),
                            ),
                          ),
                          Cas1TimelineEvent(
                            type = Cas1TimelineEventType.applicationSubmitted,
                            id = domainEvents[1].id.toString(),
                            occurredAt = domainEvents[1].occurredAt.toInstant(),
                            content = "The application was submitted",
                            associatedUrls = listOf(
                              Cas1TimelineEventAssociatedUrl(
                                type = Cas1TimelineEventUrlType.application,
                                url = "http://frontend/applications/${application.id}",
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              )
          }
        }
      }
    }

    @Test
    fun `Getting a personal timeline for a CRN where the Offender is LAO, and the user does have LAO qualification returns OK with correct body`() {
      givenAUser(qualifications = listOf(UserQualification.LAO)) { _, jwt ->
        givenAnOffender(
          offenderDetailsConfigBlock = { withCurrentRestriction(true) },
        ) { offenderDetails, inmateDetails ->
          val personInfoResult = PersonInfoResult.Success.Full(
            crn = offenderDetails.otherIds.crn,
            offenderDetailSummary = offenderDetails,
            inmateDetail = inmateDetails,
            tier = null,
          )

          val offlineApplication = offlineApplicationEntityFactory.produceAndPersist {
            withCrn(offenderDetails.otherIds.crn)
          }

          val domainEvents = domainEventFactory.produceAndPersistMultiple(2) {
            withCrn(offenderDetails.otherIds.crn)
            withApplicationId(offlineApplication.id)
          }

          webTestClient.get()
            .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
            .header("Authorization", "Bearer $jwt")
            .exchange()
            .expectStatus()
            .isOk
            .expectBody()
            .json(
              jsonMapper.writeValueAsString(
                Cas1PersonalTimeline(
                  person = personTransformer.personInfoResultToPerson(personInfoResult),
                  applications = listOf(
                    Cas1ApplicationTimeline(
                      id = offlineApplication.id,
                      createdAt = offlineApplication.createdAt.toInstant(),
                      status = null,
                      isOfflineApplication = true,
                      createdBy = null,
                      submittedAt = offlineApplication.createdAt.toInstant(),
                      timelineEvents = listOf(
                        Cas1TimelineEvent(
                          type = Cas1TimelineEventType.applicationSubmitted,
                          id = domainEvents[0].id.toString(),
                          occurredAt = domainEvents[0].occurredAt.toInstant(),
                          content = "The application was submitted",
                          associatedUrls = listOf(
                            Cas1TimelineEventAssociatedUrl(
                              type = Cas1TimelineEventUrlType.application,
                              url = "http://frontend/applications/${offlineApplication.id}",
                            ),
                          ),
                        ),
                        Cas1TimelineEvent(
                          type = Cas1TimelineEventType.applicationSubmitted,
                          id = domainEvents[1].id.toString(),
                          occurredAt = domainEvents[1].occurredAt.toInstant(),
                          content = "The application was submitted",
                          associatedUrls = listOf(
                            Cas1TimelineEventAssociatedUrl(
                              type = Cas1TimelineEventUrlType.application,
                              url = "http://frontend/applications/${offlineApplication.id}",
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            )
        }
      }
    }

    @Test
    fun `Getting a personal timeline for a CRN where the Offender is LAO,but the user does not have LAO qualification returns OK with empty timeline`() {
      givenAUser { _, jwt ->
        givenAnOffender(
          offenderDetailsConfigBlock = { withCurrentRestriction(true) },
        ) { offenderDetails, _ ->
          val personInfoResult = PersonInfoResult.Success.Restricted(
            crn = offenderDetails.otherIds.crn,
            nomsNumber = offenderDetails.otherIds.nomsNumber!!,
            tier = null,
          )

          webTestClient.get()
            .uri("/cas1/people/${offenderDetails.otherIds.crn}/timeline")
            .header("Authorization", "Bearer $jwt")
            .exchange()
            .expectStatus()
            .isOk
            .expectBody()
            .json(
              jsonMapper.writeValueAsString(
                Cas1PersonalTimeline(
                  person = personTransformer.personInfoResultToPerson(personInfoResult),
                  applications = emptyList(),
                ),
              ),
            )
        }
      }
    }
  }

  @Nested
  inner class GetPersonRiskProfileTest {

    @Test
    fun `Getting a person risk profile for a CRN that does not exist returns 404 and alerts Sentry`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "NOT_FOUND_CRN"

      webTestClient.get()
        .uri("/cas1/people/$crn/risk-profile")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    @Test
    fun `Getting a person risk profile for a CRN without a JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/people/CRN/risk-profile")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Getting a person risk profile for a CRN returns OK with correct body`() {
      val caseDetail = CaseDetailFactory()
        .withMappaDetail(
          MappaDetailFactory()
            .withLevelDescription("Level1 MAPPA")
            .withCategoryDescription("CAT2")
            .produce(),
        )
        .withRegistrations(
          listOf(
            RegistrationFactory().withDescription("Arson").produce(),
            RegistrationFactory().withDescription("Weapon").produce(),

          ),
        )
        .produce()
      val roshRatings = RoshRatingsFactory().produce()
      val tier = Tier(tierScore = "A1", calculationId = UUID.randomUUID(), calculationDate = LocalDateTime.now(), changeReason = "Change Reason")
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      givenAnOffender { offenderDetails, _ ->
        val crn = offenderDetails.otherIds.crn
        caseRepository.saveAndFlush(
          CaseEntityFactory()
            .withCrn(crn)
            .withTierV2(
              TierFactory()
                .withTierScore("A1")
                .produce(),
            )
            .produce(),
        )
        apDeliusContextMockSuccessfulCaseDetailCall(crn, caseDetail)
        apAndOASysMockSuccessfulRoshRatingsCall(offenderDetails.otherIds.crn, roshRatings)
        hmppsTierMockSuccessfulTierCall(
          offenderDetails.otherIds.crn,
          tier,
        )

        val response = webTestClient.get()
          .uri("/cas1/people/${offenderDetails.otherIds.crn}/risk-profile")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
          .returnResult(PersonRisks::class.java)

        val personRisks = response.responseBody.blockFirst()!!

        assertThat(personRisks).isNotNull
        assertThat(personRisks.tier.value!!.level).isEqualTo("A1")
        assertThat(personRisks.roshRisks.value!!.overallRisk).isEqualTo("Low")
        assertThat(personRisks.mappa.value!!.level).isEqualTo("CAT CAT2/LEVEL Level1 MAPPA")
        assertThat(personRisks.flags.value!![0]).isEqualTo("Arson")
        assertThat(personRisks.flags.value[1]).isEqualTo("Weapon")
      }
    }
  }

  @Nested
  inner class GetCsraSummaries {
    @Test
    fun `Getting CSRA summaries for a CRN without a JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/people/CRN/csra-summaries")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Getting CSRA summaries for a CRN without the required role returns 403`() {
      val (_, jwt) = givenAUser()
      webTestClient.get()
        .uri("/cas1/people/CRN/csra-summaries")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `Getting CSRA summaries for a CRN returns OK with correct body`() {
      val csraSummaries = listOf(
        CsraSummary(
          bookingId = 123,
          classificationCode = null,
          assessmentCode = "CSR",
          assessmentSeq = 1,
          assessmentDate = LocalDate.now(),
          assessmentAgencyId = null,
          assessmentComment = "comment",
          cellSharingAlertFlag = true,
        ),
      )

      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      givenAnOffender { offenderDetails, _ ->
        prisonAPIMockSuccessfulCsraSummariesCall(offenderDetails.otherIds.nomsNumber!!, csraSummaries)

        webTestClient.get()
          .uri("/cas1/people/${offenderDetails.otherIds.crn}/csra-summaries")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
          .expectBody()
          .json(jsonMapper.writeValueAsString(csraSummaries))
      }
    }

    @Test
    fun `Getting CSRA summaries for a CRN where the Offender is LAO, and the user is LAO qualified with Delius restriction returns OK with correct body`() {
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

      val (user, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER), qualifications = listOf(UserQualification.LAO))
      val crn = "LAO_CRN_NON_QUALIFIED"
      val nomsNumber = "LAO_NOMS_NON_QUALIFIED"

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .withCurrentRestriction(true)
        .produce()

      val caseAccess = CaseAccessFactory()
        .withCrn(crn)
        .withUserExcluded(false)
        .withUserRestricted(true)
        .produce()

      apDeliusContextCaseSummariesMultipleCases(listOf(caseSummary))
      apDeliusContextUserAccessAddCase(listOf(caseAccess), user.deliusUsername)
      prisonAPIMockSuccessfulCsraSummariesCall(nomsNumber, csraSummaries)

      webTestClient.get()
        .uri("/cas1/people/$crn/csra-summaries")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .json(jsonMapper.writeValueAsString(csraSummaries))
    }

    @Test
    fun `Getting CSRA summaries for a CRN where the Offender is LAO, but the user does not have LAO qualification returns 403`() {
      val (user, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "LAO_CRN"
      val nomsNumber = "LAO_NOMS"

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .withCurrentRestriction(true)
        .produce()

      val caseAccess = CaseAccessFactory()
        .withCrn(crn)
        .withUserExcluded(false)
        .withUserRestricted(true)
        .produce()

      apDeliusContextCaseSummariesMultipleCases(listOf(caseSummary))
      apDeliusContextUserAccessAddCase(listOf(caseAccess), user.deliusUsername)

      webTestClient.get()
        .uri("/cas1/people/$crn/csra-summaries")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `Getting CSRA summaries for a CRN that does not exist returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "NOT_FOUND_CRN"

      apDeliusContextCaseSummariesEmptyResponseForCrn(crn)

      webTestClient.get()
        .uri("/cas1/people/$crn/csra-summaries")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    @Test
    fun `Getting CSRA summaries for a CRN where Prison API returns 404 returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      givenAnOffender { offenderDetails, _ ->
        prisonAPIMockNotFoundCsraSummariesCall(offenderDetails.otherIds.nomsNumber!!)

        webTestClient.get()
          .uri("/cas1/people/${offenderDetails.otherIds.crn}/csra-summaries")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }
  }

  @Nested
  inner class GetCsraHistory {
    @Test
    fun `Getting CSRA history for a CRN without a JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/people/CRN/csra-history")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Getting CSRA history for a CRN without the required role returns 403`() {
      val (_, jwt) = givenAUser()
      webTestClient.get()
        .uri("/cas1/people/CRN/csra-history")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `Getting CSRA history for a CRN returns OK with mapped body`() {
      val upstreamPage = 0
      val upstreamSize = 10
      val csraHistory = CsraHistory(
        content = listOf(
          CsraHistoryRecord(
            finalRating = "STANDARD",
            provisionalRating = "HIGH_GENERAL",
            finalReviewComment = "Final comment",
            finalRecordedDate = LocalDate.now(),
            provisionalReviewComment = "Provisional comment",
            provisionalRecordedDate = LocalDate.now().minusDays(1),
          ),
          CsraHistoryRecord(
            finalRating = null,
            provisionalRating = "HIGH_SPECIFIC",
            finalReviewComment = null,
            finalRecordedDate = null,
            provisionalReviewComment = "Provisional only comment",
            provisionalRecordedDate = LocalDate.now().minusDays(2),
          ),
        ),
        page = upstreamPage,
        size = upstreamSize,
        totalElements = 12L,
        totalPages = 1,
      )

      val expected = listOf(
        Cas1CsraHistoryEntryDto(
          assessmentDate = csraHistory.content[0].finalRecordedDate,
          classificationCode = "STANDARD",
          assessmentComment = "Final comment",
        ),
        Cas1CsraHistoryEntryDto(
          assessmentDate = csraHistory.content[1].provisionalRecordedDate,
          classificationCode = "HIGH_SPECIFIC",
          assessmentComment = csraHistory.content[1].provisionalReviewComment,
        ),
      )

      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      givenAnOffender { offenderDetails, _ ->
        createCaseForCrnAndNoms(offenderDetails.otherIds.crn, offenderDetails.otherIds.nomsNumber!!)
        csraApiMockSuccessfulCsraHistoryCall(offenderDetails.otherIds.nomsNumber!!, upstreamPage, upstreamSize, csraHistory)

        val result = webTestClient.get()
          .uri("/cas1/people/${offenderDetails.otherIds.crn}/csra-history")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsListOfObjects<Cas1CsraHistoryEntryDto>()

        assertThat(result).isEqualTo(expected)
      }
    }

    @Test
    fun `Getting CSRA history for a CRN where the Offender is LAO, and the user is LAO qualified with Delius restriction returns OK`() {
      val upstreamPage = 0
      val upstreamSize = 10
      val csraHistory = CsraHistory(content = emptyList(), page = upstreamPage, size = upstreamSize, totalElements = 0L, totalPages = 0)

      val (user, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER), qualifications = listOf(UserQualification.LAO))
      val crn = "LAO_CRN"
      val nomsNumber = "LAO_NOMS"

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .withCurrentRestriction(true)
        .produce()

      val caseAccess = CaseAccessFactory()
        .withCrn(crn)
        .withUserExcluded(false)
        .withUserRestricted(true)
        .produce()

      apDeliusContextCaseSummariesMultipleCases(listOf(caseSummary))
      apDeliusContextUserAccessAddCase(listOf(caseAccess), user.deliusUsername)
      createCaseForCrnAndNoms(crn, nomsNumber)
      csraApiMockSuccessfulCsraHistoryCall(nomsNumber, upstreamPage, upstreamSize, csraHistory)

      webTestClient.get()
        .uri("/cas1/people/$crn/csra-history")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
    }

    @Test
    fun `Getting CSRA history for a CRN where the Offender is LAO and user is not LAO qualified returns OK`() {
      val upstreamPage = 0
      val upstreamSize = 10
      val csraHistory = CsraHistory(content = emptyList(), page = upstreamPage, size = upstreamSize, totalElements = 0L, totalPages = 0)

      val (user, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "LAO_CRN"
      val nomsNumber = "LAO_NOMS"

      val caseSummary = CaseSummaryFactory()
        .withCrn(crn)
        .withNomsId(nomsNumber)
        .withCurrentRestriction(true)
        .produce()

      val caseAccess = CaseAccessFactory()
        .withCrn(crn)
        .withUserExcluded(false)
        .withUserRestricted(true)
        .produce()

      apDeliusContextCaseSummariesMultipleCases(listOf(caseSummary))
      apDeliusContextUserAccessAddCase(listOf(caseAccess), user.deliusUsername)
      createCaseForCrnAndNoms(crn, nomsNumber)
      csraApiMockSuccessfulCsraHistoryCall(nomsNumber, upstreamPage, upstreamSize, csraHistory)

      webTestClient.get()
        .uri("/cas1/people/$crn/csra-history")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
    }

    @Test
    fun `Getting CSRA history for a CRN that does not exist returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "NOT_FOUND_CRN"

      apDeliusContextCaseSummariesEmptyResponseForCrn(crn)

      webTestClient.get()
        .uri("/cas1/people/$crn/csra-history")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    @Test
    fun `Getting CSRA history for a CRN where CSRA API returns 404 returns 404`() {
      val upstreamPage = 0
      val upstreamSize = 10
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      givenAnOffender { offenderDetails, _ ->
        createCaseForCrnAndNoms(offenderDetails.otherIds.crn, offenderDetails.otherIds.nomsNumber!!)
        csraApiMockNotFoundCsraHistoryCall(offenderDetails.otherIds.nomsNumber!!, upstreamPage, upstreamSize)

        webTestClient.get()
          .uri("/cas1/people/${offenderDetails.otherIds.crn}/csra-history")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }

    private fun createCaseForCrnAndNoms(crn: String, nomsNumber: String): CaseEntity = caseRepository.saveAndFlush(
      CaseEntityFactory()
        .withCrn(crn)
        .withNomsNumber(nomsNumber)
        .withName("name")
        .produce(),
    )
  }

  @Nested
  inner class GetOffenderSmokerStatus {

    @ParameterizedTest
    @CsvSource("Y,smoker", "N,nonSmoker", "V,vaper")
    fun `Getting smoker status for a CRN returns 200 with the smoker status`(smoker: String, expectedStatus: String) {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val existingCase = createCaseWithNomsNumber()
      val nomsNumber = existingCase.nomsNumber!!

      prisonerSearchAPIMockSuccessfulPrisonerCall(
        nomsNumber,
        PrisonerFactory().withPrisonId("MDI").withPrisonName("Moorland").withSmoker(smoker).produce(),
      )

      webTestClient.get()
        .uri("/cas1/people/${existingCase.crn}/smoker-status")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .json("""{"status":"$expectedStatus"}""")

      prisonerSearchAPIVerifyPrisonerCalls(nomsNumber, 1)
    }

    @Test
    fun `Getting smoker status for a CRN that does not exist returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))

      webTestClient.get()
        .uri("/cas1/people/NOT_FOUND_CRN/smoker-status")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    @Test
    fun `Getting smoker status for a CRN where Prisoner Search returns 404 returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val existingCase = createCaseWithNomsNumber()

      prisonerSearchAPIMockNotFoundPrisonerCall(existingCase.nomsNumber!!)

      webTestClient.get()
        .uri("/cas1/people/${existingCase.crn}/smoker-status")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    private fun createCaseWithNomsNumber(): CaseEntity {
      val (offenderDetails, _) = givenAnOffender()
      return createCaseForCrnAndNoms(offenderDetails.otherIds.crn, offenderDetails.otherIds.nomsNumber!!)
    }

    private fun createCaseForCrnAndNoms(crn: String, nomsNumber: String): CaseEntity = caseRepository.saveAndFlush(
      CaseEntityFactory()
        .withCrn(crn)
        .withNomsNumber(nomsNumber)
        .withName("name")
        .produce(),
    )
  }

  @Nested
  inner class GetOffenderCaseDetail {
    private val splitParam = "---------------------------------------------------------" + System.lineSeparator()

    @Test
    fun `Getting case detail for a CRN without a JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/people/CRN/case-detail")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Getting case detail for a CRN returns 200`() {
      givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER)) { userEntity, jwt ->
        val crn = "CRN"

        val note1 = "Comment added by User A on 01/01/2026 at 10:00${System.lineSeparator()}First note"
        val note2 = "Comment added by User B on 02/01/2026 at 11:00${System.lineSeparator()}Second note"
        val note3 = "Third note without header"

        val riskNotes = listOf(note1, note2, note3).joinToString(separator = splitParam)

        val caseDetail = CaseDetailFactory()
          .withCase(
            CaseSummaryFactory()
              .withCrn(crn)
              .withNomsId("NOMS123")
              .withPnc("PNC123")
              .withName(
                NameFactory()
                  .withForename("Forename")
                  .withSurname("Surname")
                  .withMiddleNames(listOf("Middle1", "Middle2"))
                  .produce(),
              )
              .withDateOfBirth(LocalDate.of(1990, 1, 1))
              .withGender("Male")
              .withProfile(
                ProfileFactory()
                  .withEthnicity("Ethnicity")
                  .withGenderIdentity("Gender Identity")
                  .withNationality("Nationality")
                  .withReligion("Religion")
                  .produce(),
              )
              .withCurrentExclusion(true)
              .withCurrentRestriction(true)
              .produce(),
          )
          .withOffences(
            listOf(
              CaseDetailOffenceFactory()
                .withId("OFF1")
                .withDescription("Offence Description")
                .withMainCategoryDescription("Main Category")
                .withSubCategoryDescription("Sub Category")
                .withDate(LocalDate.of(2023, 1, 1))
                .withMain(true)
                .withEventNumber("1")
                .produce(),
            ),
          )
          .withRegistrations(
            listOf(
              RegistrationFactory()
                .withDescription("Registration Description")
                .withRiskNotes(riskNotes)
                .withRiskFlagGroupDescription("Registration Risk Flag Group")
                .produce(),
            ),
          )
          .withMappaDetail(
            MappaDetailFactory()
              .withLevelDescription("Level 1")
              .withCategoryDescription("Category 1")
              .produce(),
          )
          .withSentences(
            listOf(
              SentenceFactory()
                .withTypeDescription("Sentence Type")
                .withStartDate(LocalDate.of(2023, 2, 1))
                .withEndDate(LocalDate.of(2024, 2, 1))
                .withEventNumber("1")
                .produce(),
            ),
          )
          .withPersonalContacts(
            listOf(
              PersonalContactFactory()
                .withName(Name("John", "Doe", mutableListOf("Middle", "Name")))
                .withRelationship("Brother")
                .withRelationshipType(RelationshipType("PERSONAL", "Family contact"))
                .withTelephoneNumber("01234567890")
                .withMobileNumber("09876543210")
                .withAddress(
                  Address(
                    buildingName = "Building Name",
                    addressNumber = "1",
                    streetName = "The street",
                    district = "The district",
                    town = "The town",
                    county = "The county",
                    postcode = "ABC 123",
                  ),
                )
                .produce(),
              PersonalContactFactory()
                .withName(Name("Jane", "Doe"))
                .withRelationship("Sister")
                .withRelationshipType(RelationshipType("FAMILY", "Sibling contact"))
                .produce(),
            ),
          )
          .produce()

        apDeliusContextMockSuccessfulCaseDetailCall(crn, caseDetail)

        val response = webTestClient.get()
          .uri("/cas1/people/$crn/case-detail")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
          .bodyAsObject<CaseDetail>()

        assertThat(response.case.crn).isEqualTo(crn)
        assertThat(response.case.nomsId).isEqualTo("NOMS123")
        assertThat(response.case.pnc).isEqualTo("PNC123")
        assertThat(response.case.name.forename).isEqualTo("Forename")
        assertThat(response.case.name.surname).isEqualTo("Surname")
        assertThat(response.case.name.middleNames).isEqualTo(listOf("Middle1", "Middle2"))
        assertThat(response.case.dateOfBirth).isEqualTo(LocalDate.of(1990, 1, 1))
        assertThat(response.case.gender).isEqualTo("Male")
        assertThat(response.case.profile!!.ethnicity).isEqualTo("Ethnicity")
        assertThat(response.case.profile.genderIdentity).isEqualTo("Gender Identity")
        assertThat(response.case.profile.nationality).isEqualTo("Nationality")
        assertThat(response.case.profile.religion).isEqualTo("Religion")
        assertThat(response.case.currentExclusion).isEqualTo(true)
        assertThat(response.case.currentRestriction).isEqualTo(true)
        assertThat(response.offences[0].id).isEqualTo("OFF1")
        assertThat(response.offences[0].description).isEqualTo("Offence Description")
        assertThat(response.offences[0].mainCategoryDescription).isEqualTo("Main Category")
        assertThat(response.offences[0].subCategoryDescription).isEqualTo("Sub Category")
        assertThat(response.offences[0].date).isEqualTo(LocalDate.of(2023, 1, 1))
        assertThat(response.offences[0].main).isEqualTo(true)
        assertThat(response.offences[0].eventNumber).isEqualTo("1")
        assertThat(response.registrations[0].description).isEqualTo("Registration Description")
        assertThat(response.registrations[0].riskNotes).isNull()
        assertThat(response.registrations[0].riskNotesDetail[0].note).isEqualTo("Third note without header")
        assertThat(response.registrations[0].riskNotesDetail[0].date).isNull()
        assertThat(response.registrations[0].riskNotesDetail[1].note).isEqualTo("Second note")
        assertThat(response.registrations[0].riskNotesDetail[1].date).isEqualTo(LocalDate.of(2026, 1, 2))
        assertThat(response.registrations[0].riskNotesDetail[2].note).isEqualTo("First note")
        assertThat(response.registrations[0].riskNotesDetail[2].date).isEqualTo(LocalDate.of(2026, 1, 1))
        assertThat(response.registrations[0].riskFlagGroupDescription).isEqualTo("Registration Risk Flag Group")
        assertThat(response.mappaDetail!!.levelDescription).isEqualTo("Level 1")
        assertThat(response.mappaDetail.categoryDescription).isEqualTo("Category 1")
        assertThat(response.sentences[0].typeDescription).isEqualTo("Sentence Type")
        assertThat(response.sentences[0].startDate).isEqualTo(LocalDate.of(2023, 2, 1))
        assertThat(response.sentences[0].endDate).isEqualTo(LocalDate.of(2024, 2, 1))
        assertThat(response.sentences[0].eventNumber).isEqualTo("1")
        assertThat(response.personalContacts[0].name.forename).isEqualTo("John")
        assertThat(response.personalContacts[0].name.surname).isEqualTo("Doe")
        assertThat(response.personalContacts[0].name.middleNames).isEqualTo(listOf("Middle", "Name"))
        assertThat(response.personalContacts[0].relationship).isEqualTo("Brother")
        assertThat(response.personalContacts[0].relationshipType.code).isEqualTo("PERSONAL")
        assertThat(response.personalContacts[0].relationshipType.description).isEqualTo("Family contact")
        assertThat(response.personalContacts[0].telephoneNumber).isEqualTo("01234567890")
        assertThat(response.personalContacts[0].mobileNumber).isEqualTo("09876543210")
        assertThat(response.personalContacts[0].address!!.buildingName).isEqualTo("Building Name")
        assertThat(response.personalContacts[0].address!!.addressNumber).isEqualTo("1")
        assertThat(response.personalContacts[0].address!!.streetName).isEqualTo("The street")
        assertThat(response.personalContacts[0].address!!.district).isEqualTo("The district")
        assertThat(response.personalContacts[0].address!!.town).isEqualTo("The town")
        assertThat(response.personalContacts[0].address!!.county).isEqualTo("The county")
        assertThat(response.personalContacts[0].address!!.postcode).isEqualTo("ABC 123")
        assertThat(response.personalContacts[1].name.forename).isEqualTo("Jane")
        assertThat(response.personalContacts[1].name.surname).isEqualTo("Doe")
        assertThat(response.personalContacts[1].name.middleNames).isEmpty()
        assertThat(response.personalContacts[1].relationship).isEqualTo("Sister")
        assertThat(response.personalContacts[1].relationshipType.code).isEqualTo("FAMILY")
        assertThat(response.personalContacts[1].relationshipType.description).isEqualTo("Sibling contact")
        assertThat(response.personalContacts[1].telephoneNumber).isNull()
        assertThat(response.personalContacts[1].mobileNumber).isNull()
        assertThat(response.personalContacts[1].address).isNull()
      }
    }

    @Test
    fun `Getting case detail for a CRN that does not exist returns 404`() {
      givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER)) { _, jwt ->
        val crn = "CRN"

        apDeliusContextMockUnsuccesfullCaseDetailCall(crn, 404)

        webTestClient.get()
          .uri("/cas1/people/$crn/case-detail")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isNotFound
      }
    }
  }

  @Nested
  inner class GetOffenderDietAndAllergyDetails {
    @Test
    fun `Getting diet and allergy details for a CRN without a JWT returns 401`() {
      webTestClient.get()
        .uri("/cas1/people/CRN/diet-and-allergy-details")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Getting diet and allergy details for a CRN returns 200`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))

      val crn = "CRN99"
      val nomsNumber = "NOMS99"

      val existingCase = CaseEntityFactory().withCrn(crn).withNomsNumber(nomsNumber).withName("name").produce()
      caseRepository.saveAndFlush(existingCase)

      val response = DietAndAllergyResponseFactory()
        .withDietAndAllergy(
          DietAndAllergyDtoFactory()
            .withFoodAllergies(
              ValueWithMetadata(
                data = listOf(DietaryItemDtoFactory().produce()),
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withMedicalDietaryRequirements(
              ValueWithMetadata(
                data = listOf(DietaryItemDtoFactory().withValue(CodeDescriptionDto(id = "2", code = "VEG", description = "Vegetarian")).produce()),
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withPersonalisedDietaryRequirements(
              ValueWithMetadata(
                data = listOf(DietaryItemDtoFactory().withValue(CodeDescriptionDto(id = "3", code = "HAL", description = "Halal")).produce()),
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withCateringInstructions(
              ValueWithMetadata(
                data = "No nuts",
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withTopLevelLocation("MDI")
            .withLastAdmissionDate(LocalDate.now())
            .produce(),
        )
        .produce()

      healthAndMedicationMockSuccessfulDietAndAllergyCall(nomsNumber, response)

      val result = webTestClient.get()
        .uri("/cas1/people/$crn/diet-and-allergy-details")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
        .bodyAsObject<DietAndAllergyResponse>()

      val dietAndAllergy = result.dietAndAllergy!!
      val expectedDietAndAllergy = response.dietAndAllergy!!

      assertThat(dietAndAllergy.foodAllergies!!.data!![0].comment).isEqualTo(expectedDietAndAllergy.foodAllergies!!.data!![0].comment)
      assertThat(dietAndAllergy.foodAllergies.data[0].value.id).isEqualTo(expectedDietAndAllergy.foodAllergies.data[0].value.id)
      assertThat(dietAndAllergy.foodAllergies.data[0].value.code).isEqualTo(expectedDietAndAllergy.foodAllergies.data[0].value.code)
      assertThat(dietAndAllergy.foodAllergies.data[0].value.description).isEqualTo(expectedDietAndAllergy.foodAllergies.data[0].value.description)
      assertThat(dietAndAllergy.medicalDietaryRequirements!!.data!![0].value.code).isEqualTo("VEG")
      assertThat(dietAndAllergy.medicalDietaryRequirements.data[0].value.description).isEqualTo("Vegetarian")
      assertThat(dietAndAllergy.personalisedDietaryRequirements!!.data!![0].value.code).isEqualTo("HAL")
      assertThat(dietAndAllergy.personalisedDietaryRequirements.data[0].value.description).isEqualTo("Halal")
      assertThat(dietAndAllergy.cateringInstructions!!.data).isEqualTo("No nuts")
      assertThat(dietAndAllergy.topLevelLocation).isEqualTo("MDI")
      assertThat(dietAndAllergy.lastAdmissionDate).isEqualTo(expectedDietAndAllergy.lastAdmissionDate)
    }

    @Test
    fun `Getting diet and allergy details for a CRN returns 200 with empty diet and allergy details`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))

      val crn = "CRN99"
      val nomsNumber = "NOMS99"

      val existingCase = CaseEntityFactory().withCrn(crn).withNomsNumber(nomsNumber).withName("name").produce()
      caseRepository.saveAndFlush(existingCase)

      val response = DietAndAllergyResponseFactory()
        .withDietAndAllergy(
          DietAndAllergyDtoFactory()
            .withFoodAllergies(
              ValueWithMetadata(
                data = listOf(DietaryItemDtoFactory().produce()),
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withMedicalDietaryRequirements(
              ValueWithMetadata(
                data = listOf(DietaryItemDtoFactory().withValue(CodeDescriptionDto(id = "2", code = "VEG", description = "Vegetarian")).produce()),
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withPersonalisedDietaryRequirements(
              ValueWithMetadata(
                data = listOf(DietaryItemDtoFactory().withValue(CodeDescriptionDto(id = "3", code = "HAL", description = "Halal")).produce()),
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withCateringInstructions(
              ValueWithMetadata(
                data = "No nuts",
                lastModifiedAt = OffsetDateTime.now(),
                lastModifiedBy = "user1",
                lastModifiedPrisonId = "MDI",
              ),
            )
            .withTopLevelLocation("MDI")
            .withLastAdmissionDate(LocalDate.now())
            .produce(),
        )
        .produce()

      healthAndMedicationMockSuccessfulDietAndAllergyCall(nomsNumber, response)

      webTestClient.get()
        .uri("/cas1/people/$crn/diet-and-allergy-details")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .json(jsonMapper.writeValueAsString(response))
    }

    @Test
    fun `Getting diet and allergy details for a CRN that does not exist returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "NOT_FOUND_CRN_DIET"

      webTestClient.get()
        .uri("/cas1/people/$crn/diet-and-allergy-details")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    @Test
    fun `Getting diet and allergy details for a CRN where Health and Medication API returns 404 returns 404`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "CRN404"
      val nomsNumber = "NOMS404"

      val existingCase = CaseEntityFactory().withCrn(crn).withNomsNumber(nomsNumber).withName("name").produce()
      caseRepository.saveAndFlush(existingCase)

      healthAndMedicationMockNotFoundDietAndAllergyCall(nomsNumber)

      webTestClient.get()
        .uri("/cas1/people/$crn/diet-and-allergy-details")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isNotFound
    }

    @Test
    fun `Getting diet and allergy details for a CRN where Health and Medication API returns 403 returns 403`() {
      val (_, jwt) = givenAUser(roles = listOf(UserRole.CAS1_FUTURE_MANAGER))
      val crn = "CRN403"
      val nomsNumber = "NOMS403"

      val existingCase = CaseEntityFactory().withCrn(crn).withNomsNumber(nomsNumber).withName("name").produce()
      caseRepository.saveAndFlush(existingCase)

      healthAndMedicationMockForbiddenDietAndAllergyCall(nomsNumber)

      webTestClient.get()
        .uri("/cas1/people/$crn/diet-and-allergy-details")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }
  }
}
