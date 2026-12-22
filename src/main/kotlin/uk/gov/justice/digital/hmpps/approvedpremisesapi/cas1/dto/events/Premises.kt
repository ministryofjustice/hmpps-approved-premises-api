package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class Premises(

  @get:JsonProperty("id", required = true) val id: UUID,

  @Schema(example = "Hope House", required = true, description = "")
  @get:JsonProperty("name", required = true) val name: String,

  @Schema(example = "NEHOPE1", required = true, description = "")
  @get:JsonProperty("apCode", required = true) val apCode: String,

  @Schema(example = "Q057", required = true, description = "The 'Q code' used in Delius to identify an Approved Premises")
  @get:JsonProperty("legacyApCode", required = true) val legacyApCode: String,

  @get:JsonProperty("localAuthorityAreaName", required = true) val localAuthorityAreaName: String,
)
