package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import java.time.Instant
import java.util.UUID

data class BookingMadeEnvelope(

  override val id: UUID,

  override val timestamp: Instant,

  override val eventType: EventType,

  override val eventDetails: BookingMade,
) : Cas1DomainEventEnvelopeInterface<BookingMade>
