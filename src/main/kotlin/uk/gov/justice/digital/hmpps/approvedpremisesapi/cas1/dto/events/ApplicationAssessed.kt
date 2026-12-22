package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class ApplicationAssessed(

  @Schema(example = "484b8b5e-6c3b-4400-b200-425bbe410713", required = true, description = "The UUID of an application for an AP place")
  @get:JsonProperty("applicationId", required = true) val applicationId: UUID,

  @Schema(
    example = "https://approved-premises-dev.hmpps.service.justice.gov.uk/applications/484b8b5e-6c3b-4400-b200-425bbe410713",
    required = true,
    description = "The URL on the Approved Premises service at which a user can view a representation of an AP application and related resources, including bookings",
  )
  @get:JsonProperty("applicationUrl", required = true) val applicationUrl: String,

  @get:JsonProperty("personReference", required = true) val personReference: PersonReference,

  @Schema(example = "7", required = true, description = "Used in Delius to identify the 'event' via the first active conviction's 'index'")
  @get:JsonProperty("deliusEventNumber", required = true) val deliusEventNumber: String,

  @get:JsonProperty("assessedAt", required = true) val assessedAt: Instant,

  @get:JsonProperty("assessedBy", required = true) val assessedBy: ApplicationAssessedAssessedBy,

  @Schema(example = "Rejected", required = true, description = "")
  @get:JsonProperty("decision", required = true) val decision: String,

  @Schema(example = "484b8b5e-6c3b-4400-b200-425bbe410713", description = "The UUID of an assessment of an application for an AP place")
  @get:JsonProperty("assessmentId") val assessmentId: UUID? = null,

  @Schema(example = "Risk too low", description = "")
  @get:JsonProperty("decisionRationale") val decisionRationale: String? = null,

  @get:JsonProperty("arrivalDate") val arrivalDate: Instant? = null,

  val personTier: EventTier? = null,
) : Cas1DomainEventPayload
