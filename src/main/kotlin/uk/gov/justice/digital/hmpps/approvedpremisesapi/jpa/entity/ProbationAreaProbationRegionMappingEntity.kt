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
interface ProbationAreaProbationRegionMappingRepository : JpaRepository<ProbationAreaProbationRegionMappingEntity, UUID> {
  fun findByProbationAreaDeliusCode(probationAreaDeliusCode: String): ProbationAreaProbationRegionMappingEntity?
}

/**
 * Used by `UserService` to resolve a Delius probation area (provided when retrieving a user) to a
 * CAS probation region. The derived region (and CAS1 AP area) is returned in user profiles.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.INTERNAL,
  masteredBy = "CAS, but aligned with NDelius probationa reas",
  usedBy = "cas1, cas3",
  examples = ["N53 -> 0544d95a-f6bb-43f8-9be7-aae66e3bf244"],
  populatedBy = ["Flyway"],
  consumers = ["UserService"],
)
@Entity
@Table(name = "probation_area_probation_region_mappings")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class ProbationAreaProbationRegionMappingEntity(
  @Id
  val id: UUID,
  val probationAreaDeliusCode: String,
  @ManyToOne
  @JoinColumn(name = "probation_region_id")
  val probationRegion: ProbationRegionEntity,
)
