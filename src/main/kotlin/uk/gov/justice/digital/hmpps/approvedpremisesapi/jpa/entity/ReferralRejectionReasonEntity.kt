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
interface ReferralRejectionReasonRepository : JpaRepository<ReferralRejectionReasonEntity, UUID> {
  companion object Constants {
    const val DEFAULT_NAME = "default"
  }

  @Query("SELECT rr FROM ReferralRejectionReasonEntity rr WHERE rr.name = :name AND rr.isActive = true")
  fun findByNameAndActive(name: String): ReferralRejectionReasonEntity?

  @Query("SELECT rr FROM ReferralRejectionReasonEntity rr WHERE rr.isActive = true ORDER BY rr.name")
  fun findAllActive(): List<ReferralRejectionReasonEntity>
}

/**
 * Reasons for rejecting a CAS3 referral.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas3",
  examples = ["Not enough time on their licence", "CAS2 alternative accommodation provided"],
  getEndpoints = ["/reference-data/referral-rejection-reasons"],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "referral_rejection_reasons")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class ReferralRejectionReasonEntity(
  @Id
  val id: UUID,
  val name: String,
  val isActive: Boolean,
) {
  fun isDefault() = name == ReferralRejectionReasonRepository.DEFAULT_NAME

  override fun toString() = "ReferralRejectionReasonEntity:$id"
}
