package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.CacheConcurrencyStrategy
import org.hibernate.annotations.Immutable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.ReferenceData
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import java.util.UUID

@Repository
interface Cas3VoidBedspaceReasonRepository : JpaRepository<Cas3VoidBedspaceReasonEntity, UUID> {

  @Query("SELECT v FROM Cas3VoidBedspaceReasonEntity v WHERE v.isActive = true ORDER by v.name ASC")
  fun findAllActive(): List<Cas3VoidBedspaceReasonEntity>
}

/**
 * Reasons for marking a CAS3 bedspace as void.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas3",
  examples = ["Needle sweep", "Deep clean"],
  getEndpoints = [
    "/cas3/reference-data?type=VOID_BEDSPACE_REASONS",
    "/reference-data/lost-bed-reasons (deprecated)",
  ],
  populatedBy = ["Flyway"],
)
@Entity
@Table(name = "cas3_void_bedspace_reasons")
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
@Immutable
data class Cas3VoidBedspaceReasonEntity(
  @Id
  override val id: UUID,
  override val name: String,
  @Transient // @Transient because this field is not in the database.
  override val description: String?,
  val isActive: Boolean,
) : ReferenceData {
  override fun toString() = "Cas3VoidBedspaceReasonEntity:$id"
}
