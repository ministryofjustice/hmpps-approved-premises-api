package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity

import com.fasterxml.jackson.annotation.JsonCreator
import io.hypersistence.utils.hibernate.type.json.JsonType
import jakarta.persistence.CascadeType
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.LockModeType
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import org.hibernate.annotations.SQLOrder
import org.hibernate.annotations.Type
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.Cas2StaffMember
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2CohortDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.ForbiddenProblem
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Suppress("TooManyFunctions")
@Repository
interface Cas2ApplicationRepository : JpaRepository<Cas2ApplicationEntity, UUID> {
  fun findFirstByNomsNumberAndServiceOriginAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(nomsNumber: String, serviceOrigin: Cas2ServiceOrigin): Cas2ApplicationEntity?
  fun findByIdAndServiceOriginAndSubmittedAtIsNotNull(id: UUID, serviceOrigin: Cas2ServiceOrigin): Cas2ApplicationEntity?
  fun findByIdAndServiceOrigin(id: UUID, serviceOrigin: Cas2ServiceOrigin): Cas2ApplicationEntity?
  fun findAllByCrnAndSubmittedAtIsNotNullAndAssessmentIdIsNotNull(crn: String): List<Cas2ApplicationEntity>

  @Query(
    "SELECT a FROM Cas2ApplicationEntity a WHERE a.crn = :crn and a.cohort in :cohorts and a.abandonedAt is null order by a.createdAt desc",
  )
  fun findByCrnAndCohortsNewestFirstExcludeAbandoned(crn: String, cohorts: List<Cas2Cohort>): List<Cas2ApplicationEntity>

  @Query(
    "SELECT id, application_origin FROM cas_2_applications WHERE cohort IS NULL",
    nativeQuery = true,
  )
  fun findIdAndApplicationOriginByCohortIsNull(): List<Cas2IdApplicationOriginEntity>

  @Modifying
  @Query("UPDATE cas_2_applications SET cohort = :cohort WHERE id = :id", nativeQuery = true)
  fun updateCohort(id: UUID, cohort: String)

  @Query(
    "SELECT a FROM Cas2ApplicationEntity a WHERE a.submittedAt IS NOT NULL " +
      "AND a NOT IN (SELECT application FROM Cas2AssessmentEntity) and a.serviceOrigin = :serviceOrigin",
  )
  fun findAllSubmittedApplicationsWithoutAssessments(serviceOrigin: Cas2ServiceOrigin): Slice<Cas2ApplicationEntity>

  @Query(
    """
        with 
        assignments_ordered as (
                                select aa.*,
                                row_number() over (partition by application_id order by created_at desc) as row_number
                                from cas_2_application_assignments aa),
        current_prisons as (
                                select application_id, 
                                prison_code as code
                                from assignments_ordered  where row_number = 1)
                                
        select application.id
        from cas_2_applications application
                 join assignments_ordered assignment on application.id = assignment.application_id
                 join current_prisons current_prison on assignment.application_id = current_prison.application_id
        where assignment.allocated_pom_cas_2_user_id = :userId
        and application.service_origin = :serviceOrigin
        --find rows where the POM has been assigned previously, but is not the current POM
        and assignment.row_number > 1
        --and where the new POM is NOT in the same prison
        and current_prison.code <> :userPrisonCode;""",
    nativeQuery = true,
  )
  fun findPreviouslyAssignedApplicationsInDifferentPrisonToUser(userId: UUID, userPrisonCode: String, serviceOrigin: String): List<UUID>

  @Query(
    """
      select * from cas_2_applications
      where created_at >= :createdAfter
      and application_origin = 'other'
      and document is not null
      and data -> 'risks-of-serious-harm-to-others' -> 'manual-rosh-information' is not null;
    """,
    nativeQuery = true,
  )
  fun findAllSubmittedWithManualRoshInformation(createdAfter: OffsetDateTime): List<Cas2ApplicationEntity>

  @Query(
    """
    SELECT a
    FROM Cas2ApplicationEntity a
    WHERE a.crn = :crn
      AND a.cohort IN :cohorts
      AND a.submittedAt IS NOT NULL
    ORDER BY a.createdAt DESC
    """,
  )
  fun findSubmittedApplicationsByCrnAndCohorts(crn: String, cohorts: List<Cas2Cohort>): List<Cas2ApplicationEntity>
}

@Repository
interface Cas2LockableApplicationRepository : JpaRepository<Cas2LockableApplicationEntity, UUID> {
  @Query("SELECT a FROM Cas2LockableApplicationEntity a WHERE a.id = :id")
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  fun acquirePessimisticLock(id: UUID): Cas2LockableApplicationEntity?
}

/*
 * If these values change, then the Cas2v2SubjectAccessRequestRepository needs to be updated to reflect the new values.
 */
enum class Cas2Cohort(val apiType: Cas2CohortDto, val displayName: String, val longDisplayName: String, val assessmentSla: String, val isIsr: Boolean) {
  HDC(Cas2CohortDto.HOME_DETENTION_CURFEW, "HDC", "Home Detention Curfew", "3 working days", false),
  PRISON_BAIL(Cas2CohortDto.PRISON_BAIL, "Prison Bail", "Prison Bail", "1 working day", false),
  COURT_BAIL(Cas2CohortDto.COURT_BAIL, "Court Bail", "Court Bail", "1 hour", false),
  ATCR(Cas2CohortDto.ALTERNATIVE_TO_CUSTODIAL_RECALL, "ATCR", "Alternative to Custodial Recall (ATCR)", "1 hour", true),
  HCRD(Cas2CohortDto.HOMELESS_AT_CONDITIONAL_RELEASE_DATE, "HCRD", "Homeless at Conditional Release Date (HCRD)", "3 working days", true),
  HEFR(Cas2CohortDto.HOMELESS_AT_END_OF_FIXED_TERM_RECALL, "HEFR", "Homeless at End of Fixed-term Recall", "3 working days", true),
  ISC(Cas2CohortDto.INTENSIVE_SUPERVISION_COURTS, "ISC", "Intensive Supervision Courts (ISC)", "3 working days", true),
  RARR(Cas2CohortDto.RISK_ASSESSED_RECALL_REVIEW, "RARR", "Risk Assessed Recall Review (RARR)", "3 working days", true),
  FROM_AP(Cas2CohortDto.REFERRAL_FROM_APPROVED_PREMISES, "From AP", "Move on from Approved Premises", "3 working days", true),
  ;

  companion object {
    fun isr() = entries.filter { it.isIsr }

    @JvmStatic
    @JsonCreator
    fun forValue(value: String) = values().first { it.apiType.value == value }
  }
}

@Entity
@Table(name = "cas_2_applications")
data class Cas2IdApplicationOriginEntity(
  @Id
  val id: UUID,

  @Enumerated(EnumType.STRING)
  var applicationOrigin: ApplicationOrigin,
)

@Entity
@Table(name = "cas_2_applications")
data class Cas2ApplicationEntity(
  @Id
  val id: UUID,

  val crn: String,

  @ManyToOne
  @JoinColumn(name = "created_by_cas2_user_id")
  val createdByUser: Cas2UserEntity,

  @Type(JsonType::class)
  var data: String?,

  @Type(JsonType::class)
  var document: String?,

  val createdAt: OffsetDateTime,
  var submittedAt: OffsetDateTime?,
  var abandonedAt: OffsetDateTime? = null,

  @OneToMany(mappedBy = "application")
  @SQLOrder("createdAt DESC")
  var statusUpdates: MutableList<Cas2StatusUpdateEntity>? = null,

  @OneToMany(mappedBy = "application")
  @SQLOrder("createdAt DESC")
  var notes: MutableList<Cas2ApplicationNoteEntity>? = null,

  @OneToOne(mappedBy = "application")
  var assessment: Cas2AssessmentEntity? = null,

  @OneToMany(mappedBy = "application", fetch = FetchType.LAZY, cascade = [CascadeType.ALL])
  @SQLOrder("createdAt DESC")
  val applicationAssignments: MutableList<Cas2ApplicationAssignmentEntity> = mutableListOf(),

  var nomsNumber: String?,

  var referringPrisonCode: String? = null,
  var preferredAreas: String? = null,
  var hdcEligibilityDate: LocalDate? = null,
  var conditionalReleaseDate: LocalDate? = null,
  var telephoneNumber: String? = null,
  var bailHearingDate: LocalDate? = null,
  @Enumerated(EnumType.STRING)
  var applicationOrigin: ApplicationOrigin,

  @Enumerated(EnumType.STRING)
  var serviceOrigin: Cas2ServiceOrigin,

  @Enumerated(EnumType.STRING)
  var cohort: Cas2Cohort? = null,

  var accommodationStartDate: LocalDate? = null,
  var referredBy: String? = null,
  var referralContext: String? = null,
  var eligibilityOverrideReason: String? = null,
  var eligibilityOverrideSupportingInformation: String? = null,
  var eligibilityOverrideApprovingManagerName: String? = null,
) {
  override fun toString() = "Cas2ApplicationEntity: $id"
  fun isCreatedBy(user: Cas2UserEntity): Boolean = createdByUser.id == user.id

  fun getCreatedByUserType(): Cas2StaffMember.Usertype {
    return when (createdByUser.userType) {
      Cas2UserType.NOMIS -> Cas2StaffMember.Usertype.nomis
      Cas2UserType.DELIUS -> Cas2StaffMember.Usertype.delius
      Cas2UserType.EXTERNAL -> throw ForbiddenProblem() // BAIL-WIP - The cas2 staff member usertype does not know about external users, we need to add it in the yaml
    }
    return Cas2StaffMember.Usertype.nomis
  }

  val currentPrisonCode: String?
    get() = applicationAssignments.maxByOrNull { it.createdAt }?.prisonCode
  val currentPomUserId: UUID?
    get() = applicationAssignments.maxByOrNull { it.createdAt }?.allocatedPomUser?.id
  val currentAssignmentDate: LocalDate?
    get() = applicationAssignments.maxByOrNull { it.createdAt }?.createdAt?.toLocalDate()
  val currentAssignment: Cas2ApplicationAssignmentEntity? get() = applicationAssignments.maxByOrNull { it.createdAt }

  fun isLocationChange(latestPrisonCode: String) = currentPrisonCode != latestPrisonCode
  fun isTransferredApplication() = applicationAssignments.map { it.prisonCode }.distinct().size > 1
  fun createApplicationAssignment(prisonCode: String, allocatedPomUser: Cas2UserEntity?) {
    this.applicationAssignments.add(
      Cas2ApplicationAssignmentEntity(
        id = UUID.randomUUID(),
        application = this,
        prisonCode = prisonCode,
        allocatedPomUser = allocatedPomUser,
        createdAt = OffsetDateTime.now(),
      ),
    )
  }

  fun getLatestStatusUpdate(): Cas2StatusUpdateEntity? = statusUpdates?.firstOrNull()

  fun isMostRecentStatusUpdateANonAssignableStatus() = getLatestStatusUpdate()
    ?.let { mostRecent -> mostRecent.label in Cas2StatusUpdateNonAssignable.entries.map { it.label } }
    ?: false
}

/**
 * Provides a version of the Cas2ApplicationEntity with no relationships, allowing
 * us to lock the applications table only without JPA/Hibernate attempting to
 * lock all eagerly loaded relationships
 */
@Entity
@Table(name = "cas_2_applications")
@Immutable
class Cas2LockableApplicationEntity(
  @Id
  val id: UUID,
)
