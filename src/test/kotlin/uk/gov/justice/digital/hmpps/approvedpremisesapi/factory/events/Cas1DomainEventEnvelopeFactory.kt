package uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.events

import io.github.bluegroundltd.kfactory.Factory
import io.github.bluegroundltd.kfactory.Yielded
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas1.model.Cas1DomainEventEnvelope
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas1.model.Cas1DomainEventPayload
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas1.model.EventType
import java.time.Instant
import java.util.UUID

class Cas1DomainEventEnvelopeFactory<T : Cas1DomainEventPayload>(private val details: T) : Factory<Cas1DomainEventEnvelope<T>> {
  private var id: Yielded<UUID> = { UUID.randomUUID() }
  private var timestamp: Yielded<Instant> = { Instant.now() }
  private var type: Yielded<EventType> = { EventType.plannedTransferRequestCreated }

  fun withId(id: UUID) = apply { this.id = { id } }

  fun withTimestamp(timestamp: Instant) = apply { this.timestamp = { timestamp } }

  override fun produce() = Cas1DomainEventEnvelope<T>(
    id = id(),
    timestamp = timestamp(),
    eventType = type(),
    eventDetails = details,
  )
}
