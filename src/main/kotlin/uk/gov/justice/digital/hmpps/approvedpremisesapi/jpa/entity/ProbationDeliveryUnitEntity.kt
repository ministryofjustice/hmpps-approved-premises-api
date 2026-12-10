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
import java.util.UUID

@Repository
interface ProbationDeliveryUnitRepository : JpaRepository<ProbationDeliveryUnitEntity, UUID> {
  fun findAllByProbationRegionId(probationRegionId: UUID): List<ProbationDeliveryUnitEntity>

  fun findByIdAndProbationRegionId(id: UUID, probationRegionId: UUID): ProbationDeliveryUnitEntity?

  fun findByNameAndProbationRegionId(name: String, probationRegionId: UUID): ProbationDeliveryUnitEntity?

  fun findByName(name: String): ProbationDeliveryUnitEntity?

  fun findByDeliusCode(deliusCode: String): ProbationDeliveryUnitEntity?
}

/**
 * Local probation units within a probation region. These currently map to NDelius Team Boroughs,
 * although this mapping isn't guaranteed in the future.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS, aligned with NDelius Borough Codes",
  usedBy = "cas3",
  examples = ["Norfolk -> N56NOSU"],
  getEndpoints = ["/reference-data/probation-delivery-units"],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "probation_delivery_units")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class ProbationDeliveryUnitEntity(
  @Id
  val id: UUID,
  val name: String,
  /**
   * The NDelius Team Borough Code
   */
  val deliusCode: String?,
  @ManyToOne
  @JoinColumn(name = "probation_region_id")
  val probationRegion: ProbationRegionEntity,
)
