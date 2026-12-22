package uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity

import io.hypersistence.utils.hibernate.type.json.JsonType
import jakarta.persistence.Convert
import jakarta.persistence.DiscriminatorColumn
import jakarta.persistence.DiscriminatorValue
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.Inheritance
import jakarta.persistence.InheritanceType
import jakarta.persistence.JoinColumn
import jakarta.persistence.LockModeType
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.PrimaryKeyJoinColumn
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.Immutable
import org.hibernate.annotations.Type
import org.springframework.data.domain.Limit
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationTimelinessCategory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ApplicationUserDetailsEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CruManagementAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1ReleaseType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1RequestForPlacementService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ProbationDeliveryUnitEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesApplicationStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Repository
interface ApplicationRepository : JpaRepository<ApplicationEntity, UUID> {

  companion object {
    const val APPLICATION_EXPIRY_DAYS = 365
  }

  @Query(
    """
SELECT
    CAST(a.id AS TEXT) as id,
    a.crn,
    CAST(a.created_by_user_id AS TEXT) as createdByUserId,
    u.name as createdByUserName,
    a.created_at as createdAt,
    a.submitted_at as submittedAt,
    apa.is_womens_application as isWomensApplication,
    (apa.ap_type = 'PIPE') as isPipeApplication,
    apa.arrival_date as arrivalDate,
    CAST(apa.risk_ratings AS TEXT) as riskRatings,
    apa.status as status,
    apa.risk_ratings -> 'tier' -> 'value' ->> 'level' as tier,
    (cases.tier_v2->>'tierScore')::text AS personTierV2Score,
    (cases.tier_v3->>'tierScore')::text AS personTierV3Score,
    apa.is_withdrawn as isWithdrawn,
    apa.release_type as releaseType,
    (
        (select count(1) from placement_applications where application_id = a.id) > 0 OR 
        (select count(1) from placement_requests where application_id = a.id) > 0
    ) as hasRequestsForPlacement
FROM approved_premises_applications apa
LEFT JOIN applications a ON a.id = apa.id
LEFT JOIN users u on u.id = a.created_by_user_id
LEFT OUTER JOIN cases ON cases.crn = a.crn
WHERE apa.is_inapplicable IS NOT TRUE 
AND (
      :crnOrName IS NULL OR 
      (
        a.crn = UPPER(:crnOrName) OR UPPER(apa.name) LIKE UPPER('%' || :crnOrName || '%')
      )
)
AND (
    :statusProvided is false OR apa.status IN (:status)
)
AND (
    (CAST(:apAreaId AS uuid) IS NULL) OR (apa.ap_area_id = :apAreaId)
)
AND (
    (:releaseType IS NULL) OR (apa.release_type = :releaseType)
)
AND (
    (:createdByUserId IS NULL) OR (a.created_by_user_id = :createdByUserId)
)
""",
    countQuery = """
    SELECT COUNT(*)
      FROM approved_premises_applications apa
      LEFT JOIN applications a ON a.id = apa.id
      WHERE apa.is_inapplicable IS NOT TRUE
      AND (
        :crnOrName IS NULL OR 
        (
          a.crn = UPPER(:crnOrName) OR UPPER(apa.name) LIKE UPPER('%' || :crnOrName || '%')
        )
      )
      AND (
          :statusProvided is false OR apa.status IN (:status)
      )
      AND (
          (CAST(:apAreaId AS uuid) IS NULL) OR (apa.ap_area_id = :apAreaId)
      )
      AND (
          (:releaseType IS NULL) OR (apa.release_type = :releaseType)
      )
    """,
    nativeQuery = true,
  )
  fun findAllApprovedPremisesSummaries(
    pageable: Pageable?,
    crnOrName: String?,
    statusProvided: Boolean,
    status: List<String>,
    apAreaId: UUID?,
    releaseType: String?,
    createdByUserId: UUID?,
  ): Page<ApprovedPremisesApplicationSummary>

  @Query(
    value = """
    SELECT 
     CAST(id AS text) as id,
     noms_number as nomsNumber
    FROM applications 
    WHERE UPPER(crn) = UPPER(:crn) AND UPPER(noms_number) = UPPER(:nomsNumber)
    """,
    nativeQuery = true,
  )
  fun findByCrnAndNoms(crn: String, nomsNumber: String): List<CrnSearchResult>

  interface CrnSearchResult {
    fun getId(): String
    fun getNomsNumber(): String
  }

  @Query(
    """
SELECT
    CAST(a.id AS TEXT) as id,
    a.crn,
    CAST(a.created_by_user_id AS TEXT) as createdByUserId,
    a.created_at as createdAt,
    a.submitted_at as submittedAt,
    apa.is_womens_application as isWomensApplication,
    (apa.ap_type = 'PIPE') as isPipeApplication,
    apa.arrival_date as arrivalDate,
    apa.status as status,
    CAST(apa.risk_ratings AS TEXT) as riskRatings,
    apa.is_withdrawn as isWithdrawn,
    (
        (select count(1) from placement_applications where application_id = a.id) > 0 OR 
        (select count(1) from placement_requests where application_id = a.id) > 0
    ) as hasRequestsForPlacement
FROM approved_premises_applications apa
LEFT JOIN applications a ON a.id = apa.id
WHERE a.created_by_user_id = :userId 
AND apa.is_inapplicable IS NOT TRUE 
AND apa.is_withdrawn = FALSE;
""",
    nativeQuery = true,
  )
  fun findNonWithdrawnApprovedPremisesSummariesForUser(userId: UUID): List<ApprovedPremisesApplicationSummary>

  @Query(
    """
SELECT
    CAST(a.id AS TEXT) as id,
    a.crn,
    CAST(a.created_by_user_id AS TEXT) as createdByUserId,
    a.created_at as createdAt,
    a.submitted_at as submittedAt,
    ass.submitted_at as latestAssessmentSubmittedAt,
    ass.decision as latestAssessmentDecision,
    (SELECT COUNT(1) FROM assessment_clarification_notes acn WHERE acn.assessment_id = ass.id AND acn.response IS NULL) > 0 as latestAssessmentHasClarificationNotesWithoutResponse,
    (SELECT COUNT(1) FROM cas3_bookings b WHERE b.application_id = taa.id) > 0 as hasBooking,
    CAST(taa.risk_ratings AS TEXT) as riskRatings
FROM temporary_accommodation_applications taa 
LEFT JOIN applications a ON a.id = taa.id 
LEFT JOIN assessments ass ON ass.application_id = taa.id AND ass.reallocated_at IS NULL 
WHERE a.created_by_user_id = :userId and a.deleted_at IS NULL
""",
    nativeQuery = true,
  )
  fun findAllTemporaryAccommodationSummariesCreatedByUser(userId: UUID): List<TemporaryAccommodationApplicationSummary>

  @Query("SELECT DISTINCT(a.nomsNumber) FROM ApplicationEntity a WHERE a.nomsNumber IS NOT NULL")
  fun getDistinctNomsNumbers(): List<String>

  @Query("SELECT taa FROM TemporaryAccommodationApplicationEntity taa WHERE taa.id = :id")
  fun findTemporaryAccommodationApplicationById(id: UUID): TemporaryAccommodationApplicationEntity?

  @Query(
    "SELECT * FROM  temporary_accommodation_applications taa " +
      "LEFT JOIN applications a ON a.id = taa.id " +
      "WHERE taa.name IS NULL",
    nativeQuery = true,
  )
  fun <T : ApplicationEntity> findAllTemporaryAccommodationApplicationsAndNameNull(
    type: Class<T>,
    pageable: Pageable?,
  ): Slice<TemporaryAccommodationApplicationEntity>

  @Modifying
  @Query(
    """
    UPDATE ApprovedPremisesApplicationEntity ap set 
    ap.eventNumber = :eventNumber,
    ap.offenceId = :offenceId,
    ap.convictionId = :convictionId
    where ap.id = :applicationId
    """,
  )
  fun updateEventNumber(applicationId: UUID, eventNumber: String, offenceId: String, convictionId: Long)

  @Modifying
  @Query(
    """
    UPDATE applications set 
    noms_number = :nomsNumber
    where id = :applicationId
    """,
    nativeQuery = true,
  )
  fun updateNomsNumber(applicationId: UUID, nomsNumber: String)

  @Query(
    """
      SELECT distinct(application_id)
      FROM domain_events de
      JOIN approved_premises_applications apa
        ON de.application_id = apa.id
      WHERE
        de.type = 'APPROVED_PREMISES_APPLICATION_ASSESSED'
        AND de.data -> 'eventDetails' ->> 'decision' = 'ACCEPTED'
        AND apa.status <> 'EXPIRED'
        AND de.occurred_at < current_date - :expiryDays
    """,
    nativeQuery = true,
  )
  fun findAllExpiredApplications(expiryDays: Int): List<UUID>
}

@Repository
interface ApprovedPremisesApplicationRepository : JpaRepository<ApprovedPremisesApplicationEntity, UUID> {
  fun existsApprovedPremisesApplicationEntityByCrn(crn: String): Boolean

  fun findByCrn(crn: String): List<ApprovedPremisesApplicationEntity>

  fun findByCrnAndSubmittedAtIsNotNull(crn: String, limit: Limit): List<ApprovedPremisesApplicationEntity>

  fun findByCrnOrderByCreatedAtDesc(crn: String): List<ApprovedPremisesApplicationEntity>

  @Query(
    """
    SELECT a.id
    FROM applications a
    JOIN approved_premises_applications ap ON a.id = ap.id
    WHERE ap.status = 'STARTED' 
    AND a.created_at <= CURRENT_TIMESTAMP - INTERVAL '180 days'
    """,
    nativeQuery = true,
  )
  fun findIdsForUnsubmittedApplicationsOlderThanSixMonths(): List<UUID>
}

@Repository
interface TemporaryAccommodationApplicationRepository : JpaRepository<TemporaryAccommodationApplicationEntity, UUID> {
  fun findByCrnOrderByCreatedAtDesc(crn: String): List<TemporaryAccommodationApplicationEntity>
}

@Repository
interface LockableApplicationRepository : JpaRepository<LockableApplicationEntity, UUID> {
  @Query("SELECT a FROM LockableApplicationEntity a WHERE a.id = :id")
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  fun acquirePessimisticLock(id: UUID): LockableApplicationEntity?
}

@SuppressWarnings("LongParameterList")
@Entity
@Table(name = "applications")
@DiscriminatorColumn(name = "service")
@Inheritance(strategy = InheritanceType.JOINED)
abstract class ApplicationEntity(
  @Id
  val id: UUID,

  val crn: String,

  @ManyToOne
  @JoinColumn(name = "created_by_user_id")
  val createdByUser: UserEntity,

  @Type(JsonType::class)
  var data: String?,

  @Type(JsonType::class)
  var document: String?,

  val createdAt: OffsetDateTime,
  var submittedAt: OffsetDateTime?,
  var deletedAt: OffsetDateTime?,

  @OneToMany(mappedBy = "application")
  var assessments: MutableList<AssessmentEntity>,

  var nomsNumber: String?,

  @Version
  var version: Long = 1,
) {
  fun isSubmitted() = submittedAt != null
  fun getLatestAssessment() = this.assessments.maxByOrNull { it.createdAt }
}

@SuppressWarnings("LongParameterList")
@Entity
@DiscriminatorValue("approved-premises")
@Table(name = "approved_premises_applications")
@PrimaryKeyJoinColumn(name = "id")
class ApprovedPremisesApplicationEntity(
  id: UUID,
  crn: String,
  createdByUser: UserEntity,
  data: String?,
  document: String?,
  createdAt: OffsetDateTime,
  submittedAt: OffsetDateTime?,
  deletedAt: OffsetDateTime?,
  assessments: MutableList<AssessmentEntity>,
  var isWomensApplication: Boolean?,
  @Deprecated("Use noticeType=emergency instead")
  var isEmergencyApplication: Boolean?,
  @Enumerated(value = EnumType.STRING)
  var apType: ApprovedPremisesType,
  var isInapplicable: Boolean?,
  var isWithdrawn: Boolean,
  var withdrawalReason: String?,
  var otherWithdrawalReason: String?,
  val convictionId: Long,
  val eventNumber: String,
  val offenceId: String,
  nomsNumber: String?,
  /**
   * Contains ROSH Risks, Tier, Risk Flags and MAPPA captured when the application was created
   */
  @Type(JsonType::class)
  @Convert(disableConversion = true)
  val riskRatings: PersonRisks?,
  @OneToMany(mappedBy = "application")
  val teamCodes: MutableList<ApplicationTeamCodeEntity>,
  @OneToMany(mappedBy = "application")
  var placementRequests: MutableList<PlacementRequestEntity>,
  /**
   * Will never be null once application is submitted
   */
  @Enumerated(value = EnumType.STRING)
  var releaseType: Cas1ReleaseType?,
  /**
   * Will never be null once application is submitted
   */
  var sentenceType: String?,
  /**
   * Can be null for submitted applications
   */
  var situation: String?,
  /**
   * If a request for placement was made in the original application, this value
   * will provide the requested arrival date at midnight in UTC
   * (See [Cas1ApplicationCreationService.getArrivalDate])
   */
  @Deprecated("Use expectedArrivalDate instead, which has been backfilled")
  var arrivalDate: OffsetDateTime?,
  /**
   * The duration agreed by the applicant. This is typically the default duration
   * for the corresponding apType, but the applicant will have the option to
   * modify this if they've specified an arrival date
   *
   * Note that this will be populated even if the applicant didn't make a request
   * for a placement as part of the original application (i.e. arrivalDate is null)
   */
  var requestedPlacementDuration: Int?,
  /**
   * Default duration calculated for placements based upon logic defined in [Cas1RequestForPlacementService.defaultDurations]
   *
   * Will be provided even if a request for placement was not made in the application
   * (i.e. no arrival date has been provided)
   *
   * added in 2026-08 and has not been backfilled
   */
  var calculatedPlacementDuration: Int?,
  /**
   * The offender name. This should only be used for search purposes (i.e. SQL)
   * If returning the offender name to the user, use the [OffenderService], which
   * will also consider any LAO restrictions
   */
  @Deprecated("To be replaced by [CaseEntity]")
  var name: String,
  var targetLocation: String?,
  @Enumerated(value = EnumType.STRING)
  var status: ApprovedPremisesApplicationStatus,
  var inmateInOutStatusOnSubmission: String?,
  /**
   * The geographic AP Area associated with the applicant
   */
  @ManyToOne
  @JoinColumn(name = "ap_area_id")
  var apArea: ApAreaEntity?,
  /**
   * The CRU Management Area responsible for this application
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "cas1_cru_management_area_id")
  var cruManagementArea: Cas1CruManagementAreaEntity?,
  @OneToOne
  @JoinColumn(name = "applicant_cas1_application_user_details_id")
  var applicantUserDetails: Cas1ApplicationUserDetailsEntity?,
  var caseManagerIsNotApplicant: Boolean?,
  @OneToOne
  @JoinColumn(name = "case_manager_cas1_application_user_details_id")
  var caseManagerUserDetails: Cas1ApplicationUserDetailsEntity?,
  @Enumerated(value = EnumType.STRING)
  var noticeType: Cas1ApplicationTimelinessCategory?,
  var licenceExpiryDate: LocalDate?,
  var expiredReason: String?,
  var referredBy: String?,
  var referralContext: String?,
  /**
   * An application is exceptional if the case does not meet the CAS1 eligibility criteria,
   * but a senior manager has agreed that the application can proceed
   *
   * added in 2026-08 and has not been backfilled
   */
  var isExceptional: Boolean?,
  /**
   * The requested arrival date if a placement was requested in the original application.
   */
  var expectedArrivalDate: LocalDate? = null,
  var eligibilityOverrideReason: String? = null,
  var eligibilityOverrideSupportingInformation: String? = null,
  var eligibilityOverrideApprovingManagerName: String? = null,
  var eligibilityOverrideApprovalDate: LocalDate? = null,
) : ApplicationEntity(
  id,
  crn,
  createdByUser,
  data,
  document,
  createdAt,
  submittedAt,
  deletedAt,
  assessments,
  nomsNumber,
) {
  val isPipeApplication: Boolean
    get() = apType == ApprovedPremisesType.PIPE
  val isEsapApplication: Boolean
    get() = apType == ApprovedPremisesType.ESAP

  fun getLatestPlacementRequest(): PlacementRequestEntity? = this.placementRequests.maxByOrNull { it.createdAt }
  val hasArrivalWithin28Days: Boolean
    get() = arrivalDate?.toLocalDate()?.let { arrival ->
      val today = LocalDate.now()
      !arrival.isAfter(today.plusDays(28))
    } ?: false

  fun hasInitialRequestForPlacement() = expectedArrivalDate != null
  override fun getLatestAssessment(): ApprovedPremisesAssessmentEntity? = this.assessments.maxByOrNull { it.createdAt } as ApprovedPremisesAssessmentEntity?
}

@Repository
interface ApplicationTeamCodeRepository : JpaRepository<ApplicationTeamCodeEntity, UUID>

@Entity
@Table(name = "approved_premises_application_team_codes")
data class ApplicationTeamCodeEntity(
  @Id
  val id: UUID,
  @ManyToOne
  @JoinColumn(name = "application_id")
  val application: ApprovedPremisesApplicationEntity,
  val teamCode: String,
)

@SuppressWarnings("LongParameterList")
@Entity
@DiscriminatorValue("temporary-accommodation")
@Table(name = "temporary_accommodation_applications")
@PrimaryKeyJoinColumn(name = "id")
class TemporaryAccommodationApplicationEntity(
  id: UUID,
  crn: String,
  createdByUser: UserEntity,
  data: String?,
  document: String?,
  createdAt: OffsetDateTime,
  submittedAt: OffsetDateTime?,
  deletedAt: OffsetDateTime?,
  assessments: MutableList<AssessmentEntity>,
  nomsNumber: String?,
  val convictionId: Long,
  val eventNumber: String,
  val offenceId: String,
  @Type(JsonType::class)
  @Convert(disableConversion = true)
  val riskRatings: PersonRisks?,
  @ManyToOne
  @JoinColumn(name = "probation_region_id")
  var probationRegion: ProbationRegionEntity,
  var arrivalDate: OffsetDateTime?,
  var isRegisteredSexOffender: Boolean?,
  var isHistoryOfSexualOffence: Boolean?,
  var isConcerningSexualBehaviour: Boolean?,
  var needsAccessibleProperty: Boolean?,
  var hasHistoryOfArson: Boolean?,
  var isConcerningArsonBehaviour: Boolean?,
  var isDutyToReferSubmitted: Boolean?,
  var dutyToReferSubmissionDate: LocalDate?,
  var dutyToReferOutcome: String?,
  var isEligible: Boolean?,
  var eligibilityReason: String?,
  var dutyToReferLocalAuthorityAreaName: String?,
  var prisonNameOnCreation: String?,
  var personReleaseDate: LocalDate?,
  var name: String?,
  var prisonReleaseTypes: String?,
  /**
   * Populated as of 2024-08-14, cannot be easily backfilled
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "probation_delivery_unit_id")
  var probationDeliveryUnit: ProbationDeliveryUnitEntity?,
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "previous_referral_probation_region_id")
  var previousReferralProbationRegion: ProbationRegionEntity?,
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "previous_referral_probation_delivery_unit_id")
  var previousReferralProbationDeliveryUnit: ProbationDeliveryUnitEntity?,
  var referredBy: String?,
  var referralContext: String?,
  var eligibilityOverrideReason: String? = null,
  var eligibilityOverrideSupportingInformation: String? = null,
  var eligibilityOverrideApprovingManagerName: String? = null,
) : ApplicationEntity(
  id,
  crn,
  createdByUser,
  data,
  document,
  createdAt,
  submittedAt,
  deletedAt,
  assessments,
  nomsNumber,
) {
  override fun getLatestAssessment(): TemporaryAccommodationAssessmentEntity? = this.assessments
    .filterIsInstance<TemporaryAccommodationAssessmentEntity>()
    .maxByOrNull { it.createdAt }

  fun getStatus(): ApplicationStatus = when {
    getLatestAssessment()?.clarificationNotes?.any { it.response == null } == true -> ApplicationStatus.requestedFurtherInformation
    this.submittedAt !== null -> ApplicationStatus.submitted
    else -> ApplicationStatus.inProgress
  }
}

/**
 * Provides a version of the ApplicationEntity with no relationships, allowing
 * us to lock the applications table only without JPA/Hibernate attempting to
 * lock all eagerly loaded relationships
 */
@Entity
@Table(name = "applications")
@Immutable
class LockableApplicationEntity(
  @Id
  val id: UUID,
)

interface ApplicationSummary {
  fun getId(): UUID
  fun getCrn(): String
  fun getCreatedByUserId(): UUID
  fun getCreatedAt(): Instant
  fun getSubmittedAt(): Instant?
  fun getRiskRatings(): String?
}

interface ApprovedPremisesApplicationSummary : ApplicationSummary {
  fun getIsWomensApplication(): Boolean?
  fun getIsPipeApplication(): Boolean?
  fun getIsEmergencyApplication(): Boolean?
  fun getIsEsapApplication(): Boolean?
  fun getArrivalDate(): Instant?
  fun getTier(): String?
  fun getStatus(): String
  fun getIsWithdrawn(): Boolean
  fun getReleaseType(): String?
  fun getHasRequestsForPlacement(): Boolean
  fun getCreatedByUserName(): String?
}

interface TemporaryAccommodationApplicationSummary : ApplicationSummary {
  fun getLatestAssessmentSubmittedAt(): Instant?
  fun getLatestAssessmentDecision(): AssessmentDecision?
  fun getLatestAssessmentHasClarificationNotesWithoutResponse(): Boolean
  fun getHasBooking(): Boolean
}
