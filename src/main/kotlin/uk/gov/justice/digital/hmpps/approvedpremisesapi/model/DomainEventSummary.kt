package uk.gov.justice.digital.hmpps.approvedpremisesapi.model

import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.TriggerSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import java.time.OffsetDateTime
import java.util.UUID

interface DomainEventSummary {
  val id: String
  val type: DomainEventType
  val occurredAt: OffsetDateTime
  val applicationId: UUID?
  val assessmentId: UUID?
  val bookingId: UUID?
  val premisesId: UUID?
  val premisesName: String?
  val appealId: UUID?
  val cas1SpaceBookingId: UUID?
  val triggerSource: TriggerSourceType?
  val triggeredByUser: UserEntity?
  val schemaVersion: Int?
}
