package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import java.time.Instant
import java.util.UUID

data class ApplicationExpiredManually(

  val applicationId: UUID,

  val expiredBy: StaffMember,

  val expiredAt: Instant,

  val expiredReason: String,
) : Cas1DomainEventPayload
