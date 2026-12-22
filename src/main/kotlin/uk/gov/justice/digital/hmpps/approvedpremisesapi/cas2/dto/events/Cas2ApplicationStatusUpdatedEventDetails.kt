package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class Cas2ApplicationStatusUpdatedEventDetails(

  @get:JsonProperty("applicationId", required = true) val applicationId: UUID,

  @Schema(example = "https://community-accommodation-tier-2-dev.hmpps.service.justice.gov.uk/applications/484b8b5e-6c3b-4400-b200-425bbe410713", required = true, description = "")
  @get:JsonProperty("applicationUrl", required = true) val applicationUrl: String,

  @get:JsonProperty("personReference", required = true) val personReference: PersonReference,

  @get:JsonProperty("newStatus", required = true) val newStatus: Cas2Status,

  @get:JsonProperty("updatedBy", required = true) val updatedBy: ExternalUser,

  @get:JsonProperty("updatedAt", required = true) val updatedAt: Instant,

  @get:JsonProperty("applicationOrigin", required = true) val applicationOrigin: String = "homeDetentionCurfew",

  val cohort: Cas2EventCohort? = null,
)
