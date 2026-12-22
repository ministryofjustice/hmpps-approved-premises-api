package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class Cas2ApplicationSubmittedEventDetails(

  @get:JsonProperty("applicationId", required = true) val applicationId: UUID,

  @Schema(example = "https://community-accommodation-tier-2-dev.hmpps.service.justice.gov.uk/applications/484b8b5e-6c3b-4400-b200-425bbe410713", required = true, description = "")
  @get:JsonProperty("applicationUrl", required = true) val applicationUrl: String,

  @get:JsonProperty("personReference", required = true) val personReference: PersonReference,

  @get:JsonProperty("submittedAt", required = true) val submittedAt: Instant,

  @get:JsonProperty("submittedBy", required = true) val submittedBy: Cas2ApplicationSubmittedEventDetailsSubmittedBy,

  @get:JsonProperty("applicationOrigin", required = true) val applicationOrigin: String = "homeDetentionCurfew",

  val cohort: Cas2EventCohort? = null,

  @Schema(example = "Thu Mar 30 01:00:00 BST 2023", description = "")
  @get:JsonProperty("bailHearingDate") val bailHearingDate: LocalDate? = null,

  @Schema(example = "BRI", description = "")
  @get:JsonProperty("referringPrisonCode") val referringPrisonCode: String? = null,

  @Schema(example = "Leeds | Bradford", description = "")
  @get:JsonProperty("preferredAreas") val preferredAreas: String? = null,

  @Schema(example = "Thu Mar 30 01:00:00 BST 2023", description = "")
  @get:JsonProperty("hdcEligibilityDate") val hdcEligibilityDate: LocalDate? = null,

  @Schema(example = "Sun Apr 30 01:00:00 BST 2023", description = "")
  @get:JsonProperty("conditionalReleaseDate") val conditionalReleaseDate: LocalDate? = null,
)
