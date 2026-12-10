package uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import java.util.UUID

@Repository
interface OffenderManagementUnitRepository : JpaRepository<OffenderManagementUnitEntity, UUID> {

  fun findByPrisonCode(prisonCode: String): OffenderManagementUnitEntity?
}

/**
 * Used by CAS2 HDC transformers and `Cas2HdcEmailService` to look up prison names and OMU email
 * addresses by prison code. Names and email addresses are returned in application and submission details.
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.INTERNAL,
  masteredBy = "TBD",
  usedBy = "cas2-hdc",
  examples = ["ASI - Ashfield (HMP)", "FEI - Fosse Way (HMP)"],
  populatedBy = ["Seed job: short_term_accommodation_create_omus"],
  consumers = ["CAS2 HDC transformers", "Cas2HdcEmailService"],
)
@Entity
@Table(name = "offender_management_units")
data class OffenderManagementUnitEntity(
  @Id
  val id: UUID,
  /**
   * Code (TBD where these are mastered)
   */
  val prisonCode: String,
  val prisonName: String,
  val email: String,
)
