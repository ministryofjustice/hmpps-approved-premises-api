package uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ServiceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1Assessment
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1AssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1AssessmentSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ExternalPremisesDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ReferralHistoryDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1RequestForPlacementOutcomeDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1StaffDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainAssessmentSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainAssessmentSummaryStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.ApplicationsTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.PersonTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.RisksTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.UserTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.AssessmentDecision as ApiAssessmentDecision
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentDecision as JpaAssessmentDecision

@Component
class Cas1AssessmentTransformer(
  private val jsonMapper: JsonMapper,
  private val applicationsTransformer: ApplicationsTransformer,
  private val cas1AssessmentClarificationNoteTransformer: Cas1AssessmentClarificationNoteTransformer,
  private val userTransformer: UserTransformer,
  private val personTransformer: PersonTransformer,
  private val risksTransformer: RisksTransformer,
  @Value($$"${url-templates.frontend.application}") private val cas1ApplicationUrlTemplate: String,
) {

  fun transformJpaToCas1Assessment(
    jpa: ApprovedPremisesAssessmentEntity,
    personInfo: PersonInfoResult,
  ): Cas1Assessment = Cas1Assessment(
    id = jpa.id,
    application = applicationsTransformer.transformJpaToCas1Application(
      jpa.application as ApprovedPremisesApplicationEntity,
      personInfo,
    ),
    createdAt = jpa.createdAt.toInstant(),
    allocatedAt = jpa.allocatedAt?.toInstant(),
    data = if (jpa.data != null) jsonMapper.readTree(jpa.data) else null,
    document = if (jpa.document != null) jsonMapper.readTree(jpa.document) else null,
    clarificationNotes = jpa.clarificationNotes.map(cas1AssessmentClarificationNoteTransformer::transformJpaToCas1ClarificationNote),
    allocatedToStaffMember = jpa.allocatedToUser?.let {
      userTransformer.transformCas1JpaToApi(it)
    },
    submittedAt = jpa.submittedAt?.toInstant(),
    decision = transformJpaDecisionToApi(jpa.decision),
    rejectionRationale = jpa.rejectionRationale,
    status = getStatusForCas1Assessment(jpa),
    createdFromAppeal = jpa.createdFromAppeal,
  )

  fun transformDomainToCas1AssessmentSummary(
    ase: DomainAssessmentSummary,
    personSummaryInfo: PersonSummaryInfoResult,
  ): Cas1AssessmentSummary = Cas1AssessmentSummary(
    id = ase.id,
    applicationId = ase.applicationId,
    createdAt = ase.createdAt,
    arrivalDate = ase.arrivalDate,
    status = getStatusForCas1Assessment(ase),
    decision = transformDomainSummaryDecisionToApi(ase.decision),
    risks = ase.riskRatings?.let {
      risksTransformer.transformDomainToApi(
        jsonMapper.readValue<PersonRisks>(it),
        ase.crn,
      )
    },
    person = personTransformer.personSummaryInfoResultToPersonSummary(personSummaryInfo),
    dueAt = ase.dueAt!!,
  )

  fun transformDomainToApiCas1ReferralHistory(
    entity: ApprovedPremisesAssessmentEntity,
    placementPairs: List<Cas1RequestForPlacementOutcomeDto>,
  ): List<Cas1ReferralHistoryDto> {
    val application = entity.cas1Application()

    val referralHistory = Cas1ReferralHistoryDto(
      id = entity.id,
      applicationId = entity.application.id,
      date = entity.submittedAt?.toLocalDate() ?: entity.createdAt.toLocalDate(),
      applicationStatus = application.status,
      type = ServiceType.CAS1,
      referralRejectionReason = null,
      localAuthorityArea = application.apArea?.name,
      pdu = application.cruManagementArea?.name,
      referredBy = transformToStaffDto(application.createdByUser),
      placementAddress = null,
      placementStatus = null,
      requestForPlacementStatus = null,
      uiUrl = cas1ApplicationUrlTemplate.replace("#id", entity.application.id.toString()),
      withdrawalReason = null,
    )

    return placementPairs.map {
      referralHistory.copy(
        date = it.dateApplied,
        placementAddress = toPlacementAddress(it.placement?.premises),
        placementStatus = it.placement?.status,
        requestForPlacementStatus = it.requestForPlacement?.status,
        withdrawalReason = it.requestForPlacement?.withdrawalReason,
        referralRejectionReason = it.requestForPlacement?.rejectionReason,
      )
    }.ifEmpty { listOf(referralHistory) }
  }

  private fun toPlacementAddress(premises: Cas1ExternalPremisesDto?): String? = listOfNotNull(
    premises?.addressLine1,
    premises?.town,
    premises?.postcode,
  ).takeIf { it.isNotEmpty() }?.joinToString(", ")

  fun transformCas1AssessmentStatusToDomainSummaryState(status: Cas1AssessmentStatus) = when (status) {
    Cas1AssessmentStatus.awaitingResponse -> DomainAssessmentSummaryStatus.AWAITING_RESPONSE
    Cas1AssessmentStatus.completed -> DomainAssessmentSummaryStatus.COMPLETED
    Cas1AssessmentStatus.reallocated -> DomainAssessmentSummaryStatus.REALLOCATED
    Cas1AssessmentStatus.inProgress -> DomainAssessmentSummaryStatus.IN_PROGRESS
    Cas1AssessmentStatus.notStarted -> DomainAssessmentSummaryStatus.NOT_STARTED
  }

  fun transformJpaDecisionToApi(decision: JpaAssessmentDecision?) = when (decision) {
    JpaAssessmentDecision.ACCEPTED -> ApiAssessmentDecision.accepted
    JpaAssessmentDecision.REJECTED -> ApiAssessmentDecision.rejected
    null -> null
  }

  private fun getStatusForCas1Assessment(entity: AssessmentEntity) = when {
    entity.decision !== null -> Cas1AssessmentStatus.completed
    entity.clarificationNotes.any { it.response == null } -> Cas1AssessmentStatus.awaitingResponse
    entity.reallocatedAt != null -> Cas1AssessmentStatus.reallocated
    entity.data != null -> Cas1AssessmentStatus.inProgress
    else -> Cas1AssessmentStatus.notStarted
  }

  private fun getStatusForCas1Assessment(ase: DomainAssessmentSummary): Cas1AssessmentStatus = when (ase.status) {
    DomainAssessmentSummaryStatus.COMPLETED -> Cas1AssessmentStatus.completed
    DomainAssessmentSummaryStatus.AWAITING_RESPONSE -> Cas1AssessmentStatus.awaitingResponse
    DomainAssessmentSummaryStatus.IN_PROGRESS -> Cas1AssessmentStatus.inProgress
    DomainAssessmentSummaryStatus.REALLOCATED -> Cas1AssessmentStatus.reallocated
    else -> Cas1AssessmentStatus.notStarted
  }

  private fun transformDomainSummaryDecisionToApi(decision: String?) = when (decision) {
    "ACCEPTED" -> ApiAssessmentDecision.accepted
    "REJECTED" -> ApiAssessmentDecision.rejected
    else -> null
  }

  fun transformToStaffDto(user: UserEntity) = Cas1StaffDto(user.name, user.deliusUsername, user.deliusStaffCode)
}
