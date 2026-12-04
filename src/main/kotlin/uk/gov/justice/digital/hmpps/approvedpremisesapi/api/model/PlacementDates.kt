package uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema

data class PlacementDates(

  @get:JsonProperty("expectedArrival", required = true) val expectedArrival: java.time.LocalDate,

  @Schema(description = "Duration in days")
  @get:JsonProperty("duration", required = true) val duration: Int,
)
