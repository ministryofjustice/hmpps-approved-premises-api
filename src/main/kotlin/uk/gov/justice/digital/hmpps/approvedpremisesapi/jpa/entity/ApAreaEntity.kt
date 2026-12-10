package uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity

import jakarta.persistence.Entity
import jakarta.persistence.FetchType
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
interface ApAreaRepository : JpaRepository<ApAreaEntity, UUID> {
  fun findByIdentifier(name: String): ApAreaEntity?
}

/**
 * Geographic groupings for CAS1.
 *
 * Every CAS1 user ([UserEntity]) is automatically assigned an AP area based on
 * their geographical region (see `Cas1ApAreaMappingService`).
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas1",
  examples = [
    "London (identifier: LON)",
    "Midlands (identifier: Mids)",
    "North East (identifier: NE)",
    "North West (identifier: NW)",
    "South East & Eastern (identifier: SEE)",
    "South West & South Central (identifier: SWSC)",
    "Wales (identifier: Wales)",
  ],
  getEndpoints = ["/reference-data/ap-areas"],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "ap_areas")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class ApAreaEntity(
  @Id
  val id: UUID,
  /**
   * Human readable name
   */
  val name: String,
  /**
   * Used internally (see [Cas1ApAreaMappingService])
   */
  val identifier: String,
  /**
   * Used to determine a user's [Cas1CruManagementAreaEntity] if no override is specified
   *
   * Also used to determine which management area an application is linked to on submission,
   * based upon the user's AP Area
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "default_cru1_management_area_id")
  val defaultCruManagementArea: Cas1CruManagementAreaEntity,
)
