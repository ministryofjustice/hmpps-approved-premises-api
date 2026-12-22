package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Cache
import org.hibernate.annotations.CacheConcurrencyStrategy
import org.hibernate.annotations.Immutable
import org.locationtech.jts.geom.Point
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import java.util.UUID

@Repository
interface PostcodeDistrictRepository : JpaRepository<PostCodeDistrictEntity, UUID> {

  fun findByOutcode(outcode: String): PostCodeDistrictEntity?
}

/**
 * Used by `Cas1PlacementRequirementsService`, `Cas1PremisesSearchService` and CAS1 seed jobs for
 * postcode lookups and distance-based search. Distances are returned in CAS1 space search results.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  internalOnly = true,
  masteredBy = "TBD",
  usedBy = "cas1",
  examples = [],
  populatedBy = ["Flyway"],
  consumers = ["Cas1PlacementRequirementsService", "Cas1PremisesSearchService", "CAS1 seed jobs"],
)
@Entity
@Table(name = "postcode_districts")
@Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class PostCodeDistrictEntity(
  @Id
  val id: UUID,
  val outcode: String,
  val latitude: Double,
  val longitude: Double,
  val point: Point,
)
