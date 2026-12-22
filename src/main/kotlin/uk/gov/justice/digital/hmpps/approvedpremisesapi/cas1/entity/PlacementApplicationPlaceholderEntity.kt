package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationEntity
import java.time.OffsetDateTime
import java.util.UUID

@Repository
interface PlacementApplicationPlaceholderRepository : JpaRepository<PlacementApplicationPlaceholderEntity, UUID> {
  fun findByApplication(application: ApplicationEntity): PlacementApplicationPlaceholderEntity?
  fun findByApplicationAndArchivedIsFalse(application: ApplicationEntity): PlacementApplicationPlaceholderEntity?
}

/**
 * Until an application is approved, there is no discrete entity to track
 * the existence and status of a request for placement embedded in the application
 * itself (i.e. there is no entry in [PlacementApplicationEntity])
 *
 * This creates a few problems
 *
 * 1. There is no unique ID associated with that request for placement (required for reporting)
 * 2. We don't have a single unified view/query we can run to collate all requests for placements
 *    on an application
 *
 * To help workaround these issues we use the [PlacementApplicationPlaceholderEntity] to
 * track requests for placements embedded in the application, until they have been
 * approved, at which point this entry is archived.
 *
 * Once an application has been approved an entry in [PlacementApplicationEntity] will
 * be created, using the same ID used by the placeholder, ensuring we use consistent
 * identifiers in reporting
 *
 * Ideally we would create a PlacementApplicationEntity when the application is submitted,
 * and bind the state of the PlacementApplicationEntity to the application's state. As a
 * stop-gap until this is done we have added
 * [uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1PlacementApplicationService.getTransientAutomaticPlacementApplicationPendingApproval]
 * which models a [PlacementApplicationEntity] that matches the application state
 */
@Entity
@Table(name = "placement_applications_placeholder")
data class PlacementApplicationPlaceholderEntity(
  @Id
  val id: UUID,

  @ManyToOne
  @JoinColumn(name = "application_id")
  val application: ApplicationEntity,

  val submittedAt: OffsetDateTime,
  @Deprecated("Use [application.expectedArrivalDate]")
  val expectedArrivalDate: OffsetDateTime,
  /**
   * placeholders are archived once an actual corresponding placement_applications entry has been
   * created (i.e. on corresponding application acceptance)
   *
   * for older placeholders a corresponding placement application was never created, and as such
   * this placeholder was not archived
   *
   * For more information see documentation on this class, which discusses how to fix this
   * confusing data model using a backfill
   */
  var archived: Boolean = false,
)
