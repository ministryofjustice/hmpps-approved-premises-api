package uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.CacheConcurrencyStrategy
import org.hibernate.annotations.Immutable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import java.util.UUID

@Repository
interface CancellationReasonRepository : JpaRepository<CancellationReasonEntity, UUID> {
  companion object Constants {
    val CAS1_RELATED_PLACEMENT_APP_WITHDRAWN_ID: UUID = UUID.fromString("0e068767-c62e-43b5-866d-f0fb1d02ad83")
    val CAS1_RELATED_PLACEMENT_REQ_WITHDRAWN_ID: UUID = UUID.fromString("0a115fa4-6fd0-4b23-8e31-e6d1769c3985")
    val CAS1_RELATED_APP_WITHDRAWN_ID: UUID = UUID.fromString("bcb90030-b2d3-47d1-b289-a8b8c8898576")
    val CAS1_BOOKING_SUCCESSFULLY_APPEALED_ID: UUID = UUID.fromString("acba3547-ab22-442d-acec-2652e49895f2")
    const val CAS1_OTHER_NAME: String = "Other"
  }

  @Query("SELECT c FROM CancellationReasonEntity c WHERE c.serviceScope = :serviceName OR c.serviceScope = '*' ORDER by c.sortOrder ASC, c.name ASC")
  fun findAllByServiceScope(serviceName: String): List<CancellationReasonEntity>

  @Query("SELECT c FROM CancellationReasonEntity c WHERE c.serviceScope = :serviceName AND c.isActive = true ORDER by c.name ASC")
  fun findAllByServiceScopeIsActive(serviceName: String): List<CancellationReasonEntity>
}

/**
 * Reasons for cancelling CAS1 space bookings and CAS3 bookings.
 *
 * Ideally, CAS1 and CAS3 would have separate reasons.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas1, cas3",
  examples = ["AP has appealed placement", "Other alternative accommodation provided (e.g. friends or family)"],
  getEndpoints = ["/reference-data/cancellation-reasons"],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "cancellation_reasons")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class CancellationReasonEntity(
  @Id
  val id: UUID,
  val name: String,
  val isActive: Boolean,
  /**
   * 'approved-premises' (cas1) or 'temporary-accommodation' (cas3)
   */
  val serviceScope: String,
  /**
   * Order to shown when presenting on the UI
   */
  val sortOrder: Int,
) {
  override fun toString() = "CancellationReasonEntity:$id"
}

fun CancellationReasonEntity.serviceScopeMatches(bookingService: String): Boolean {
  return when (serviceScope) {
    "*" -> true
    bookingService -> true
    else -> return false
  }
}
