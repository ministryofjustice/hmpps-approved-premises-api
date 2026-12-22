package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class DestinationPremises(

  @get:JsonProperty("id", required = true) val id: UUID,

  @Schema(example = "New Place", required = true, description = "")
  @get:JsonProperty("name", required = true) val name: String,

  @Schema(example = "NENEW1", required = true, description = "")
  @get:JsonProperty("apCode", required = true) val apCode: String,

  @Schema(example = "Q061", required = true, description = "")
  @get:JsonProperty("legacyApCode", required = true) val legacyApCode: String,

  @get:JsonProperty("probationArea", required = true) val probationArea: ProbationArea,
)
