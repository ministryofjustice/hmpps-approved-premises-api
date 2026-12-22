package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class AssessmentAppealed(

  @Schema(example = "484b8b5e-6c3b-4400-b200-425bbe410713", required = true, description = "The UUID of an application for an AP place")
  @get:JsonProperty("applicationId", required = true) val applicationId: UUID,

  @Schema(
    example = "https://approved-premises-dev.hmpps.service.justice.gov.uk/applications/484b8b5e-6c3b-4400-b200-425bbe410713",
    required = true,
    description = "The URL on the Approved Premises service at which a user can view a representation of an AP application and related resources, including bookings",
  )
  @get:JsonProperty("applicationUrl", required = true) val applicationUrl: String,

  @Schema(example = "dd450bbc-162d-4380-a103-9f261943b98f", required = true, description = "The UUID of an appeal for an application")
  @get:JsonProperty("appealId", required = true) val appealId: UUID,

  @Schema(
    example = "https://approved-premises-dev.hmpps.service.justice.gov.uk/applications/484b8b5e-6c3b-4400-b200-425bbe410713/appeals/dd450bbc-162d-4380-a103-9f261943b98f",
    required = true,
    description = "The URL on the Approved Premises service at which a user can view a representation of an appeal and related resources",
  )
  @get:JsonProperty("appealUrl", required = true) val appealUrl: String,

  @get:JsonProperty("personReference", required = true) val personReference: PersonReference,

  @Schema(example = "7", required = true, description = "Used in Delius to identify the 'event' via the first active conviction's 'index'")
  @get:JsonProperty("deliusEventNumber", required = true) val deliusEventNumber: String,

  @get:JsonProperty("createdAt", required = true) val createdAt: Instant,

  @get:JsonProperty("createdBy", required = true) val createdBy: StaffMember,

  @get:JsonProperty("appealDetail", required = true) val appealDetail: String,

  @get:JsonProperty("decision", required = true) val decision: AppealDecision,

  @get:JsonProperty("decisionDetail", required = true) val decisionDetail: String,
) : Cas1DomainEventPayload
