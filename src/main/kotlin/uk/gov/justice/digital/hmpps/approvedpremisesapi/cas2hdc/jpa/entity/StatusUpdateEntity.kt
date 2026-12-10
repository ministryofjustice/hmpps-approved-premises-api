package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ApplicationStatusSeeding
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus
import java.time.OffsetDateTime
import java.util.UUID

@Repository
interface Cas2StatusUpdateRepository : JpaRepository<Cas2StatusUpdateEntity, UUID> {
  fun findFirstByApplicationIdOrderByCreatedAtDesc(applicationId: UUID): Cas2StatusUpdateEntity?

  @Query(
    "SELECT su FROM Cas2StatusUpdateEntity su WHERE su.assessment IS NULL",
  )
  fun findAllStatusUpdatesWithoutAssessment(pageable: Pageable?): Slice<Cas2StatusUpdateEntity>
}

enum class Cas2StatusUpdateNonAssignable(val label: String) {
  AWAITING_ARRIVAL("Awaiting arrival"),
  REFERRAL_CANCELLED("Referral cancelled"),
  REFERRAL_WITHDRAWN("Referral withdrawn"),
}

@Entity
@Table(name = "cas_2_status_updates")
data class Cas2StatusUpdateEntity(

  @Id
  val id: UUID,

  /**
   * Defined by Cas2AssessmentStatus
   */
  val statusId: UUID,
  /**
   * Defined by Cas2AssessmentStatus
   */
  val description: String,
  /**
   * Defined by Cas2AssessmentStatus
   */
  val label: String,

  @ManyToOne
  @JoinColumn(name = "cas2_user_assessor_id")
  val assessor: Cas2UserEntity,

  @ManyToOne
  @JoinColumn(name = "application_id")
  val application: Cas2ApplicationEntity,

  @ManyToOne
  @JoinColumn(name = "assessment_id")
  var assessment: Cas2AssessmentEntity? = null,

  @OneToMany(mappedBy = "statusUpdate")
  val statusUpdateDetails: MutableList<Cas2StatusUpdateDetailEntity>? = null,
  var createdAt: OffsetDateTime = OffsetDateTime.now(),
) {

  override fun toString() = "Cas2StatusEntity: $id"

  val status: Cas2AssessmentStatus
    get() = Cas2ApplicationStatusSeeding.statusById(statusId) ?: throw IllegalStateException("Status not found for id $statusId")
}
