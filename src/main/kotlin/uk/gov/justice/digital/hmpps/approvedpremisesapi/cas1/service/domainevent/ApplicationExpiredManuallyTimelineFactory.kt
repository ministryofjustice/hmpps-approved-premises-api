package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.domainevent

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationExpiredManuallyPayload
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1TimelineEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events.ApplicationExpiredManually
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1DomainEventService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import java.util.UUID

@Service
class ApplicationExpiredManuallyTimelineFactory(val domainEventService: Cas1DomainEventService) : TimelineFactory<Cas1ApplicationExpiredManuallyPayload> {
  override fun produce(domainEventId: UUID): Cas1ApplicationExpiredManuallyPayload {
    val event = domainEventService.get(domainEventId, ApplicationExpiredManually::class)!!

    return Cas1ApplicationExpiredManuallyPayload(
      type = Cas1TimelineEventType.applicationManuallyExpired,
      expiredReason = event.data.eventDetails.expiredReason,
    )
  }

  override fun forType() = DomainEventType.APPROVED_PREMISES_APPLICATION_EXPIRED_MANUALLY
}
