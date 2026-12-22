package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity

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
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.Immutable
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.WithdrawPlacementRequestReason
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1PlacementRequestSummary.PlacementRequestStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.migration.Cas1BackfillAutomaticPlacementApplicationsJob
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1RequestForPlacementService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

@Service
@Suppress("FunctionNaming")
@Repository
interface PlacementRequestRepository : JpaRepository<PlacementRequestEntity, UUID> {

  companion object {
    private const val DASHBOARD_SELECT = """
      SELECT
      pq.duration AS requestedPlacementDuration,
      pq.expected_arrival AS requestedPlacementArrivalDate,
      pq.id AS id,
      application.crn AS personCrn,
      apa.risk_ratings -> 'tier' -> 'value' ->> 'level' AS tierOnApplicationCreation,
      (cases.tier_v2->>'tierScore')::text AS personTierV2Score,
      (cases.tier_v3->>'tierScore')::text AS personTierV3Score,
      pq.application_id AS applicationId,
      apa.name as personName,
      pq.is_parole as isParole,
      pq.created_at as created_at,
      CASE WHEN (pq.is_parole) THEN 'parole' ELSE 'standardRelease' END AS requestType,
      application.submitted_at::date AS applicationSubmittedDate,
      spaceBookingPremises.name AS bookingPremisesName,
      spaceBooking.canonical_arrival_date AS bookingArrivalDate,
      CASE WHEN spaceBooking.id IS NOT NULL THEN 'matched' WHEN bnm.id IS NOT NULL THEN 'unableToMatch' ELSE 'notMatched' END AS placementRequestStatus
    """

    private const val DASHBOARD_FROM_CLAUSE = """
      FROM
      placement_requests pq
      INNER JOIN approved_premises_applications apa ON apa.id = pq.application_id
      INNER JOIN applications application ON application.id = pq.application_id
      LEFT OUTER JOIN LATERAL (
        SELECT id, premises_id, canonical_arrival_date
        FROM cas1_space_bookings b
        WHERE b.placement_request_id = pq.id AND b.cancellation_occurred_at IS NULL
        ORDER BY b.canonical_arrival_date ASC
        LIMIT 1
      ) spaceBooking ON TRUE
      LEFT JOIN cas1_premises_base spaceBookingPremises ON spaceBooking.premises_id = spaceBookingPremises.id
      LEFT JOIN booking_not_mades bnm ON bnm.placement_request_id = pq.id
      LEFT JOIN cases ON cases.crn = application.crn
      WHERE
      (:tierOnApplicationCreation IS NULL OR apa.risk_ratings -> 'tier' -> 'value' ->> 'level' = :tierOnApplicationCreation) 
      AND (:personTierV2Score IS NULL OR (cases.tier_v2->>'tierScore')::text = :personTierV2Score) 
      AND (:personTierV3Score IS NULL OR (cases.tier_v3->>'tierScore')::text = :personTierV3Score)
      AND (CAST(:arrivalDateFrom AS DATE) IS NULL OR pq.expected_arrival >= :arrivalDateFrom) 
      AND (CAST(:arrivalDateTo AS DATE) IS NULL OR pq.expected_arrival <= :arrivalDateTo)
      AND (
        :requestType IS NULL OR 
        (
            (:requestType = 'parole' AND pq.is_parole IS TRUE)
            OR
            (:requestType = 'standardRelease' AND pq.is_parole IS FALSE)
        )
      )
      AND (:cruManagementAreaId IS NULL OR apa.cas1_cru_management_area_id = :cruManagementAreaId)
      AND (:crnOrName IS NULL OR (application.crn = UPPER(:crnOrName)) OR (apa.name LIKE UPPER('%' || :crnOrName || '%')))
      AND (:status IS NULL OR pq.is_withdrawn IS FALSE)
      AND (:status IS NULL OR 
        CASE WHEN spaceBooking.id IS NOT NULL THEN 'matched'
            WHEN bnm.id IS NOT NULL THEN 'unableToMatch'
            ELSE 'notMatched' END = :status)    
    """
  }
  fun findByApplicationId(applicationId: UUID): List<PlacementRequestEntity>

  fun findByApplication(application: ApprovedPremisesApplicationEntity): List<PlacementRequestEntity>

  @Query(
    DASHBOARD_SELECT + DASHBOARD_FROM_CLAUSE,
    countQuery = "SELECT COUNT(*) $DASHBOARD_FROM_CLAUSE",
    nativeQuery = true,
  )
  fun allForCas1Dashboard(
    status: String? = null,
    crnOrName: String? = null,
    tierOnApplicationCreation: String? = null,
    personTierV2Score: String? = null,
    personTierV3Score: String? = null,
    arrivalDateFrom: LocalDate? = null,
    arrivalDateTo: LocalDate? = null,
    requestType: String? = null,
    cruManagementAreaId: UUID? = null,
    pageable: Pageable? = null,
  ): Page<Cas1PlacementRequestSummary>

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select pr from PlacementRequestEntity pr where pr.id = :id")
  fun findByIdForUpdate(id: UUID): PlacementRequestEntity?
}

/**
 * A [PlacementRequestEntity] is created once a request for placement [PlacementApplicationEntity]
 * is accepted. All space bookings in the system should be tied to a [PlacementRequestEntity]
 * (there are a few legacy bookings that are _not_ linked, see [Cas1SpaceBookingEntity.placementRequest])
 *
 * When the system was originally written, [PlacementApplicationEntity]s were not created for
 * requests for placements made in the original [ApprovedPremisesApplicationEntity], meaning
 * not all [PlacementRequestEntity]s are tied to [PlacementApplicationEntity]s. For more information
 * on this see [isForLegacyInitialRequestForPlacement]
 */
@Entity
@Table(name = "placement_requests")
data class PlacementRequestEntity(
  @Id
  val id: UUID,
  val expectedArrival: LocalDate,
  val duration: Int,

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "application_id")
  val application: ApprovedPremisesApplicationEntity,

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "assessment_id")
  val assessment: ApprovedPremisesAssessmentEntity,

  /**
   * See [isForLegacyInitialRequestForPlacement] for why this is nullable
   */
  @OneToOne
  @JoinColumn(name = "placement_application_id")
  var placementApplication: PlacementApplicationEntity?,

  val createdAt: OffsetDateTime,

  /**
   * Notes from the assessor for the CRU Manager
   */
  val notes: String?,

  @OneToMany(mappedBy = "placementRequest", fetch = FetchType.LAZY)
  @OrderBy("canonicalArrivalDate DESC")
  var spaceBookings: MutableList<Cas1SpaceBookingEntity>,

  @OneToMany(mappedBy = "placementRequest", fetch = FetchType.LAZY)
  var bookingNotMades: MutableList<BookingNotMadeEntity>,

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "placement_requirements_id")
  var placementRequirements: PlacementRequirementsEntity,

  var isParole: Boolean,
  var isWithdrawn: Boolean,

  @Enumerated(value = EnumType.STRING)
  var withdrawalReason: PlacementRequestWithdrawalReason?,

  /**
   * Populated for all records as of 10/26.
   *
   * Before then only populated where isForLegacyInitialRequestForPlacement() is true (backfilled from
   * APPROVED_PREMISES_MATCH_REQUEST_WITHDRAWN domain events).
   *
   * If required for older records where isForLegacyInitialRequestForPlacement() is false, can backfill
   * from the linked [placementApplication.withdrawalOccurredAt], as the withdrawal would have
   * cascaded to the placement requests
   */
  var withdrawalOccurredAt: OffsetDateTime? = null,

  @Version
  var version: Long = 1,
) {
  fun isInWithdrawableState() = isActive()

  fun hasActiveBooking() = this.activeSpaceBookings().isNotEmpty()

  fun activeSpaceBookings() = spaceBookings.filter { !it.isCancelled() }

  fun expectedDeparture(): LocalDate = expectedArrival.plusDays(duration.toLong())

  fun isActive() = !isWithdrawn

  fun getStatus(): StatusAndWhen = when {
    isWithdrawn -> StatusAndWhen(
      Status.REQUEST_WITHDRAWN,
      withdrawalOccurredAt?.toLocalDateTime() ?: createdAt.toLocalDateTime(),
    )
    hasActiveBooking() -> StatusAndWhen(
      Status.PLACEMENT_BOOKED,
      activeSpaceBookings().minOf { it.createdAt.toLocalDateTime() },
    )
    else -> StatusAndWhen(
      Status.AWAITING_MATCH,
      createdAt.toLocalDateTime(),
    )
  }

  enum class Status {
    AWAITING_MATCH,
    REQUEST_WITHDRAWN,
    PLACEMENT_BOOKED,
  }

  data class StatusAndWhen(
    val status: Status,
    val occurredAt: LocalDateTime,
  )

  /**
   * Before 26/8/25, if a request for placement was made as part of the original
   * application (i.e. an arrival date was defined), a corresponding [PlacementApplicationEntity]
   * wasn't created. Because of this, older [PlacementRequestEntity]s maybe not have
   * a corresponding [PlacementApplicationEntity]
   *
   * As of  26/8/25, we now create a [PlacementApplicationEntity] for all requests
   * for placements made on the original application when the application is
   * authorised and accepted. These placement applications will have a placement
   * type of 'AUTOMATIC'
   *
   * (Note - we are developing a migration job [Cas1BackfillAutomaticPlacementApplicationsJob]
   * that will ensure a placement application exists for every placement request, at which
   * point this property will be redundant)
   *
   * For Withdrawal functionality we have a use-case for the user to be able to withdraw the original
   * request for placement without withdrawing the whole application and/or assessment.
   *
   * Where there isn't a first class entity to represent initial requests for placements
   * (i.e. there isn't an entry in [PlacementApplicationEntity]), we instead use the
   * [PlacementRequestEntity] that was created for these dates to represent the request for placement.
   *
   * Whilst not ideal, this gives us a tangible and addressable entity against which:
   *
   * 1) The user can withdraw the initial request for placement (by including it in response from
   * [uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1WithdrawableService])
   * 2) We can raise domain events for request for placement creation and withdrawal
   * 3) We can use to return request for placement information from [Cas1RequestForPlacementService]
   *
   * This property is used to identify such instances
   *
   * Note that we also populate [PlacementApplicationPlaceholderEntity] for any initial request
   * for placements to support reporting on initial requests before a [PlacementRequestEntity]
   * exists
   */
  @Deprecated(
    "After running the backfill [Cas1BackfillAutomaticPlacementApplicationsJob] there is now a placement application for every placement request, " +
      "so this function will always return false in production",
    replaceWith = ReplaceWith("N/A"),
  )
  fun isForLegacyInitialRequestForPlacement() = placementApplication == null

  /**
   * Ideally these would always be resolved from `placementApplication.releaseType` only, but this
   * currently nullable for legacy requests
   */
  fun resolveReleaseType() = placementApplication?.releaseType ?: application.releaseType!!
  fun resolveSentenceType() = placementApplication?.sentenceType ?: application.sentenceType!!
  fun resolveSituation() = placementApplication?.situation ?: application.situation
}

@Repository
interface LockablePlacementRequestRepository : JpaRepository<LockablePlacementRequestEntity, UUID> {
  @Query("SELECT a FROM LockablePlacementRequestEntity a WHERE a.id = :id")
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  fun acquirePessimisticLock(id: UUID): LockablePlacementRequestEntity?
}

/**
 * Provides a version of the PlacementRequestEntity with no relationships, allowing
 * us to lock the PlacementRequests table only without JPA/Hibernate attempting to
 * lock all eagerly loaded relationships
 */
@Entity
@Table(name = "placement_requests")
@Immutable
class LockablePlacementRequestEntity(
  @Id
  val id: UUID,
)

enum class PlacementRequestWithdrawalReason(val apiValue: WithdrawPlacementRequestReason) {
  DUPLICATE_PLACEMENT_REQUEST(WithdrawPlacementRequestReason.duplicatePlacementRequest),
  ALTERNATIVE_PROVISION_IDENTIFIED(WithdrawPlacementRequestReason.alternativeProvisionIdentified),
  WITHDRAWN_BY_PP(WithdrawPlacementRequestReason.withdrawnByPP),
  CHANGE_IN_CIRCUMSTANCES(WithdrawPlacementRequestReason.changeInCircumstances),
  CHANGE_IN_RELEASE_DECISION(WithdrawPlacementRequestReason.changeInReleaseDecision),
  NO_CAPACITY_DUE_TO_LOST_BED(WithdrawPlacementRequestReason.noCapacityDueToLostBed),
  NO_CAPACITY_DUE_TO_PLACEMENT_PRIORITISATION(WithdrawPlacementRequestReason.noCapacityDueToPlacementPrioritisation),
  NO_CAPACITY(WithdrawPlacementRequestReason.noCapacity),
  ERROR_IN_PLACEMENT_REQUEST(WithdrawPlacementRequestReason.errorInPlacementRequest),
  RELATED_APPLICATION_WITHDRAWN(WithdrawPlacementRequestReason.relatedApplicationWithdrawn),
  RELATED_PLACEMENT_APPLICATION_WITHDRAWN(WithdrawPlacementRequestReason.relatedPlacementApplicationWithdrawn),
  ;

  companion object {
    fun valueOf(apiValue: WithdrawPlacementRequestReason): PlacementRequestWithdrawalReason? = entries.firstOrNull { it.apiValue == apiValue }
  }
}

@SuppressWarnings("TooManyFunctions")
interface Cas1PlacementRequestSummary {
  fun getRequestedPlacementDuration(): Int
  fun getRequestedPlacementArrivalDate(): LocalDate
  fun getId(): UUID
  fun getPersonCrn(): String
  fun getTierOnApplicationCreation(): String?
  fun getApplicationId(): UUID
  fun getPlacementRequestStatus(): PlacementRequestStatus
  fun getApplicationSubmittedDate(): LocalDate
  fun getIsParole(): Boolean
  fun getBookingPremisesName(): String?
  fun getBookingArrivalDate(): LocalDate?
}
