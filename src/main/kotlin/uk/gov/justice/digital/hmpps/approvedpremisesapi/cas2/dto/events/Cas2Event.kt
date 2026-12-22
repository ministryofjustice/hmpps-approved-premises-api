package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

interface Cas2Event {
  @get:Schema(example = "364145f9-0af8-488e-9901-b4c46cd9ba37", requiredMode = Schema.RequiredMode.REQUIRED, description = "The UUID of an event")
  val id: UUID

  @get:Schema(example = "null", requiredMode = Schema.RequiredMode.REQUIRED, description = "")
  val timestamp: Instant

  @get:Schema(example = "null", requiredMode = Schema.RequiredMode.REQUIRED, description = "")
  val eventType: EventType
}
