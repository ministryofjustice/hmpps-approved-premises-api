package uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.MapKeyColumn
import jakarta.persistence.MapKeyEnumerated
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataDocumentation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa.ReferenceDataUsage
import java.util.UUID

@Repository
interface Cas1CruManagementAreaRepository : JpaRepository<Cas1CruManagementAreaEntity, UUID> {
  companion object {
    val WOMENS_ESTATE_ID: UUID = UUID.fromString("bfb04c2a-1954-4512-803d-164f7fcf252c")
  }

  fun findByName(cruManagementAreaOverride: String): Cas1CruManagementAreaEntity?
}

/**
 * When an application is submitted it will be assigned to a CRU Management Area. This will then be used to determine
 * which CRU Members should manage assessment and matching for the application.
 *
 * Whilst similar to [ApAreaEntity], CRU Management Areas are not neccessarily tied to geographical regions
 */
@ReferenceDataDocumentation(
  sourceType = ReferenceDataSourceType.DATABASE,
  usage = ReferenceDataUsage.API,
  masteredBy = "CAS",
  usedBy = "cas1",
  examples = ["Midlands", "London", "Women's APs"],
  getEndpoints = ["/cas1/reference-data/cru-management-areas"],
  populatedBy = ["Flyway", "Seed job: approved_premises_cru_management_areas"],
)
@Entity
@Table(name = "cas1_cru_management_areas")
data class Cas1CruManagementAreaEntity(
  @Id
  val id: UUID,
  var name: String,
  /**
   * Email address for users to contact the management area
   */
  var emailAddress: String?,
  /**
   * ID of a reply to address defined in Notify
   */
  val notifyReplyToEmailId: String?,
  /**
   * The delius username that should be used for assessment
   * auto allocation on a given day. If a day isn't defined,
   * an assessment cannot be auto allocated
   */
  @ReferenceDataDocumentation(
    sourceType = ReferenceDataSourceType.DATABASE,
    usage = ReferenceDataUsage.INTERNAL,
    masteredBy = "CAS",
    usedBy = "cas1",
    examples = ["MONDAY -> USERNAME1", "TUESDAY -> USERNAME2"],
    populatedBy = ["Seed job: approved_premises_cru_management_areas"],
    consumers = ["EmergencyAndShortNoticeAssessmentRule"],
  )
  @ElementCollection(fetch = FetchType.LAZY)
  @CollectionTable(
    name = "cas1_cru_management_area_auto_allocations",
    joinColumns = [JoinColumn(name = "cas1_cru_management_area_id")],
  )
  @MapKeyEnumerated(EnumType.STRING)
  @MapKeyColumn(name = "day")
  @Column(name = "delius_username")
  var assessmentAutoAllocations: MutableMap<AutoAllocationDay, String>,
)

enum class AutoAllocationDay {
  MONDAY,
  TUESDAY,
  WEDNESDAY,
  THURSDAY,
  FRIDAY,
  SATURDAY,
  SUNDAY,
}
