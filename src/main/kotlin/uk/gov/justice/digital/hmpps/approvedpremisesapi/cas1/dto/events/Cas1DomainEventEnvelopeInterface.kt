package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import java.time.Instant
import java.util.UUID

interface Cas1DomainEventEnvelopeInterface<D : Cas1DomainEventPayload> {
  val id: UUID
  val timestamp: Instant
  val eventType: EventType
  val eventDetails: D
}
