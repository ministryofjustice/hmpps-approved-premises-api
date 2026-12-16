package uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model

import io.swagger.v3.oas.annotations.media.Schema
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationUserDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1CruManagementArea

@Schema(deprecated = true, description = "Use Cas1Application")
data class ApprovedPremisesApplication(

  val createdByUserId: java.util.UUID,

  val status: ApprovedPremisesApplicationStatus,

  val isWomensApplication: Boolean? = null,

  val isEmergencyApplication: Boolean? = null,

  val apType: ApType? = null,

  val arrivalDate: java.time.Instant? = null,

  @Schema(description = "Contains ROSH Risks, Tier, Risk Flags and MAPPA captured when the application was created")
  val risks: PersonRisks? = null,

  val `data`: Any? = null,

  val document: Any? = null,

  val assessmentId: java.util.UUID? = null,

  val assessmentDecision: AssessmentDecision? = null,

  val assessmentDecisionDate: java.time.LocalDate? = null,

  val submittedAt: java.time.Instant? = null,

  val personStatusOnSubmission: PersonStatus? = null,

  val apArea: ApArea? = null,

  val cruManagementArea: Cas1CruManagementArea? = null,

  val applicantUserDetails: Cas1ApplicationUserDetails? = null,

  @Schema(description = "If true, caseManagerUserDetails will provide case manager details. Otherwise, applicantUserDetails can be used for case manager details")
  val caseManagerIsNotApplicant: Boolean? = null,

  val caseManagerUserDetails: Cas1ApplicationUserDetails? = null,

  val licenceExpiryDate: java.time.LocalDate? = null,

  val releaseType: ReleaseTypeOption? = null,

  val sentenceType: SentenceTypeOption? = null,

  val createdByUserName: String? = null,

  val referredBy: String? = null,

  val referralContext: String? = null,

  override val type: String,

  override val id: java.util.UUID,

  override val person: Person,

  override val createdAt: java.time.Instant,
) : Application
