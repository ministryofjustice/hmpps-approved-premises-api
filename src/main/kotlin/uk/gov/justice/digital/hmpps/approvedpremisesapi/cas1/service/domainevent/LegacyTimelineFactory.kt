package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.domainevent

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1TimelineEventContentPayload
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1DomainEventDescriber
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import java.util.UUID

/**
 * Used when migrating 'description' based timeline entries to 'content payload based' timeline entries
 *
 * Once the UI has started using the content payload, the factory should be converted into a regular
 * [TimelineFactory]
 */
interface LegacyTimelineFactory<T : Cas1TimelineEventContentPayload> {
  fun produce(domainEventId: UUID): Cas1DomainEventDescriber.EventDescriptionAndPayload<T>

  fun forType(): DomainEventType
}
