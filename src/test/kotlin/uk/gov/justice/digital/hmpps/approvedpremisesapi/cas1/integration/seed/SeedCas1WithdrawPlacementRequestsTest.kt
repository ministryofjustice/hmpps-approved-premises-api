package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.integration.seed

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.data.repository.findByIdOrNull
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ApplicationUserDetailsEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ReleaseType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestWithdrawalReason
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.seed.Cas1WithdrawPlacementRequestSeedSeedCsvRow
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.community.OffenderDetailSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.CsvBuilder
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.Cas1NotifyTemplates
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PlacementApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PlacementRequestEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenACas1CruManagementArea
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnApArea
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnOffender
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.seed.SeedTestBase
import java.time.LocalDate
import java.time.OffsetDateTime

@TestInstance(TestInstance.Lifecycle.PER_METHOD)
class SeedCas1WithdrawPlacementRequestsTest : SeedTestBase() {

  @Test
  fun `Errors if placement request not linked to placement application`() {
    givenAUser { applicant, _ ->
      givenAnOffender { offenderDetails, _ ->
        val (application, _) = createApplicationAndAssessment(applicant, applicant, offenderDetails)

        val placementRequest = createPlacementRequest(application)

        seed(
          SeedFileType.approvedPremisesWithdrawPlacementRequest,
          rowsToCsv(
            listOf(
              Cas1WithdrawPlacementRequestSeedSeedCsvRow(
                placementRequest.id,
                PlacementRequestWithdrawalReason.DUPLICATE_PLACEMENT_REQUEST,
              ),
            ),
          ),
        )

        assertThat(logEntries).anyMatch {
          it.level == "error" &&
            it.message == "Error on row 1:" &&
            it.throwable != null &&
            it.throwable.message == "Withdraw placement request seed job should only be used for placement_requests linked to a placement_application"
        }
      }
    }
  }

  @Test
  fun `Withdraws requested placement request, leaving others unmodified`() {
    givenAUser { applicant, _ ->
      givenAnOffender { offenderDetails, _ ->
        val (application, _) = createApplicationAndAssessment(applicant, applicant, offenderDetails)

        val placementApplication1 = createPlacementApplication(application)
        val placementRequest1 = createPlacementRequest(application) {
          withExpectedArrival(LocalDate.of(2023, 1, 1))
          withPlacementApplication(placementApplication1)
        }
        val placementApplication2 = createPlacementApplication(application)
        val placementRequest2 = createPlacementRequest(application) {
          withExpectedArrival(LocalDate.of(2023, 1, 10))
          withPlacementApplication(placementApplication2)
        }
        val placementApplication3 = createPlacementApplication(application)
        val placementRequest3 = createPlacementRequest(application) {
          withExpectedArrival(LocalDate.of(2023, 1, 20))
          withPlacementApplication(placementApplication3)
        }

        seed(
          SeedFileType.approvedPremisesWithdrawPlacementRequest,
          rowsToCsv(
            listOf(
              Cas1WithdrawPlacementRequestSeedSeedCsvRow(
                placementRequest1.id,
                PlacementRequestWithdrawalReason.DUPLICATE_PLACEMENT_REQUEST,
              ),
              Cas1WithdrawPlacementRequestSeedSeedCsvRow(
                placementRequest3.id,
                PlacementRequestWithdrawalReason.ERROR_IN_PLACEMENT_REQUEST,
              ),
            ),
          ),
        )

        assertPlacementApplicationNotWithdrawn(placementApplication1)
        assertPlacementApplicationNotWithdrawn(placementApplication2)
        assertPlacementApplicationNotWithdrawn(placementApplication3)

        assertPlacementRequestWithdrawn(placementRequest1, PlacementRequestWithdrawalReason.DUPLICATE_PLACEMENT_REQUEST)
        assertPlacementRequestNotWithdrawn(placementRequest2)
        assertPlacementRequestWithdrawn(placementRequest3, PlacementRequestWithdrawalReason.ERROR_IN_PLACEMENT_REQUEST)

        val cruEmail = application.cruManagementArea!!.emailAddress!!
        emailAsserter.assertEmailsRequestedCount(2)
        assertMatchRequestWithdrawnEmail(cruEmail, placementRequest1)
        assertMatchRequestWithdrawnEmail(cruEmail, placementRequest3)

        val notes = applicationTimelineNoteRepository.findApplicationTimelineNoteEntitiesByApplicationIdAndDeletedAtIsNull(application.id)
        assertThat(notes).hasSize(2)
        assertThat(notes)
          .extracting("body")
          .contains(
            "The Match Request for arrival date Sunday 1 January 2023 has been withdrawn by Application Support " +
              "as the CRU has indicated that it is no longer required. Withdrawal reason is 'Duplicate placement request'",
          )
        assertThat(notes)
          .extracting("body")
          .contains(
            "The Match Request for arrival date Friday 20 January 2023 has been withdrawn by Application Support " +
              "as the CRU has indicated that it is no longer required. Withdrawal reason is 'Error in placement request'",
          )
      }
    }
  }

  private fun assertMatchRequestWithdrawnEmail(emailAddress: String, placementRequest: PlacementRequestEntity) = emailAsserter.assertEmailRequested(
    emailAddress,
    Cas1NotifyTemplates.MATCH_REQUEST_WITHDRAWN_V2,
    mapOf("startDate" to placementRequest.expectedArrival.toString()),
  )

  private fun assertPlacementApplicationNotWithdrawn(placementApplication: PlacementApplicationEntity) {
    val updatedPlacementApplication = placementApplicationRepository.findByIdOrNull(placementApplication.id)!!
    assertThat(updatedPlacementApplication.isWithdrawn).isFalse()
    assertThat(updatedPlacementApplication.withdrawalReason).isNull()
  }

  private fun assertPlacementRequestWithdrawn(placementRequest: PlacementRequestEntity, reason: PlacementRequestWithdrawalReason) {
    val updatedPlacementRequest = placementRequestRepository.findByIdOrNull(placementRequest.id)!!
    assertThat(updatedPlacementRequest.isWithdrawn).isEqualTo(true)
    assertThat(updatedPlacementRequest.withdrawalReason).isEqualTo(reason)
  }

  private fun assertPlacementRequestNotWithdrawn(placementRequest: PlacementRequestEntity) {
    val updatedPlacementRequest = placementRequestRepository.findByIdOrNull(placementRequest.id)!!
    assertThat(updatedPlacementRequest.isWithdrawn).isEqualTo(false)
  }

  @SuppressWarnings("LongParameterList")
  private fun createApplicationAndAssessment(
    applicant: UserEntity,
    assignee: UserEntity,
    offenderDetails: OffenderDetailSummary,
    assessmentSubmitted: Boolean = true,
    assessmentAllocatedTo: UserEntity? = null,
    caseManager: Cas1ApplicationUserDetailsEntity? = null,
  ): Pair<ApprovedPremisesApplicationEntity, AssessmentEntity> {
    val apArea = givenAnApArea()

    val application = approvedPremisesApplicationEntityFactory.produceAndPersist {
      withCrn(offenderDetails.otherIds.crn)
      withCreatedByUser(applicant)
      withSubmittedAt(OffsetDateTime.now())
      withApArea(apArea)
      withReleaseType(Cas1ReleaseType.licence)
      withCaseManagerUserDetails(caseManager)
      withCaseManagerIsNotApplicant(caseManager != null)
      withCruManagementArea(givenACas1CruManagementArea())
    }

    val assessment = approvedPremisesAssessmentEntityFactory.produceAndPersist {
      withAllocatedToUser(assignee)
      withApplication(application)
      withSubmittedAt(if (assessmentSubmitted) OffsetDateTime.now() else null)
      withAllocatedToUser(assessmentAllocatedTo)
    }

    application.assessments.add(assessment)

    return Pair(application, assessment)
  }

  private fun createPlacementApplication(
    application: ApprovedPremisesApplicationEntity,
    isSubmitted: Boolean = true,
    configuration: (PlacementApplicationEntityFactory.() -> Unit)? = null,
  ) = placementApplicationFactory.produceAndPersist {
    withCreatedByUser(application.createdByUser)
    withApplication(application)
    withSubmittedAt(if (isSubmitted) OffsetDateTime.now() else null)
    withDecision(if (isSubmitted) PlacementApplicationDecision.ACCEPTED else null)
    withPlacementType(PlacementType.ADDITIONAL_PLACEMENT)
    configuration?.invoke(this)
    withExpectedArrival(if (isSubmitted) LocalDate.now() else null)
    withRequestedDuration(if (isSubmitted) 2 else null)
  }

  private fun createPlacementRequest(
    application: ApprovedPremisesApplicationEntity,
    configuration: (PlacementRequestEntityFactory.() -> Unit)? = null,
  ) = placementRequestFactory.produceAndPersist {
    val assessment = application.assessments[0] as ApprovedPremisesAssessmentEntity

    val placementRequirements = placementRequirementsFactory.produceAndPersist {
      withApplication(application)
      withAssessment(assessment)
      withPostcodeDistrict(postCodeDistrictFactory.produceAndPersist())
      withDesirableCriteria(
        cas1CharacteristicEntityFactory.produceAndPersistMultiple(5),
      )
      withEssentialCriteria(
        cas1CharacteristicEntityFactory.produceAndPersistMultiple(3),
      )
    }

    withApplication(application)
    withAssessment(assessment)
    withPlacementRequirements(placementRequirements)
    configuration?.invoke(this)
  }

  private fun rowsToCsv(rows: List<Cas1WithdrawPlacementRequestSeedSeedCsvRow>): String {
    val builder = CsvBuilder()
      .withUnquotedFields(
        "placement_request_id",
        "withdrawal_reason",
      )
      .newRow()

    rows.forEach {
      builder
        .withQuotedField(it.placementRequestId.toString())
        .withQuotedField(it.withdrawalReason.name)
        .newRow()
    }

    return builder.build()
  }
}
