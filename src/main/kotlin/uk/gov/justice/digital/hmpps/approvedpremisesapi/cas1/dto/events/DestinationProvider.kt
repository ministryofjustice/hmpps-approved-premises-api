package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class DestinationProvider(

  @Schema(example = "Ext - North East Region", required = true, description = "")
  @get:JsonProperty("description", required = true) val description: String,

  @Schema(example = "f0703382-3e8f-49ff-82bc-b970c9fe1b35", required = true, description = "")
  @get:JsonProperty("id", required = true) val id: UUID,
)
