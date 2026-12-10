package uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.CacheConcurrencyStrategy
import org.hibernate.annotations.Immutable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.cas1.Cas1PremisesBaseEntity
import java.util.UUID

@Repository
interface ProbationRegionRepository : JpaRepository<ProbationRegionEntity, UUID> {
  fun findByName(name: String): ProbationRegionEntity?
}

/**
 * Probation regions used to group staff, referrals and premises (e.g. North East, South West South Central).
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas1, cas3",
  examples = ["North West -> N51"],
  getEndpoints = ["/reference-data/probation-regions"],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "probation_regions")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class ProbationRegionEntity(
  @Id
  val id: UUID,
  val name: String,
  /**
   * If the AP Area for a user is required, instead use [UserEntity.apArea]
   *
   * This will only ever be null for the 'National' region, which will
   * never be associated with a corresponding [Cas1PremisesBaseEntity]. This
   * model inconsistency could be removed by using separate models
   * for premises regions and user regions
   */
  @ManyToOne
  @JoinColumn(name = "ap_area_id")
  val apArea: ApAreaEntity?,
  @Deprecated(message = "There can be multiple codes to a region, so use probation_area_probation_region_mappings instead")
  val deliusCode: String,
  val hptEmail: String?,
) {
  override fun toString() = "ProbationRegionEntity:$id"
}
