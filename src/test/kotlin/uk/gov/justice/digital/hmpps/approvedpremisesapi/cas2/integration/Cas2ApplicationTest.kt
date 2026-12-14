package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.NullNode
import com.ninjasquad.springmockk.MockkSpyBean
import io.mockk.clearMocks
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.test.web.reactive.server.returnResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ServiceName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.UpdateApplicationType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.givens.givenASubmittedCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.givens.givenAnUnsubmittedCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ApplicationSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2CohortDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2PersonSummaryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2StatusUpdate
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.NewCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.UpdateCas2Application
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseAccessFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.CaseSummaryFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas2v2Assessor
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas2v2DeliusUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas2v2NomisUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas2v2PomUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnOffender
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextCaseSummariesEmptyResponseForCrn
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextCaseSummariesErrorResponse
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextCaseSummariesSingleCase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextUserAccessSingleCase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.httpmocks.apDeliusContextVerifyUserAccessCalls
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.bodyAsListOfObjects
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomDateAfter
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomDateBefore
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomDateTimeBefore
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringUpperCase
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.sign

class Cas2ApplicationTest : IntegrationTestBase() {

  @MockkSpyBean
  lateinit var realApplicationRepository: ApplicationRepository

  val schema = """
        {
          "${"\$schema"}": "https://json-schema.org/draft/2020-12/schema",
          "${"\$id"}": "https://example.com/product.schema.json",
          "title": "Thing",
          "description": "A thing",
          "type": "object",
          "properties": {
            "thingId": {
              "description": "The unique identifier for a thing",
              "type": "integer"
            }
          },
          "required": [ "thingId" ]
        }
        """

  val data = """
          {
             "thingId": 123
          }
          """

  @AfterEach
  fun afterEach() {
    // SpringMockK does not correctly clear mocks for @MockkSpyBeans that are also a @Repository, causing mocked behaviour
    // in one test to show up in another (see https://github.com/Ninja-Squad/springmockk/issues/85)
    // Manually clearing after each test seems to fix this.
    clearMocks(realApplicationRepository)
  }

  @Nested
  inner class ControlsOnExternalUsers {
    @ParameterizedTest
    @ValueSource(strings = ["ROLE_CAS2_ASSESSOR", "ROLE_CAS2_MI"])
    fun `creating a cas2v2 application is forbidden to external users based on role`(role: String) {
      val jwt = jwtAuthHelper.createClientCredentialsJwt(
        username = "username",
        authSource = "nomis",
        roles = listOf(role),
      )

      webTestClient.post()
        .uri("/cas2/applications")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @ParameterizedTest
    @ValueSource(strings = ["ROLE_CAS2_ASSESSOR", "ROLE_CAS2_MI"])
    fun `updating a cas2v2 application is forbidden to external users based on role`(role: String) {
      val jwt = jwtAuthHelper.createClientCredentialsJwt(
        username = "username",
        authSource = "nomis",
        roles = listOf(role),
      )

      webTestClient.put()
        .uri("/cas2/applications/66911cf0-75b1-4361-84bd-501b176fd4fd")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `viewing list of cas2v2 applications is forbidden to external users based on role`() {
      val jwt = jwtAuthHelper.createClientCredentialsJwt(
        username = "username",
        authSource = "nomis",
        roles = listOf("ROLE_CAS2_ASSESSOR"),
      )

      webTestClient.get()
        .uri("/cas2/applications")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `viewing a cas2v2 application is forbidden to external users based on role`() {
      val jwt = jwtAuthHelper.createClientCredentialsJwt(
        username = "username",
        authSource = "nomis",
        roles = listOf("ROLE_CAS2_ASSESSOR"),
      )

      webTestClient.get()
        .uri("/cas2/applications/66911cf0-75b1-4361-84bd-501b176fd4")
        .header("Authorization", "Bearer $jwt")
        .exchange()
        .expectStatus()
        .isForbidden
    }
  }

  @Nested
  inner class MissingJwt {
    @Test
    fun `Get all cas2v2 applications without JWT returns 401`() {
      webTestClient.get()
        .uri("/cas2/applications")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Get single cas2v2 application without JWT returns 401`() {
      webTestClient.get()
        .uri("/cas2/applications/9b785e59-b85c-4be0-b271-d9ac287684b6")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `Create new cas2v2 application without JWT returns 401`() {
      webTestClient.post()
        .uri("/cas2/applications")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }
  }

  @Nested
  inner class GetToIndex {

    @Test
    fun `return unexpired cas2v2 applications as a delius user when applications GET is requested`() {
      givenACas2v2DeliusUser { deliusUserEntity, jwt ->
        returnsCas2v2UnexpiredApplications(deliusUserEntity, jwt)
      }
    }

    @Test
    fun `return unexpired cas2v2 applications as a nomis user when applications GET is requested`() {
      givenACas2v2DeliusUser { deliusUserEntity, jwt ->
        returnsCas2v2UnexpiredApplications(deliusUserEntity, jwt)
      }
    }

    private fun returnsCas2v2UnexpiredApplications(userEntity: Cas2UserEntity, jwt: String) {
      val unexpiredSubset = setOf(
        Cas2AssessmentStatus.MORE_INFO_REQUESTED,
        Cas2AssessmentStatus.AWAITING_DECISION,
        Cas2AssessmentStatus.ON_WAITING_LIST,
        Cas2AssessmentStatus.PLACE_OFFERED,
        Cas2AssessmentStatus.OFFER_DECLINED,
        Cas2AssessmentStatus.OFFER_ACCEPTED,
      )

      val expiredSubset = setOf(
        Cas2AssessmentStatus.WITHDRAWN,
        Cas2AssessmentStatus.CANCELLED,
        Cas2AssessmentStatus.AWAITING_ARRIVAL,
      )

      fun unexpiredDateTime() = OffsetDateTime.now().randomDateTimeBefore(32)
      fun expiredDateTime() = unexpiredDateTime().minusDays(33)

      val unexpiredApplicationIds = mutableSetOf<UUID>()
      val expiredApplicationIds = mutableSetOf<UUID>()

      givenAnOffender { offenderDetails, _ ->
        repeat(2) {
          unexpiredApplicationIds.add(
            givenAnUnsubmittedCas2Application(
              createdBy = userEntity,
              crn = offenderDetails.otherIds.crn,
            )
              .id,
          )
        }

        unexpiredSubset.union(expiredSubset).forEach { statusName ->
          val application = givenASubmittedCas2Application(
            createdBy = userEntity,
            crn = offenderDetails.otherIds.crn,
            latestStatus = statusName,
            latestStatusSet = unexpiredDateTime(),
          )
          unexpiredApplicationIds.add(application.id)
        }

        unexpiredSubset.forEach { statusName ->
          val application = givenASubmittedCas2Application(
            createdBy = userEntity,
            crn = offenderDetails.otherIds.crn,
            latestStatus = statusName,
            latestStatusSet = unexpiredDateTime(),
          )
          unexpiredApplicationIds.add(application.id)
        }

        expiredSubset.forEach { statusName ->
          val application = givenASubmittedCas2Application(
            createdBy = userEntity,
            crn = offenderDetails.otherIds.crn,
            latestStatus = statusName,
            latestStatusSet = expiredDateTime(),
          )
          expiredApplicationIds.add(application.id)
        }

        val rawResponseBody = webTestClient.get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2v2.value)
          .exchange()
          .expectStatus()
          .isOk
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val responseBody =
          jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

        val returnedApplicationIds = responseBody.map { it.id }.toSet()

        assertThat(returnedApplicationIds).isEqualTo(unexpiredApplicationIds)
      }
    }

    @Test
    fun `Get all cas2v2 applications a POM user, POM user returns 200 with correct body`() {
      givenACas2v2DeliusUser { deliusUserEntity, jwt ->
        givenACas2v2PomUser { otherPomUser, _ ->
          getAllCas2v2applications(deliusUserEntity, otherPomUser, jwt)
        }
      }
    }

    @Test
    fun `Get all cas2v2 applications a POM user, Delius user returns 200 with correct body`() {
      givenACas2v2DeliusUser { deliusUserEntity, jwt ->
        givenACas2v2DeliusUser { otherDeliusUser, _ ->
          getAllCas2v2applications(deliusUserEntity, otherDeliusUser, jwt)
        }
      }
    }

    @Test
    fun `Get all cas2v2 applications a Delius user, POM user returns 200 with correct body`() {
      givenACas2v2DeliusUser { deliusUser, jwt ->
        givenACas2v2PomUser { otherPomUser, _ ->
          getAllCas2v2applications(deliusUser, otherPomUser, jwt)
        }
      }
    }

    @Test
    fun `Get all cas2v2 applications a Delius user, Delius user returns 200 with correct body`() {
      givenACas2v2DeliusUser { deliusUser, jwt ->
        givenACas2v2DeliusUser { otherDeliusUser, _ ->
          getAllCas2v2applications(deliusUser, otherDeliusUser, jwt)
        }
      }
    }

    private fun getAllCas2v2applications(userEntity: Cas2UserEntity, otherUser: Cas2UserEntity, jwt: String) {
      givenAnOffender { offenderDetails, _ ->

        // abandoned application
        val abandonedApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
          withCreatedByUser(userEntity)
          withCrn(offenderDetails.otherIds.crn)
          withData("{}")
          withCreatedAt(OffsetDateTime.parse("2024-01-03T16:10:00+01:00"))
          withAbandonedAt(OffsetDateTime.now())
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
        }

        // unsubmitted application
        val firstApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
          withCreatedByUser(userEntity)
          withCrn(offenderDetails.otherIds.crn)
          withData("{}")
          withCreatedAt(OffsetDateTime.parse("2024-01-03T16:10:00+01:00"))
          withHdcEligibilityDate(LocalDate.now().plusMonths(3))
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
        }

        // submitted application, CRD >= today so should be returned
        val secondApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
          withCreatedByUser(userEntity)
          withCrn(offenderDetails.otherIds.crn)
          withData("{}")
          withCreatedAt(OffsetDateTime.parse("2024-02-29T09:00:00+01:00"))
          withSubmittedAt(OffsetDateTime.now())
          withConditionalReleaseDate(LocalDate.now())
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
        }

        // submitted application, CRD = yesterday, so should not be returned
        val thirdApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
          withCreatedByUser(userEntity)
          withCrn(offenderDetails.otherIds.crn)
          withData("{}")
          withCreatedAt(OffsetDateTime.parse("2024-02-29T09:00:00+01:00"))
          withSubmittedAt(OffsetDateTime.now())
          withConditionalReleaseDate(LocalDate.now().minusDays(1))
          withCohort(Cas2Cohort.HDC)
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
        }

        val statusUpdate = cas2StatusUpdateEntityFactory.produceAndPersist {
          withLabel("More information requested")
          withApplication(secondApplicationEntity)
          withAssessor(
            cas2UserEntityFactory.produceAndPersist {
              withUserType(Cas2UserType.EXTERNAL)
              withServiceOrigin(Cas2ServiceOrigin.BAIL)
            },
          )
        }

        val otherCas2ApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
          withCreatedByUser(otherUser)
          withCrn(offenderDetails.otherIds.crn)
          withData("{}")
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
        }

        val rawResponseBody = webTestClient.get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2v2.value)
          .exchange()
          .expectStatus()
          .isOk
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val responseBody =
          jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

        // check transformers were able to return all fields
        assertThat(responseBody).anyMatch {
          firstApplicationEntity.id == it.id &&
            firstApplicationEntity.crn == it.crn &&
            firstApplicationEntity.nomsNumber == it.nomsNumber &&
            it.personSummary == Cas2PersonSummaryDto.Found(
              firstApplicationEntity.crn,
              "${offenderDetails.firstName} ${offenderDetails.surname}",
            ) &&
            firstApplicationEntity.createdAt.toInstant() == it.createdAt &&
            firstApplicationEntity.createdByUser.id == it.createdByUserId &&
            firstApplicationEntity.submittedAt?.toInstant() == it.submittedAt &&
            firstApplicationEntity.hdcEligibilityDate == it.hdcEligibilityDate &&
            firstApplicationEntity.createdByUser.name == it.createdByUserName
        }

        assertThat(responseBody).noneMatch {
          thirdApplicationEntity.id == it.id
        }

        assertThat(responseBody).noneMatch {
          otherCas2ApplicationEntity.id == it.id
        }

        assertThat(responseBody).noneMatch {
          abandonedApplicationEntity.id == it.id
        }

        assertThat(responseBody[0].createdAt)
          .isEqualTo(secondApplicationEntity.createdAt.toInstant())

        assertThat(responseBody[0].latestStatusUpdate!!.label)
          .isEqualTo(statusUpdate.label)

        assertThat(responseBody[1].createdAt)
          .isEqualTo(firstApplicationEntity.createdAt.toInstant())
      }
    }

    @Test
    fun `Get all applications returns 200 with applicationOrigin`() {
      givenACas2v2DeliusUser { userEntity, jwt ->
        givenACas2v2PomUser { _, _ ->
          givenAnOffender { offenderDetails, _ ->

            val courtBailApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
              withCreatedByUser(userEntity)
              withCrn(offenderDetails.otherIds.crn)
              withData("{}")
              withCreatedAt(OffsetDateTime.parse("2024-01-03T16:10:00+01:00"))
              withApplicationOrigin(ApplicationOrigin.courtBail)
              withServiceOrigin(Cas2ServiceOrigin.BAIL)
            }

            val prisonBailApplicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
              withCreatedByUser(userEntity)
              withCrn(offenderDetails.otherIds.crn)
              withData("{}")
              withCreatedAt(OffsetDateTime.parse("2024-01-03T16:10:00+01:00"))
              withApplicationOrigin(ApplicationOrigin.prisonBail)
              withServiceOrigin(Cas2ServiceOrigin.BAIL)
            }

            // this application will not be selected as it is not a BAIL app
            cas2ApplicationEntityFactory.produceAndPersist {
              withCreatedByUser(userEntity)
              withCrn(offenderDetails.otherIds.crn)
              withData("{}")
              withCreatedAt(OffsetDateTime.parse("2024-02-29T09:00:00+01:00"))
              withSubmittedAt(OffsetDateTime.now())
            }

            val rawResponseBody = webTestClient.get()
              .uri("/cas2/applications")
              .header("Authorization", "Bearer $jwt")
              .header("X-Service-Name", ServiceName.cas2.value)
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val responseBody =
              jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

            assertThat(responseBody.count()).isEqualTo(2)
            assertThat(responseBody).anyMatch {
              courtBailApplicationEntity.applicationOrigin == it.applicationOrigin
            }

            assertThat(responseBody).anyMatch {
              prisonBailApplicationEntity.applicationOrigin == it.applicationOrigin
            }
          }
        }
      }
    }

    @Test
    fun `Get all cas2v2 applications as POM user with pagination returns 200 with correct body and header`() {
      givenACas2v2DeliusUser { deliusUserEntity, jwt ->
        getAllApplications(deliusUserEntity, jwt)
      }
    }

    @Test
    fun `Get all cas2v2 applications as Delius with pagination returns 200 with correct body and header`() {
      givenACas2v2DeliusUser { deliusUserEntity, jwt ->
        getAllApplications(deliusUserEntity, jwt)
      }
    }

    private fun getAllApplications(userEntity: Cas2UserEntity, jwt: String) {
      givenAnOffender { offenderDetails, _ ->

        repeat(12) { index ->
          cas2ApplicationEntityFactory.produceAndPersist {
            withCreatedByUser(userEntity)
            withCrn(offenderDetails.otherIds.crn)
            withData("{}")
            withCreatedAt(OffsetDateTime.now().minusDays(index + 1L).truncatedTo(ChronoUnit.SECONDS))
            withServiceOrigin(Cas2ServiceOrigin.BAIL)
          }
        }

        val rawResponseBodyPage1 = webTestClient.get()
          .uri("/cas2/applications?page=1")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2v2.value)
          .exchange()
          .expectStatus()
          .isOk
          .expectHeader().valueEquals("X-Pagination-CurrentPage", 1)
          .expectHeader().valueEquals("X-Pagination-TotalPages", 2)
          .expectHeader().valueEquals("X-Pagination-TotalResults", 12)
          .expectHeader().valueEquals("X-Pagination-PageSize", 10)
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val responseBodyPage1 =
          jsonMapper.readValue(rawResponseBodyPage1, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

        assertThat(responseBodyPage1).size().isEqualTo(10)

        assertThat(isOrderedByCreatedAtDescending(responseBodyPage1)).isTrue()

        val rawResponseBodyPage2 = webTestClient.get()
          .uri("/cas2/applications?page=2")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2.value)
          .exchange()
          .expectStatus()
          .isOk
          .expectHeader().valueEquals("X-Pagination-CurrentPage", 2)
          .expectHeader().valueEquals("X-Pagination-TotalPages", 2)
          .expectHeader().valueEquals("X-Pagination-TotalResults", 12)
          .expectHeader().valueEquals("X-Pagination-PageSize", 10)
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val responseBodyPage2 =
          jsonMapper.readValue(rawResponseBodyPage2, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

        assertThat(responseBodyPage2).size().isEqualTo(2)
      }
    }

    @Test
    fun `When a person is not found in cas2v2, returns 200 with placeholder text`() {
      givenACas2v2DeliusUser { userEntity, jwt ->
        val crn = "X1234"

        apDeliusContextCaseSummariesEmptyResponseForCrn(crn)

        produceAndPersistBasicApplication(crn, userEntity)

        webTestClient
          .get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
          .expectBody()
          .jsonPath("$[0].personSummary.personType")
          .isEqualTo("NotFound")
          .jsonPath("$[0].personSummary.crn")
          .isEqualTo(crn)
      }
    }

    @Test
    fun `Get all applications returns a personSummary reflecting the LAO status of each person for a NOMIS user`() {
      givenACas2v2NomisUser { userEntity, jwt ->
        val (fullOffender, _) = givenAnOffender()
        val (excludedOffender, _) = givenAnOffender(offenderDetailsConfigBlock = { withCurrentExclusion(true) })
        val (restrictedOffender, _) = givenAnOffender(offenderDetailsConfigBlock = { withCurrentRestriction(true) })
        val notFoundCrn = randomStringUpperCase(8)

        val fullApplication = produceAndPersistBasicApplication(fullOffender.otherIds.crn, userEntity)
        val excludedApplication = produceAndPersistBasicApplication(excludedOffender.otherIds.crn, userEntity)
        val restrictedApplication = produceAndPersistBasicApplication(restrictedOffender.otherIds.crn, userEntity)
        val notFoundApplication = produceAndPersistBasicApplication(notFoundCrn, userEntity)

        val rawResponseBody = webTestClient.get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2.value)
          .exchange()
          .expectStatus()
          .isOk
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val summariesById = jsonMapper
          .readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})
          .associateBy { it.id }

        val fullName = "${fullOffender.firstName} ${fullOffender.surname}"
        assertThat(summariesById[fullApplication.id]!!.personSummary)
          .isEqualTo(Cas2PersonSummaryDto.Found(fullOffender.otherIds.crn, fullName))

        // CAS2 ignores exclusions
        val excludedName = "${excludedOffender.firstName} ${excludedOffender.surname}"
        assertThat(summariesById[excludedApplication.id]!!.personSummary)
          .isEqualTo(Cas2PersonSummaryDto.Found(excludedOffender.otherIds.crn, excludedName))

        // CAS2 blocks restricted offenders regardless of user
        assertThat(summariesById[restrictedApplication.id]!!.personSummary)
          .isEqualTo(Cas2PersonSummaryDto.LimitedAccess(restrictedOffender.otherIds.crn))

        assertThat(summariesById[notFoundApplication.id]!!.personSummary)
          .isEqualTo(Cas2PersonSummaryDto.NotFound(notFoundCrn))

        apDeliusContextVerifyUserAccessCalls(times = 0)
      }
    }

    @ParameterizedTest(
      name = "currentExclusion={0}, currentRestriction={1}, userExcluded={2}, userRestricted={3} -> restricted={4}",
    )
    @CsvSource(
      // currentExclusion, currentRestriction, userExcluded, userRestricted, restricted
      value = [
        "false, false, false, false, false",
        "false, true,  false, false, false",
        "false, true,  false, true,  true",
        "true,  false, false, false, false",
        "true,  false, true,  false, true",
        "true,  true,  false, false, false",
        "true,  true,  false, true,  true",
        "true,  true,  true,  false, true",
        "true,  true,  true,  true,  true",
      ],
    )
    @SuppressWarnings("LongParameterList")
    fun `Get all applications returns a personSummary reflecting the LAO status for a Delius user`(
      currentExclusion: Boolean,
      currentRestriction: Boolean,
      userExcluded: Boolean,
      userRestricted: Boolean,
      restricted: Boolean,
    ) {
      givenACas2v2DeliusUser { userEntity, jwt ->
        val (offender, _) = givenAnOffender(
          offenderDetailsConfigBlock = {
            withCurrentExclusion(currentExclusion)
            withCurrentRestriction(currentRestriction)
          },
        )
        apDeliusContextUserAccessSingleCase(
          CaseAccessFactory()
            .withCrn(offender.otherIds.crn)
            .withUserExcluded(userExcluded)
            .withUserRestricted(userRestricted)
            .produce(),
          username = userEntity.username,
        )
        val application = produceAndPersistBasicApplication(offender.otherIds.crn, userEntity)

        val rawResponseBody = webTestClient.get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2.value)
          .exchange()
          .expectStatus()
          .isOk
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val summary = jsonMapper
          .readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})
          .single { it.id == application.id }

        if (restricted) {
          assertThat(summary.personSummary).isEqualTo(Cas2PersonSummaryDto.LimitedAccess(offender.otherIds.crn))
        } else {
          val name = "${offender.firstName} ${offender.surname}"
          assertThat(summary.personSummary).isEqualTo(Cas2PersonSummaryDto.Found(offender.otherIds.crn, name))
        }

        val expectedAccessCalls = if (currentExclusion || currentRestriction) 1 else 0
        apDeliusContextVerifyUserAccessCalls(times = expectedAccessCalls, username = userEntity.username)
      }
    }

    @Test
    fun `Court bail users do not need a prison code`() {
      givenACas2v2PomUser { userEntity, _ ->
        produceAndPersistBasicApplication("CRN", userEntity)

        val jwt = jwtAuthHelper.createValidNomisAuthorisationCodeJwt(
          "MY USERNAME",
          listOf("ROLE_CAS2_COURT_BAIL_REFERRER"),
        )
        webTestClient
          .get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
      }
    }

    @Test
    fun `Prison bail users do not need a prison code`() {
      givenACas2v2NomisUser { userEntity, _ ->
        produceAndPersistBasicApplication("CRN", userEntity)

        val jwt = jwtAuthHelper.createValidNomisAuthorisationCodeJwt(
          "MY USERNAME",
          listOf("ROLE_CAS2_PRISON_BAIL_REFERRER"),
        )
        webTestClient
          .get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
      }
    }

    @Test
    fun `Get all applications returns 200 when an in progress application has no noms number or referring prison code`() {
      givenACas2v2DeliusUser { userEntity, jwt ->
        val crn = "X5678"

        apDeliusContextCaseSummariesEmptyResponseForCrn(crn)

        val application = cas2ApplicationEntityFactory.produceAndPersist {
          withCrn(crn)
          withCreatedByUser(userEntity)
          withData(data)
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
          withNomsNumber(null)
          withReferringPrisonCode(null)
        }

        val rawResponseBody = webTestClient
          .get()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .exchange()
          .expectStatus()
          .isOk
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val responseBody =
          jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

        assertThat(responseBody).hasSize(1)
        val summary = responseBody[0]
        assertThat(summary.id).isEqualTo(application.id)
        assertThat(summary.status).isEqualTo(ApplicationStatus.inProgress)
        assertThat(summary.nomsNumber).isNull()
        assertThat(summary.prisonCode).isNull()
      }
    }

    /**
     * Returns true if the list of application summaries is sorted by descending created_at
     * or false if not.
     *
     * Works by calculating the difference in seconds between two dates and using the sign
     * of this difference.  If two dates are descending then the difference will be positive.
     * If two dates are ascending the difference will be negative (which is set to 0).
     *
     * For a list of dates, the cumulative multiple of these signs will be 1 if all
     * dates in the range are descending (= 1 x 1 x 1 etc.).
     *
     * If any dates are ascending the multiple will be 0 ( = 1 x 1 x 0 etc.).
     *
     * If all dates are ascending the multiple will also be 0 ( = 1 x 0 x 0 etc.).
     */
    private fun isOrderedByCreatedAtDescending(responseBody: List<Cas2ApplicationSummaryDto>): Boolean {
      var allDescending = 1
      for (i in 1..<responseBody.size) {
        val isDescending = (responseBody[i - 1].createdAt.epochSecond - responseBody[i].createdAt.epochSecond).sign
        allDescending *= if (isDescending > 0) 1 else 0
      }
      return allDescending == 1
    }
  }

  private fun addStatusUpdates(applicationId: UUID, assessor: Cas2UserEntity) {
    val otherCas2Assessor = cas2UserEntityFactory.produceAndPersist {
      withUserType(Cas2UserType.EXTERNAL)
      withServiceOrigin(Cas2ServiceOrigin.BAIL)
    }
    cas2StatusUpdateEntityFactory.produceAndPersist {
      withLabel("More information requested")
      withApplication(cas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)!!)
      withAssessor(otherCas2Assessor)
      withCreatedAt(OffsetDateTime.now().minusDays(2))
    }
    // this is the one that should be returned as latestStatusUpdate
    cas2StatusUpdateEntityFactory.produceAndPersist {
      withStatusId(UUID.fromString("c74c3e54-52d8-4aa2-86f6-05190985efee"))
      withLabel("Awaiting decision")
      withApplication(cas2ApplicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.BAIL)!!)
      withAssessor(assessor)
      withCreatedAt(OffsetDateTime.now().minusDays(1))
    }
  }

  @Nested
  inner class GetApplicationSummariesLatestStatus {

    @Nested
    inner class TerminalStatusCutOff {

      @ParameterizedTest
      @EnumSource(Cas2AssessmentStatus::class, names = ["WITHDRAWN", "CANCELLED", "AWAITING_ARRIVAL"])
      fun `application is returned when its closed status was set 32 days ago`(status: Cas2AssessmentStatus) {
        givenACas2v2DeliusUser { user, jwt ->
          givenAnOffender { offenderDetails, _ ->
            val application = submittedApplication(user, offenderDetails.otherIds.crn)
            givenAStatusUpdate(application, UUID.randomUUID(), status, middayDaysAgo(32))

            assertThat(getApplications(jwt).map { it.id }).containsExactly(application.id)
          }
        }
      }

      @ParameterizedTest
      @EnumSource(Cas2AssessmentStatus::class, names = ["WITHDRAWN", "CANCELLED", "AWAITING_ARRIVAL"])
      fun `application is not returned when its closed status was set 33 days ago`(status: Cas2AssessmentStatus) {
        givenACas2v2DeliusUser { user, jwt ->
          givenAnOffender { offenderDetails, _ ->
            val application = submittedApplication(user, offenderDetails.otherIds.crn)
            givenAStatusUpdate(application, UUID.randomUUID(), status, middayDaysAgo(33))

            assertThat(getApplications(jwt)).isEmpty()
          }
        }
      }

      @ParameterizedTest
      @EnumSource(Cas2AssessmentStatus::class, names = ["WITHDRAWN", "CANCELLED", "AWAITING_ARRIVAL"], mode = EnumSource.Mode.EXCLUDE)
      fun `application is returned when non-terminal status was set 33 days ago`(status: Cas2AssessmentStatus) {
        givenACas2v2DeliusUser { user, jwt ->
          givenAnOffender { offenderDetails, _ ->
            val application = submittedApplication(user, offenderDetails.otherIds.crn)
            givenAStatusUpdate(application, UUID.randomUUID(), status, middayDaysAgo(33))

            assertThat(getApplications(jwt).map { it.id }).containsExactly(application.id)
          }
        }
      }

      private fun middayDaysAgo(days: Long): OffsetDateTime = LocalDate.now()
        .minusDays(days)
        .atTime(LocalTime.NOON)
        .atZone(ZoneId.systemDefault())
        .toOffsetDateTime()
    }

    @Nested
    inner class LatestStatusUpdate {

      @Test
      fun `the most recent status update is returned`() {
        givenACas2v2DeliusUser { user, jwt ->
          givenAnOffender { offenderDetails, _ ->
            val application = submittedApplication(user, offenderDetails.otherIds.crn)
            val (lowerId, higherId) = orderedIds()
            val now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS)

            givenAStatusUpdate(application, lowerId, Cas2AssessmentStatus.AWAITING_DECISION, createdAt = now)
            givenAStatusUpdate(application, higherId, Cas2AssessmentStatus.MORE_INFO_REQUESTED, createdAt = now.minusDays(1))

            val summary = getApplications(jwt).single()

            assertThat(summary.id).isEqualTo(application.id)
            assertThat(summary.latestStatusUpdate!!.statusId).isEqualTo(Cas2AssessmentStatus.AWAITING_DECISION.id)
            assertThat(summary.latestStatusUpdate.label).isEqualTo(Cas2AssessmentStatus.AWAITING_DECISION.label)
          }
        }
      }
    }

    private fun submittedApplication(user: Cas2UserEntity, crn: String) = givenASubmittedCas2Application(
      createdBy = user,
      crn = crn,
      createdAt = OffsetDateTime.now().minusDays(40),
      submittedAt = OffsetDateTime.now().minusDays(40),
      conditionalReleaseDate = LocalDate.now().plusDays(1),
    )

    private fun givenAStatusUpdate(
      application: Cas2ApplicationEntity,
      id: UUID,
      status: Cas2AssessmentStatus,
      createdAt: OffsetDateTime,
    ) = cas2StatusUpdateEntityFactory.produceAndPersist {
      withId(id)
      withApplication(application)
      withStatusId(status.id)
      withLabel(status.label)
      withDescription(status.description)
      withCreatedAt(createdAt)
      withAssessor(
        cas2UserEntityFactory.produceAndPersist {
          withUserType(Cas2UserType.EXTERNAL)
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
        },
      )
    }

    private fun getApplications(jwt: String) = webTestClient.get()
      .uri("/cas2/applications")
      .header("Authorization", "Bearer $jwt")
      .header("X-Service-Name", ServiceName.cas2v2.value)
      .exchange()
      .expectStatus()
      .isOk
      .bodyAsListOfObjects<Cas2ApplicationSummaryDto>()

    /**
     * Returns two random ids as (lower, higher) using Postgres' uuid ordering (unsigned byte-wise, i.e. the hex string),
     * so tests can prove the latest record is chosen by created at rather than by id.
     */
    private fun orderedIds(): Pair<UUID, UUID> {
      val ids = listOf(UUID.randomUUID(), UUID.randomUUID()).sortedBy { it.toString() }
      return ids[0] to ids[1]
    }
  }

  @Nested
  inner class GetToIndexUsingIsSubmitted {

    private var jwtForUser: String? = null
    private val submittedIds = mutableSetOf<UUID>()
    private val unSubmittedIds = mutableSetOf<UUID>()
    private lateinit var excludedApplicationId: UUID

    @BeforeEach
    fun setup() {
      givenACas2v2Assessor { assessor, _ ->
        givenACas2v2DeliusUser { userEntity, jwt ->
          givenACas2v2DeliusUser { otherUser, _ ->
            givenAnOffender { offenderDetails, _ ->

              // create 3 x submitted applications for this user
              // with most recent first and conditional release dates in the future
              repeat(3) {
                submittedIds.add(
                  cas2ApplicationEntityFactory.produceAndPersist {
                    withCreatedAt(OffsetDateTime.now().minusDays(it.toLong()))
                    withCreatedByUser(userEntity)
                    withCrn(offenderDetails.otherIds.crn)
                    withData("{}")
                    withSubmittedAt(OffsetDateTime.now().minusDays(it.toLong()))
                    withConditionalReleaseDate(LocalDate.now().randomDateAfter(14))
                    withApplicationOrigin(ApplicationOrigin.courtBail)
                    withServiceOrigin(Cas2ServiceOrigin.BAIL)
                    withCohort(Cas2Cohort.HEFR)
                  }.id,
                )
              }

              // create 2 x submitted applications for this user
              // with most recent first and conditional release dates of today
              repeat(2) {
                submittedIds.add(
                  cas2ApplicationEntityFactory.produceAndPersist {
                    withCreatedAt(OffsetDateTime.now().minusDays(it.toLong() + 3))
                    withCreatedByUser(userEntity)
                    withCrn(offenderDetails.otherIds.crn)
                    withData("{}")
                    withSubmittedAt(OffsetDateTime.now().minusDays(it.toLong() + 3))
                    withConditionalReleaseDate(LocalDate.now())
                    withApplicationOrigin(ApplicationOrigin.courtBail)
                    withServiceOrigin(Cas2ServiceOrigin.BAIL)
                    withCohort(Cas2Cohort.HEFR)
                  }.id,
                )
              }

              // submitted application with a conditional release date before today
              excludedApplicationId = cas2ApplicationEntityFactory.produceAndPersist {
                withCreatedAt(OffsetDateTime.now().minusDays(14))
                withCreatedByUser(userEntity)
                withCrn(offenderDetails.otherIds.crn)
                withData("{}")
                withSubmittedAt(OffsetDateTime.now())
                withConditionalReleaseDate(LocalDate.now().randomDateBefore(14))
                withCohort(Cas2Cohort.COURT_BAIL)
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }.id

              addStatusUpdates(submittedIds.first(), assessor)

              // create 4 x un-submitted in-progress applications for this user
              repeat(4) {
                unSubmittedIds.add(
                  cas2ApplicationEntityFactory.produceAndPersist {
                    withCreatedByUser(userEntity)
                    withCrn(offenderDetails.otherIds.crn)
                    withData("{}")
                    withApplicationOrigin(ApplicationOrigin.courtBail)
                    withServiceOrigin(Cas2ServiceOrigin.BAIL)
                    withCohort(Cas2Cohort.ATCR)
                  }.id,
                )
              }

              // create a submitted application by another user which should not be in results
              cas2ApplicationEntityFactory.produceAndPersist {
                withCreatedByUser(otherUser)
                withCrn(offenderDetails.otherIds.crn)
                withData("{}")
                withSubmittedAt(OffsetDateTime.now())
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              // create an unsubmitted application by another user which should not be in results
              cas2ApplicationEntityFactory.produceAndPersist {
                withCreatedByUser(otherUser)
                withCrn(offenderDetails.otherIds.crn)
                withData("{}")
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              jwtForUser = jwt
            }
          }
        }
      }
    }

    @Test
    fun `returns all cas2v2 applications for user when isSubmitted is null`() {
      val rawResponseBody = webTestClient.get()
        .uri("/cas2/applications")
        .header("Authorization", "Bearer $jwtForUser")
        .header("X-Service-Name", ServiceName.cas2v2.value)
        .exchange()
        .expectStatus()
        .isOk
        .returnResult<String>()
        .responseBody
        .blockFirst()

      val responseBody =
        jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

      assertThat(responseBody).noneMatch {
        excludedApplicationId == it.id
      }

      assertThat(responseBody.filter { it.status == ApplicationStatus.submitted })
        .allMatch {
          it.cohort == Cas2CohortDto.HOMELESS_AT_END_OF_FIXED_TERM_RECALL
        }

      assertThat(responseBody.filter { it.status == ApplicationStatus.inProgress })
        .allMatch {
          it.cohort == Cas2CohortDto.ALTERNATIVE_TO_CUSTODIAL_RECALL
        }

      val uuids = responseBody.map { it.id }.toSet()
      assertThat(uuids).isEqualTo(submittedIds.union(unSubmittedIds))
    }

    @Test
    fun `returns submitted cas2v2 applications for user when isSubmitted is true`() {
      val rawResponseBody = webTestClient.get()
        .uri("/cas2/applications?isSubmitted=true")
        .header("Authorization", "Bearer $jwtForUser")
        .header("X-Service-Name", ServiceName.cas2.value)
        .exchange()
        .expectStatus()
        .isOk
        .returnResult<String>()
        .responseBody
        .blockFirst()

      val responseBody =
        jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

      assertThat(responseBody).noneMatch {
        excludedApplicationId == it.id
      }

      val uuids = responseBody.map { it.id }.toSet()
      assertThat(uuids).isEqualTo(submittedIds)
      assertThat(responseBody[0].latestStatusUpdate?.label).isEqualTo("Awaiting decision")
      assertThat(responseBody[0].latestStatusUpdate?.statusId)
        .isEqualTo(UUID.fromString("c74c3e54-52d8-4aa2-86f6-05190985efee"))
    }

    @Test
    fun `returns submitted cas2v2 applications for user when isSubmitted is true and page specified`() {
      val rawResponseBody = webTestClient.get()
        .uri("/cas2/applications?isSubmitted=true&page=1")
        .header("Authorization", "Bearer $jwtForUser")
        .header("X-Service-Name", ServiceName.cas2.value)
        .exchange()
        .expectStatus()
        .isOk
        .returnResult<String>()
        .responseBody
        .blockFirst()

      val responseBody =
        jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

      val uuids = responseBody.map { it.id }.toSet()
      assertThat(uuids).isEqualTo(submittedIds)
      assertThat(responseBody[0].latestStatusUpdate?.label).isEqualTo("Awaiting decision")
      assertThat(responseBody[0].latestStatusUpdate?.statusId)
        .isEqualTo(UUID.fromString("c74c3e54-52d8-4aa2-86f6-05190985efee"))
    }

    @Test
    fun `returns unsubmitted cas2v2 applications for user when isSubmitted is false`() {
      val rawResponseBody = webTestClient.get()
        .uri("/cas2/applications?isSubmitted=false")
        .header("Authorization", "Bearer $jwtForUser")
        .header("X-Service-Name", ServiceName.cas2.value)
        .exchange()
        .expectStatus()
        .isOk
        .returnResult<String>()
        .responseBody
        .blockFirst()

      val responseBody =
        jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

      val uuids = responseBody.map { it.id }.toSet()
      assertThat(uuids).isEqualTo(unSubmittedIds)
    }
  }

  @Nested
  inner class GetToIndexWithConditionalReleaseDateInThePast {

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `applications with conditional release date in the past are not returned for HDC and bail cohorts`(isSubmitted: Boolean) {
      listOf(Cas2Cohort.HDC, Cas2Cohort.PRISON_BAIL, Cas2Cohort.COURT_BAIL).forEach { cohort ->
        givenACas2v2DeliusUser { user, jwt ->
          givenAnOffender { offenderDetails, _ ->
            pastReleaseDateApplication(user, offenderDetails.otherIds.crn, cohort, isSubmitted = isSubmitted)

            assertThat(getApplications(jwt, isSubmitted)).isEmpty()
          }
        }
      }
    }

    @ParameterizedTest
    @EnumSource(Cas2Cohort::class, names = ["HDC", "PRISON_BAIL", "COURT_BAIL"], mode = EnumSource.Mode.EXCLUDE)
    fun `submitted applications with conditional release date in the past are returned for other cohorts`(cohort: Cas2Cohort) {
      givenACas2v2DeliusUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          val application = pastReleaseDateApplication(user, offenderDetails.otherIds.crn, cohort)

          assertThat(getApplications(jwt, true).map { it.id }).containsExactly(application.id)
        }
      }
    }

    @Test
    fun `submitted applications with conditional release date in the past are returned when cohort is null`() {
      givenACas2v2DeliusUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          val application = pastReleaseDateApplication(user, offenderDetails.otherIds.crn, null)

          assertThat(getApplications(jwt, true).map { it.id }).containsExactly(application.id)
        }
      }
    }

    @ParameterizedTest
    @EnumSource(Cas2Cohort::class, names = ["HDC", "PRISON_BAIL", "COURT_BAIL"], mode = EnumSource.Mode.EXCLUDE)
    fun `abandoned applications with conditional release date in the past are not returned for other cohorts`(cohort: Cas2Cohort) {
      givenACas2v2DeliusUser { user, jwt ->
        givenAnOffender { offenderDetails, _ ->
          pastReleaseDateApplication(user, offenderDetails.otherIds.crn, cohort, abandonedAt = OffsetDateTime.now())

          assertThat(getApplications(jwt, true)).isEmpty()
        }
      }
    }

    private fun pastReleaseDateApplication(
      user: Cas2UserEntity,
      crn: String,
      cohort: Cas2Cohort?,
      abandonedAt: OffsetDateTime? = null,
      isSubmitted: Boolean = true,
    ) = cas2ApplicationEntityFactory.produceAndPersist {
      withCreatedByUser(user)
      withCrn(crn)
      withData("{}")
      withCohort(cohort)
      withAbandonedAt(abandonedAt)
      withApplicationOrigin(ApplicationOrigin.courtBail)
      withServiceOrigin(Cas2ServiceOrigin.BAIL)
      withCreatedAt(OffsetDateTime.now().minusDays(14))
      withSubmittedAt(if (isSubmitted) OffsetDateTime.now() else null)
      withConditionalReleaseDate(LocalDate.now().minusDays(1))
    }

    private fun getApplications(jwt: String, isSubmitted: Boolean): List<Cas2ApplicationSummaryDto> {
      val rawResponseBody = webTestClient.get()
        .uri("/cas2/applications?isSubmitted=$isSubmitted")
        .header("Authorization", "Bearer $jwt")
        .header("X-Service-Name", ServiceName.cas2.value)
        .exchange()
        .expectStatus()
        .isOk
        .returnResult<String>()
        .responseBody
        .blockFirst()

      return jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})
    }
  }

  @Nested
  inner class GetToIndexUsingApplicationOrigin {

    private var jwtForUser: String? = null

    private lateinit var primaryPrisonBailSubmitted: Cas2ApplicationEntity
    private lateinit var primaryPrisonBailUnsubmitted: Cas2ApplicationEntity
    private lateinit var primaryCourtBailSubmitted: Cas2ApplicationEntity
    private lateinit var primaryCourtBailUnsubmitted: Cas2ApplicationEntity

    private lateinit var secondaryPrisonBailSubmitted: Cas2ApplicationEntity
    private lateinit var secondaryPrisonBailUnsubmitted: Cas2ApplicationEntity
    private lateinit var secondaryCourtBailSubmitted: Cas2ApplicationEntity
    private lateinit var secondaryCourtBailUnsubmitted: Cas2ApplicationEntity

    private lateinit var deliusPrisonBailSubmitted: Cas2ApplicationEntity
    private lateinit var deliusPrisonBailUnsubmitted: Cas2ApplicationEntity
    private lateinit var deliusCourtBailSubmitted: Cas2ApplicationEntity
    private lateinit var deliusCourtBailUnsubmitted: Cas2ApplicationEntity

    @BeforeEach
    fun setup() {
      givenACas2v2NomisUser { primaryUser, jwt ->
        givenACas2v2NomisUser { secondaryUser, _ ->
          givenACas2v2DeliusUser { deliusUser, _ ->

            primaryPrisonBailSubmitted = createSubmittedApplication(primaryUser, ApplicationOrigin.prisonBail)
            primaryPrisonBailUnsubmitted = createdUnsubmittedApplication(primaryUser, ApplicationOrigin.prisonBail)
            primaryCourtBailSubmitted = createSubmittedApplication(primaryUser, ApplicationOrigin.courtBail)
            primaryCourtBailUnsubmitted = createdUnsubmittedApplication(primaryUser, ApplicationOrigin.courtBail)

            secondaryPrisonBailSubmitted = createSubmittedApplication(secondaryUser, ApplicationOrigin.prisonBail)
            secondaryPrisonBailUnsubmitted = createdUnsubmittedApplication(secondaryUser, ApplicationOrigin.prisonBail)
            secondaryCourtBailSubmitted = createSubmittedApplication(secondaryUser, ApplicationOrigin.courtBail)
            secondaryCourtBailUnsubmitted = createdUnsubmittedApplication(secondaryUser, ApplicationOrigin.courtBail)

            deliusPrisonBailSubmitted = createSubmittedApplication(deliusUser, ApplicationOrigin.prisonBail)
            deliusPrisonBailUnsubmitted = createdUnsubmittedApplication(deliusUser, ApplicationOrigin.prisonBail)
            deliusCourtBailSubmitted = createSubmittedApplication(deliusUser, ApplicationOrigin.courtBail)
            deliusCourtBailUnsubmitted = createdUnsubmittedApplication(deliusUser, ApplicationOrigin.courtBail)

            jwtForUser = jwt
          }
        }
      }
    }

    @Test
    fun `get my submitted applications for prison referrals`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=true&applicationOrigin=prisonBail")
      assertThat(uuids1).isEqualTo(listOf(primaryPrisonBailSubmitted.id).toSet())

      val uuids2 = fetchApplications("/cas2/applications?isSubmitted=true&applicationOrigin=prisonBail&limitByUser")
      assertThat(uuids2).isEqualTo(listOf(primaryPrisonBailSubmitted.id).toSet())
    }

    @Test
    fun `get my unsubmitted applications for prison referrals`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=false&applicationOrigin=prisonBail")
      assertThat(uuids1).isEqualTo(listOf(primaryPrisonBailUnsubmitted.id).toSet())

      val uuids2 = fetchApplications("/cas2/applications?isSubmitted=false&applicationOrigin=prisonBail&limitByUser=true")
      assertThat(uuids2).isEqualTo(listOf(primaryPrisonBailUnsubmitted.id).toSet())
    }

    @Test
    fun `get my submitted applications for court referrals`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=true&applicationOrigin=courtBail")
      assertThat(uuids1).isEqualTo(listOf(primaryCourtBailSubmitted.id).toSet())

      val uuids2 = fetchApplications("/cas2/applications?isSubmitted=true&applicationOrigin=courtBail&limitByUser=true")
      assertThat(uuids2).isEqualTo(listOf(primaryCourtBailSubmitted.id).toSet())
    }

    @Test
    fun `get my unsubmitted applications for court referrals`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=false&applicationOrigin=courtBail")
      assertThat(uuids1).isEqualTo(listOf(primaryCourtBailUnsubmitted.id).toSet())

      val uuids2 = fetchApplications("/cas2/applications?isSubmitted=false&applicationOrigin=courtBail&limitByUser=true")
      assertThat(uuids2).isEqualTo(listOf(primaryCourtBailUnsubmitted.id).toSet())
    }

    @Test
    fun `get all submitted applications for prison referrals`() {
      val uuids = fetchApplications("/cas2/applications?isSubmitted=true&applicationOrigin=prisonBail&limitByUser=false")
      assertThat(uuids).isEqualTo(listOf(primaryPrisonBailSubmitted.id, secondaryPrisonBailSubmitted.id, deliusPrisonBailSubmitted.id).toSet())
    }

    @Test
    fun `get all unsubmitted applications for prison referrals`() {
      val uuids = fetchApplications("/cas2/applications?isSubmitted=false&applicationOrigin=prisonBail&limitByUser=false")
      assertThat(uuids).isEqualTo(listOf(primaryPrisonBailUnsubmitted.id, secondaryPrisonBailUnsubmitted.id, deliusPrisonBailUnsubmitted.id).toSet())
    }

    @Test
    fun `get all submitted applications for court referrals`() {
      val uuids = fetchApplications("/cas2/applications?isSubmitted=true&applicationOrigin=courtBail&limitByUser=false")
      assertThat(uuids).isEqualTo(listOf(primaryCourtBailSubmitted.id, secondaryCourtBailSubmitted.id, deliusCourtBailSubmitted.id).toSet())
    }

    @Test
    fun `get all unsubmitted applications for court referrals`() {
      val uuids = fetchApplications("/cas2/applications?isSubmitted=false&applicationOrigin=courtBail&limitByUser=false")
      assertThat(uuids).isEqualTo(listOf(primaryCourtBailUnsubmitted.id, secondaryCourtBailUnsubmitted.id, deliusCourtBailUnsubmitted.id).toSet())
    }

    @Test
    fun `get application by crn`() {
      val uuids = fetchApplications("/cas2/applications?limitByUser=false&crnOrNomsNumber=${primaryPrisonBailSubmitted.crn}")
      assertThat(uuids).isEqualTo(listOf(primaryPrisonBailSubmitted.id).toSet())
    }

    @Test
    fun `get application by offender noms number`() {
      val uuids = fetchApplications("/cas2/applications?limitByUser=false&crnOrNomsNumber=${primaryPrisonBailSubmitted.nomsNumber}")
      assertThat(uuids).isEqualTo(listOf(primaryPrisonBailSubmitted.id).toSet())
    }

    @Test
    fun `fail to get application by offender noms number when created by other user and limit by user`() {
      val uuids1 = fetchApplications("/cas2/applications?crnOrNomsNumber=${secondaryPrisonBailSubmitted.nomsNumber}")
      assertThat(uuids1.size).isEqualTo(0)

      val uuids2 = fetchApplications("/cas2/applications?limitByUser=true&crnOrNomsNumber=${secondaryPrisonBailSubmitted.nomsNumber}")
      assertThat(uuids2.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by offender noms number when app origin is other source`() {
      val uuids1 = fetchApplications("/cas2/applications?applicationOrigin=courtBail&crnOrNomsNumber=${primaryPrisonBailUnsubmitted.nomsNumber}")
      assertThat(uuids1.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by offender noms number when app is submitted and isSubmitted is false`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=false&crnOrNomsNumber=${primaryPrisonBailSubmitted.nomsNumber}")
      assertThat(uuids1.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by offender noms number when app is unsubmitted and isSubmitted is true`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=true&crnOrNomsNumber=${primaryPrisonBailUnsubmitted.nomsNumber}")
      assertThat(uuids1.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by crn when created by other user and limit by user`() {
      val uuids1 = fetchApplications("/cas2/applications?crnOrNomsNumber=${secondaryPrisonBailSubmitted.crn}")
      assertThat(uuids1.size).isEqualTo(0)

      val uuids2 = fetchApplications("/cas2/applications?limitByUser=true&crnOrNomsNumber=${secondaryPrisonBailSubmitted.crn}")
      assertThat(uuids2.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by crn when app origin is other source`() {
      val uuids1 = fetchApplications("/cas2/applications?applicationOrigin=courtBail&crnOrNomsNumber=${primaryPrisonBailUnsubmitted.crn}")
      assertThat(uuids1.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by crn when app is submitted and isSubmitted is false`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=false&crnOrNomsNumber=${primaryPrisonBailSubmitted.crn}")
      assertThat(uuids1.size).isEqualTo(0)
    }

    @Test
    fun `fail to get application by crn when app is unsubmitted and isSubmitted is true`() {
      val uuids1 = fetchApplications("/cas2/applications?isSubmitted=true&crnOrNomsNumber=${primaryPrisonBailUnsubmitted.crn}")
      assertThat(uuids1.size).isEqualTo(0)
    }

    private fun fetchApplications(url: String): Set<UUID> {
      val rawResponseBody = webTestClient.get()
        .uri(url)
        .header("Authorization", "Bearer $jwtForUser")
        .header("X-Service-Name", ServiceName.cas2.value)
        .exchange()
        .expectStatus()
        .isOk
        .returnResult<String>()
        .responseBody
        .blockFirst()

      val responseBody =
        jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})
      val uuids = responseBody.map { it.id }.toSet()
      return uuids
    }

    private fun createSubmittedApplication(
      cas2UserEntity: Cas2UserEntity,
      applicationOrigin: ApplicationOrigin,
    ): Cas2ApplicationEntity {
      val application = createdUnsubmittedApplication(cas2UserEntity, applicationOrigin)
      application.submittedAt = OffsetDateTime.now()
      cas2ApplicationRepository.save(application)
      return application
    }

    private fun createdUnsubmittedApplication(
      cas2UserEntity: Cas2UserEntity,
      applicationOrigin: ApplicationOrigin,
    ): Cas2ApplicationEntity {
      val (offenderDetails, _) = givenAnOffender()

      return cas2ApplicationEntityFactory.produceAndPersist {
        withCreatedByUser(cas2UserEntity)
        withApplicationOrigin(applicationOrigin)
        withServiceOrigin(Cas2ServiceOrigin.BAIL)
        withCrn(offenderDetails.otherIds.crn)
        withNomsNumber(offenderDetails.otherIds.nomsNumber)
      }
    }
  }

  @Nested
  inner class GetToShow {

    @Nested
    inner class WhenCreatedBySameUser {
      val crn = "crn123"
      val nomsNumber = "noms123"

      // When the application requested was created by the logged-in user
      @Test
      fun `Get single in progress cas2v2 application returns 200 with correct body`() {
        givenACas2v2DeliusUser { userEntity, jwt ->
          givenAnOffender(
            offenderDetailsConfigBlock = {
              withCrn(crn)
              withNomsNumber(nomsNumber)
            },
          ) { offenderDetails, _ ->

            apDeliusContextCaseSummariesSingleCase(
              caseSummary = CaseSummaryFactory()
                .withCrn(crn)
                .withNomsId(nomsNumber)
                .produce(),
            )

            val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
              withCrn(offenderDetails.otherIds.crn)
              withCreatedByUser(userEntity)
              withServiceOrigin(Cas2ServiceOrigin.BAIL)
              withData(
                data,
              )
              withApplicationOrigin(ApplicationOrigin.courtBail)
              withCohort(Cas2Cohort.ISC)
              withReferredBy("Court Referrer")
              withReferralContext("Urgent housing instability")
            }

            val rawResponseBody = webTestClient.get()
              .uri("/cas2/applications/${applicationEntity.id}")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val responseBody = jsonMapper.readValue(
              rawResponseBody,
              Cas2Application::class.java,
            )

            assertThat(responseBody.id).isEqualTo(applicationEntity.id)
            assertThat(responseBody.person.crn).isEqualTo(applicationEntity.crn)
            assertThat(responseBody.createdAt).isEqualTo(applicationEntity.createdAt.toInstant())
            assertThat(responseBody.createdBy.id).isEqualTo(applicationEntity.createdByUser.id)
            assertThat(responseBody.submittedAt).isEqualTo(applicationEntity.submittedAt?.toInstant())
            assertThat(responseBody.cohort).isEqualTo(Cas2CohortDto.INTENSIVE_SUPERVISION_COURTS)
            assertThat(serializableToJsonNode(responseBody.data)).isEqualTo(serializableToJsonNode(applicationEntity.data))
          }
        }
      }

      @Test
      fun `Get single submitted cas2v2 application returns 200 with timeline events`() {
        givenACas2v2DeliusUser { userEntity, jwt ->
          givenAnOffender(
            offenderDetailsConfigBlock = {
              withCrn(crn)
              withNomsNumber(nomsNumber)
            },
          ) { offenderDetails, _ ->

            apDeliusContextCaseSummariesSingleCase(
              caseSummary = CaseSummaryFactory()
                .withCrn(crn)
                .withNomsId(nomsNumber)
                .produce(),
            )

            val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
              withCrn(offenderDetails.otherIds.crn)
              withCreatedByUser(userEntity)
              withSubmittedAt(OffsetDateTime.now().minusDays(1))
              withApplicationOrigin(ApplicationOrigin.courtBail)
              withServiceOrigin(Cas2ServiceOrigin.BAIL)
            }

            cas2AssessmentEntityFactory.produceAndPersist {
              withApplication(applicationEntity)
              withServiceOrigin(Cas2ServiceOrigin.BAIL)
            }

            val rawResponseBody = webTestClient.get()
              .uri("/cas2/applications/${applicationEntity.id}")
              .header("Authorization", "Bearer $jwt")
              .exchange()
              .expectStatus()
              .isOk
              .returnResult<String>()
              .responseBody
              .blockFirst()

            val responseBody = jsonMapper.readValue(
              rawResponseBody,
              Cas2Application::class.java,
            )

            assertThat(responseBody.assessment!!.statusUpdates).isEqualTo(emptyList<Cas2StatusUpdate>())

            assertThat(responseBody.timelineEvents!!.map { event -> event.label })
              .isEqualTo(listOf("Application submitted"))
          }
        }
      }
    }

    @Nested
    inner class WhenCreatedByDifferentUser {

      @Nested
      inner class WhenDifferentPrison {
        @Test
        fun `Get single submitted cas2v2 application is forbidden`() {
          givenACas2v2DeliusUser { _, jwt ->
            givenAnOffender { offenderDetails, _ ->

              val otherUser = cas2UserEntityFactory.produceAndPersist {
                withActiveNomisCaseloadId("other_caseload")
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
                withCrn(offenderDetails.otherIds.crn)
                withSubmittedAt(OffsetDateTime.now())
                withCreatedByUser(otherUser)
                withData(
                  data,
                )
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              webTestClient.get()
                .uri("/cas2/applications/${applicationEntity.id}")
                .header("Authorization", "Bearer $jwt")
                .exchange()
                .expectStatus()
                .isForbidden
            }
          }
        }
      }

      @Nested
      inner class WhenSamePrison {
        val crn = "crn123"
        val nomsNumber = "noms123"

        @Test
        fun `Get single submitted cas2v2 application returns 200 with timeline events`() {
          givenACas2v2NomisUser { userEntity, jwt ->
            givenAnOffender(
              offenderDetailsConfigBlock = {
                withCrn(crn)
                withNomsNumber(nomsNumber)
              },
            ) { offenderDetails, _ ->

              apDeliusContextCaseSummariesSingleCase(
                caseSummary = CaseSummaryFactory()
                  .withCrn(crn)
                  .withNomsId(nomsNumber)
                  .produce(),
              )

              val otherUser = cas2UserEntityFactory.produceAndPersist {
                withActiveNomisCaseloadId(userEntity.activeNomisCaseloadId!!)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
                withCrn(offenderDetails.otherIds.crn)
                withCreatedByUser(otherUser)
                withSubmittedAt(OffsetDateTime.now().minusDays(1))
                withReferringPrisonCode(userEntity.activeNomisCaseloadId!!)
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              cas2AssessmentEntityFactory.produceAndPersist {
                withApplication(applicationEntity)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val rawResponseBody = webTestClient.get()
                .uri("/cas2/applications/${applicationEntity.id}")
                .header("Authorization", "Bearer $jwt")
                .exchange()
                .expectStatus()
                .isOk
                .returnResult<String>()
                .responseBody
                .blockFirst()

              val responseBody = jsonMapper.readValue(
                rawResponseBody,
                Cas2Application::class.java,
              )

              assertThat(responseBody.assessment!!.statusUpdates).isEqualTo(emptyList<Cas2StatusUpdate>())

              assertThat(responseBody.timelineEvents!!.map { event -> event.label })
                .isEqualTo(listOf("Application submitted"))
            }
          }
        }

        @Test
        fun `Get single unsubmitted cas2v2 application returns 403`() {
          givenACas2v2NomisUser { userEntity, jwt ->
            givenAnOffender { offenderDetails, _ ->

              val otherUser = cas2UserEntityFactory.produceAndPersist {
                withActiveNomisCaseloadId(userEntity.activeNomisCaseloadId!!)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
                withCrn(offenderDetails.otherIds.crn)
                withCreatedByUser(otherUser)
                withReferringPrisonCode(userEntity.activeNomisCaseloadId!!)
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              webTestClient.get()
                .uri("/cas2/applications/${applicationEntity.id}")
                .header("Authorization", "Bearer $jwt")
                .exchange()
                .expectStatus()
                .isForbidden
            }
          }
        }
      }

      @Nested
      inner class WhenIsPrisonBail {
        @Test
        fun `prison referrer can see another users prison bail application`() {
          givenACas2v2NomisUser { userEntity, jwt ->
            givenAnOffender { offenderDetails, _ ->

              val otherUser = cas2UserEntityFactory.produceAndPersist {
                withActiveNomisCaseloadId(userEntity.activeNomisCaseloadId!!)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
                withCrn(offenderDetails.otherIds.crn)
                withCreatedByUser(otherUser)
                withSubmittedAt(OffsetDateTime.now().minusDays(1))
                withReferringPrisonCode(userEntity.activeNomisCaseloadId!!)
                withApplicationOrigin(ApplicationOrigin.prisonBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              webTestClient.get()
                .uri("/cas2/applications/${applicationEntity.id}")
                .header("Authorization", "Bearer $jwt")
                .exchange()
                .expectStatus()
                .isOk
            }
          }
        }

        @Test
        fun `court referrer cannot see another users prison bail application`() {
          givenACas2v2DeliusUser { _, jwt ->
            givenAnOffender { offenderDetails, _ ->

              val otherUser = cas2UserEntityFactory.produceAndPersist {
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
                withCrn(offenderDetails.otherIds.crn)
                withCreatedByUser(otherUser)
                withApplicationOrigin(ApplicationOrigin.prisonBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              webTestClient.get()
                .uri("/cas2/applications/${applicationEntity.id}")
                .header("Authorization", "Bearer $jwt")
                .exchange()
                .expectStatus()
                .isForbidden
            }
          }
        }

        @Test
        fun `prison referrer cannot see another users court bail application`() {
          givenACas2v2NomisUser { userEntity, jwt ->
            givenAnOffender { offenderDetails, _ ->

              val otherUser = cas2UserEntityFactory.produceAndPersist {
                withActiveNomisCaseloadId(userEntity.activeNomisCaseloadId!!)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              val applicationEntity = cas2ApplicationEntityFactory.produceAndPersist {
                withCrn(offenderDetails.otherIds.crn)
                withCreatedByUser(otherUser)
                withReferringPrisonCode(userEntity.activeNomisCaseloadId!!)
                withApplicationOrigin(ApplicationOrigin.courtBail)
                withServiceOrigin(Cas2ServiceOrigin.BAIL)
              }

              webTestClient.get()
                .uri("/cas2/applications/${applicationEntity.id}")
                .header("Authorization", "Bearer $jwt")
                .exchange()
                .expectStatus()
                .isForbidden
            }
          }
        }
      }
    }
  }

  @Nested
  inner class PostToCreate {
    val nomsNumber = "NOMS123"
    val crn = "CRN123"

    @Test
    fun `Create new cas2v2 application as a POM user returns 404 when a person cannot be found`() {
      givenACas2v2DeliusUser { _, jwt ->
        createNewApplicationForCas2v2Returns404WhenAPersonIsNotFound(jwt)
      }
    }

    @Test
    fun `Create new application for cas2v2 as a Noms user returns 201 with correct body and Location header`() {
      apDeliusContextCaseSummariesSingleCase(
        caseSummary = CaseSummaryFactory()
          .withCrn(crn)
          .withNomsId(nomsNumber)
          .produce(),
      )
      givenACas2v2NomisUser { _, jwt ->
        val createRequest = createNewApplicationForCas2v2returns201(jwt)

        val persistedApplication = cas2ApplicationRepository.findAll().single { application ->
          application.crn == createRequest.crn && application.serviceOrigin == Cas2ServiceOrigin.BAIL
        }

        assertThat(persistedApplication.referredBy).isEqualTo(createRequest.referredBy)
        assertThat(persistedApplication.referralContext).isEqualTo(createRequest.referralContext)
      }
    }

    @Test
    fun `Create new cas2v2 application as a Noms user returns 404 when a person cannot be found`() {
      givenACas2v2NomisUser { _, jwt ->
        apDeliusContextCaseSummariesErrorResponse(404)
        createNewApplicationForCas2v2Returns404WhenAPersonIsNotFound(jwt)
      }
    }

    @Test
    fun `Create new cas2v2 application as a LicenceCaseAdminUsers user returns 404 when a person cannot be found`() {
      givenACas2v2DeliusUser { _, jwt ->
        createNewApplicationForCas2v2Returns404WhenAPersonIsNotFound(jwt)
      }
    }

    private fun createNewApplicationForCas2v2returns201(jwt: String): NewCas2Application {
      val referredBy = "Court Referrer"
      val referralContext = "Urgent housing instability"

      val [offenderDetails, _] = givenAnOffender(
        offenderDetailsConfigBlock = {
          withCrn(crn)
          withNomsNumber(nomsNumber)
        },
      )
        val requestBody = NewCas2Application(
          crn = offenderDetails.otherIds.crn,
          referredBy = referredBy,
          referralContext = referralContext,
        )

        val result = webTestClient.post()
          .uri("/cas2/applications")
          .header("Authorization", "Bearer $jwt")
          .header("X-Service-Name", ServiceName.cas2v2.value)
          .bodyValue(requestBody)
          .exchange()
          .expectStatus()
          .isCreated
          .returnResult(Cas2Application::class.java)

        assertThat(result.responseHeaders["Location"]).anyMatch {
          it.matches(Regex("/cas2/applications/.+"))
        }

        assertThat(result.responseBody.blockFirst()!!).matches {
          it.person.crn == offenderDetails.otherIds.crn
        }

      return requestBody
    }

    private fun createNewApplicationForCas2v2Returns404WhenAPersonIsNotFound(jwt: String) {
      val crn = "X1234"

      webTestClient.post()
        .uri("/cas2/applications")
        .header("Authorization", "Bearer $jwt")
        .bodyValue(
          NewCas2Application(
            crn = crn,
          ),
        )
        .exchange()
        .expectStatus()
        .isNotFound
        .expectBody()
        .jsonPath("$.detail").isEqualTo("No Offender with an ID of $crn could be found")
    }
  }

  @Nested
  inner class PutToUpdate {
    val crn = "crn123"
    val nomsNumber = "noms123"

    @Test
    fun `Update existing cas2v2 application given a POM user returns 200 with correct body`() {
      givenACas2v2DeliusUser { submittingUser, jwt ->
        updateExistingCas2v2ApplicationReturns200WithCorrectBody(submittingUser, jwt)
      }
    }

    @Test
    fun `Update existing cas2v2 application given a Delius user returns 200 with correct body`() {
      givenACas2v2DeliusUser { submittingUser, jwt ->
        updateExistingCas2v2ApplicationReturns200WithCorrectBody(submittingUser, jwt)
      }
    }

    private fun updateExistingCas2v2ApplicationReturns200WithCorrectBody(submittingUser: Cas2UserEntity, jwt: String) {
      givenAnOffender(
        offenderDetailsConfigBlock = {
          withCrn(crn)
          withNomsNumber(nomsNumber)
        },
      ) { offenderDetails, _ ->

        apDeliusContextCaseSummariesSingleCase(
          caseSummary = CaseSummaryFactory()
            .withCrn(crn)
            .withNomsId(nomsNumber)
            .produce(),
        )
        val applicationId = UUID.fromString("22ceda56-98b2-411d-91cc-ace0ab8be872")

        cas2ApplicationEntityFactory.produceAndPersist {
          withCrn(offenderDetails.otherIds.crn)
          withId(applicationId)
          withCreatedByUser(submittingUser)
          withApplicationOrigin(ApplicationOrigin.courtBail)
          withServiceOrigin(Cas2ServiceOrigin.BAIL)
          withCohort(Cas2Cohort.FROM_AP)
        }

        val resultBody = webTestClient.put()
          .uri("/cas2/applications/$applicationId")
          .header("Authorization", "Bearer $jwt")
          .bodyValue(
            UpdateCas2Application(
              data = mapOf("thingId" to 123),
              type = UpdateApplicationType.CAS2V2,
              cohort = Cas2CohortDto.RISK_ASSESSED_RECALL_REVIEW,
            ),
          )
          .exchange()
          .expectStatus()
          .isOk
          .returnResult(String::class.java)
          .responseBody
          .blockFirst()

        val result = jsonMapper.readValue(resultBody, Cas2Application::class.java)

        assertThat(result.person.crn).isEqualTo(offenderDetails.otherIds.crn)
        assertThat(result.cohort).isEqualTo(Cas2CohortDto.RISK_ASSESSED_RECALL_REVIEW)
      }
    }
  }

  @Nested
  inner class PrisonBailVisibility {

    val submittedPrisonBailApplications = mutableListOf<Cas2ApplicationEntity>()
    private val unsubmittedPrisonBailApplications = mutableListOf<Cas2ApplicationEntity>()

    var jwtForNorwichUser = ""

    @BeforeEach
    fun setUp() {
      givenACas2v2Assessor { assessor, _ ->
        givenACas2v2NomisUser(nomisUserDetailsConfigBlock = { withActiveCaseloadId("BRI") }) { userBrixton, _ ->
          givenACas2v2NomisUser(nomisUserDetailsConfigBlock = { withActiveCaseloadId("NWI") }) { userNorwich, jwt ->
            givenAnOffender { offenderDetails, _ ->
              jwtForNorwichUser = jwt
              val users = listOf(userBrixton, userNorwich)
              // submitted
              // 3 at brixton, 3 at norwich
              users.forEach { user ->
                repeat(3) {
                  submittedPrisonBailApplications.add(
                    cas2ApplicationEntityFactory.produceAndPersist {
                      withCreatedAt(OffsetDateTime.now().minusDays(it.toLong()))
                      withCreatedByUser(user)
                      withCrn(offenderDetails.otherIds.crn)
                      withApplicationOrigin(ApplicationOrigin.prisonBail)
                      withData("{}")
                      withSubmittedAt(OffsetDateTime.now().minusDays(it.toLong()))
                      withConditionalReleaseDate(LocalDate.now().randomDateAfter(14))
                      withServiceOrigin(Cas2ServiceOrigin.BAIL)
                    },
                  )
                }
              }
              // create an unsubmitted, and a submitted court bail for each user
              users.forEach { user ->
                unsubmittedPrisonBailApplications.add(
                  cas2ApplicationEntityFactory.produceAndPersist {
                    withCreatedAt(OffsetDateTime.now().minusDays(1))
                    withCreatedByUser(user)
                    withCrn(offenderDetails.otherIds.crn)
                    withApplicationOrigin(ApplicationOrigin.prisonBail)
                    withData("{}")
                    withConditionalReleaseDate(LocalDate.now().randomDateAfter(14))
                    withServiceOrigin(Cas2ServiceOrigin.BAIL)
                  },
                )
                cas2ApplicationEntityFactory.produceAndPersist {
                  withCreatedAt(OffsetDateTime.now().minusDays(1))
                  withCreatedByUser(user)
                  withCrn(offenderDetails.otherIds.crn)
                  withApplicationOrigin(ApplicationOrigin.courtBail)
                  withData("{}")
                  withSubmittedAt(OffsetDateTime.now().minusDays(1))
                  withConditionalReleaseDate(LocalDate.now().randomDateAfter(14))
                  withServiceOrigin(Cas2ServiceOrigin.BAIL)
                }
              }

              addStatusUpdates(submittedPrisonBailApplications.first().id, assessor)
            }
          }
        }
      }
    }

    @Nested
    inner class AsPrisonBailReferrer {

      @Test
      fun `View a list of all submitted prisonBail applications`() {
        val rawResponseBody = webTestClient.get()
          .uri("/cas2/applications?isSubmitted=true&applicationOrigin=prisonBail&limitByUser=false")
          .header("Authorization", "Bearer $jwtForNorwichUser")
          .exchange()
          .expectStatus()
          .isOk
          .returnResult<String>()
          .responseBody
          .blockFirst()

        val responseBody =
          jsonMapper.readValue(rawResponseBody, object : TypeReference<List<Cas2ApplicationSummaryDto>>() {})

        assertThat(responseBody.size).isEqualTo(6)
        assertThat(
          submittedPrisonBailApplications.map { it.id.toString() }.sorted(),
        ).isEqualTo(
          responseBody.map { it.id.toString() }.sorted(),
        )
      }

      fun `View detail all submitted prisonBail applications`() {
        submittedPrisonBailApplications.forEach { application ->
          val rawResponseBody = webTestClient.get()
            .uri("/cas2/application/${application.id}")
            .header("Authorization", "Bearer $jwtForNorwichUser")
            .exchange()
            .expectStatus()
            .isOk
            .returnResult<String>()
            .responseBody
            .blockFirst()

          val responseBody = jsonMapper.readValue(
            rawResponseBody,
            Cas2Application::class.java,
          )

          assertThat(responseBody).matches {
            application.id == it.id &&
              application.crn == it.person.crn &&
              application.createdAt.toInstant() == it.createdAt &&
              application.createdByUser.id == it.createdBy.id &&
              application.submittedAt?.toInstant() == it.submittedAt &&
              serializableToJsonNode(application.data) == serializableToJsonNode(it.data)
          }
        }
      }

      fun `Add a note to any application that is of origin prisonBail`() {
        submittedPrisonBailApplications.forEach { application ->
          val rawResponseBody = webTestClient.put()
            .uri("/cas2/application/${application.id}")
            .header("Authorization", "Bearer $jwtForNorwichUser")
            .bodyValue(
              UpdateCas2Application(
                data = mapOf("thingId" to 123),
                type = UpdateApplicationType.CAS2V2,
              ),
            )
            .exchange()
            .expectStatus()
            .isOk
            .returnResult<String>()
            .responseBody
            .blockFirst()

          val responseBody = jsonMapper.readValue(
            rawResponseBody,
            Application::class.java,
          )

          assertThat(responseBody).matches {
            application.id == it.id &&
              application.crn == it.person.crn &&
              application.createdAt.toInstant() == it.createdAt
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

  private fun produceAndPersistBasicApplication(
    crn: String,
    userEntity: Cas2UserEntity,
  ): Cas2ApplicationEntity {
    val application = cas2ApplicationEntityFactory.produceAndPersist {
      withCrn(crn)
      withCreatedByUser(userEntity)
      withData(
        data,
      )
      withServiceOrigin(Cas2ServiceOrigin.BAIL)
    }

    return application
  }
}
