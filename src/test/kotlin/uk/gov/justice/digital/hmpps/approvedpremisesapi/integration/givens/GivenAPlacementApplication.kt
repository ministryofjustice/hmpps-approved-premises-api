package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationTimelinessCategory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CruManagementAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringMultiCaseWithNumbers
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.roundNanosToMillisToAccountForLossOfPrecisionInPostgres
import java.time.LocalDate
import java.time.OffsetDateTime

@SuppressWarnings("LongParameterList")
fun IntegrationTestBase.givenAPlacementApplication(
  assessmentDecision: AssessmentDecision = AssessmentDecision.ACCEPTED,
  createdByUser: UserEntity,
  crn: String = randomStringMultiCaseWithNumbers(8),
  allocatedToUser: UserEntity? = null,
  submittedAt: OffsetDateTime? = null,
  decision: PlacementApplicationDecision? = null,
  decisionMadeAt: OffsetDateTime? = null,
  reallocated: Boolean = false,
  placementType: PlacementType? = PlacementType.ADDITIONAL_PLACEMENT,
  apArea: ApAreaEntity? = null,
  cruManagementArea: Cas1CruManagementAreaEntity? = null,
  dueAt: OffsetDateTime? = OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres(),
  name: String? = null,
  requiredQualification: UserQualification? = null,
  noticeType: Cas1ApplicationTimelinessCategory? = null,
  isWithdrawn: Boolean = false,
  application: ApprovedPremisesApplicationEntity? = null,
  apType: ApprovedPremisesType? = null,
  expectedArrival: LocalDate? = null,
  requestedDuration: Int? = null,
  automatic: Boolean = false,
): PlacementApplicationEntity {
  val userApArea = givenAnApArea()

  val (assessmentAllocatedToUser) = givenAUser(
    probationRegion = givenAProbationRegion(apArea = userApArea),
  )

  val assessmentCreatedByUser = userEntityFactory.produceAndPersist {
    withYieldedProbationRegion {
      probationRegionEntityFactory.produceAndPersist {
        withApArea(userApArea)
      }
    }
    withApArea(userApArea)
  }

  val application = application ?: givenAnAssessmentForApprovedPremises(
    decision = assessmentDecision,
    submittedAt = OffsetDateTime.now(),
    crn = crn,
    allocatedToUser = assessmentAllocatedToUser,
    createdByUser = assessmentCreatedByUser,
    apArea = apArea,
    cruManagementArea = cruManagementArea,
    name = name,
    requiredQualification = requiredQualification,
    noticeType = noticeType,
    apType = apType,
  ).second

  val placementApplication = placementApplicationFactory.produceAndPersist {
    withCreatedByUser(createdByUser)
    withAllocatedToUser(allocatedToUser)
    withApplication(application)
    withSubmittedAt(submittedAt)
    withDecision(decision)
    withDecisionMadeAt(decisionMadeAt)
    withPlacementType(placementType!!)
    if (reallocated) {
      withReallocatedAt(OffsetDateTime.now())
    }
    withDueAt(dueAt)
    withIsWithdrawn(isWithdrawn)
    withExpectedArrival(expectedArrival)
    withRequestedDuration(requestedDuration)
    withAutomatic(automatic)
  }

  return placementApplication
}

@SuppressWarnings("LongParameterList")
fun IntegrationTestBase.givenAPlacementApplication(
  assessmentDecision: AssessmentDecision = AssessmentDecision.ACCEPTED,
  createdByUser: UserEntity = givenAUser().first,
  crn: String = randomStringMultiCaseWithNumbers(8),
  allocatedToUser: UserEntity? = null,
  submittedAt: OffsetDateTime? = null,
  decision: PlacementApplicationDecision? = null,
  reallocated: Boolean = false,
  placementType: PlacementType? = PlacementType.ADDITIONAL_PLACEMENT,
  application: ApprovedPremisesApplicationEntity? = null,
  expectedArrival: LocalDate? = null,
  requestedDuration: Int? = null,
  automatic: Boolean = false,
  block: (placementApplicationEntity: PlacementApplicationEntity) -> Unit = { },
): PlacementApplicationEntity {
  val placementApplication = givenAPlacementApplication(
    assessmentDecision = assessmentDecision,
    createdByUser = createdByUser,
    crn = crn,
    allocatedToUser = allocatedToUser,
    submittedAt = submittedAt,
    decision = decision,
    reallocated = reallocated,
    placementType = placementType,
    dueAt = OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres(),
    application = application,
    isWithdrawn = false,
    expectedArrival = expectedArrival,
    requestedDuration = requestedDuration,
    automatic = automatic,
  )
  block(placementApplication)
  return placementApplication
}
