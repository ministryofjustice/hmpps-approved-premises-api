package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import java.time.Instant
import java.util.UUID

data class Cas2ArrivalEvent(
  override val id: UUID,
  override val timestamp: Instant,
  override val eventType: EventType,
  val eventDetails: Cas2ArrivalEventDetails,
) : Cas2Event
