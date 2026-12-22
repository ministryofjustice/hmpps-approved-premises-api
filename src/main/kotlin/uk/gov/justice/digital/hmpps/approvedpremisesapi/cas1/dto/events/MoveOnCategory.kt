package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class MoveOnCategory(

  @Schema(example = "B&B / Temp / Short-Term Housing", required = true, description = "")
  @get:JsonProperty("description", required = true) val description: String,

  @Schema(example = "MC05", required = true, description = "")
  @get:JsonProperty("legacyMoveOnCategoryCode", required = true) val legacyMoveOnCategoryCode: String,

  @Schema(example = "a3c3d3df-1e27-4ee5-aef6-8a0f0471075f", required = true, description = "")
  @get:JsonProperty("id", required = true) val id: UUID,
)
