package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.asserter

import org.assertj.core.api.Assertions.assertThat
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.SnsDomainEventListener
import java.util.UUID

@Component
class DomainEventAsserter(
  val snsDomainEventListener: SnsDomainEventListener,
  val domainEventRepository: DomainEventRepository,
) {

  fun blockForEmittedDomainEvent(eventType: DomainEventType) = snsDomainEventListener.blockForMessage(eventType)

  fun assertDomainEventStoreCount(applicationId: UUID, expectedCount: Int) {
    assertThat(
      domainEventRepository.findAllTimelineEventsByIds(
        applicationId = applicationId,
        spaceBookingId = null,
      ),
    ).hasSize(expectedCount)
  }

  fun assertDomainEventOfTypeStored(applicationId: UUID, eventType: DomainEventType): DomainEventEntity {
    assertThat(
      domainEventRepository
        .findAllTimelineEventsByIds(applicationId = applicationId)
        .map { it.type },
    ).contains(eventType)

    return domainEventRepository.findByApplicationIdOrderByCreatedAtAsc(applicationId).first { it.type == eventType }
  }

  fun assertDomainEventsStoredInSpecificOrder(applicationId: UUID, vararg eventTypes: DomainEventType) {
    val allDomainEventsTypes = domainEventRepository.findByApplicationIdOrderByCreatedAtAsc(applicationId).map { it.type }
    assertThat(allDomainEventsTypes).isEqualTo(eventTypes.toList())
  }

  fun assertDomainEventsOfTypeStored(applicationId: UUID, eventType: DomainEventType, expectedCount: Int) {
    assertThat(
      domainEventRepository
        .findAllTimelineEventsByIds(
          applicationId = applicationId,
          spaceBookingId = null,
        )
        .count { it.type == eventType },
    ).isEqualTo(expectedCount)
  }
}
