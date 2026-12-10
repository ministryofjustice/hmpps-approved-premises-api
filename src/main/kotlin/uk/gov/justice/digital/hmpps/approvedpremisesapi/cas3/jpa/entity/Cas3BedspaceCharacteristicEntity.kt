package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.CacheConcurrencyStrategy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.ReferenceData
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import java.util.UUID

@Repository
interface Cas3BedspaceCharacteristicRepository :
  JpaRepository<Cas3BedspaceCharacteristicEntity, UUID>,
  ReferenceDataRepository<Cas3BedspaceCharacteristicEntity> {
  fun findByActive(active: Boolean): List<Cas3BedspaceCharacteristicEntity>
  override fun findAllByActiveIsTrue(): List<Cas3BedspaceCharacteristicEntity>

  fun findByName(name: String): Cas3BedspaceCharacteristicEntity?
}

/**
 * Features of individual CAS3 bedspaces used in management and search.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas3",
  examples = ["hasSharedKitchen", "isGroundFloor"],
  getEndpoints = ["/cas3/reference-data?type=BEDSPACE_CHARACTERISTICS"],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "cas3_bedspace_characteristics")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
data class Cas3BedspaceCharacteristicEntity(
  @Id
  override val id: UUID,
  override val name: String?,
  override val description: String,
  @Column(name = "is_active")
  val active: Boolean,
) : ReferenceData
