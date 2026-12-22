package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class RequestForPlacementCreated(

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

  @Schema(example = "484b8b5e-6c3b-4400-b200-425bbe410713", required = true, description = "The UUID of a request for placement. Currently a proxy for PlacementApplicationId")
  @get:JsonProperty("requestForPlacementId", required = true) val requestForPlacementId: UUID,

  @get:JsonProperty("createdAt", required = true) val createdAt: Instant,

  @Schema(example = "Mon Jan 30 00:00:00 GMT 2023", required = true, description = "")
  @get:JsonProperty("expectedArrival", required = true) val expectedArrival: LocalDate,

  @Schema(example = "7", required = true, description = "")
  @get:JsonProperty("duration", required = true) val duration: Int?,

  @get:JsonProperty("requestForPlacementType", required = true) val requestForPlacementType: RequestForPlacementType,

  @get:JsonProperty("createdBy") val createdBy: StaffMember? = null,

  val personTier: EventTier? = null,
) : Cas1DomainEventPayload
