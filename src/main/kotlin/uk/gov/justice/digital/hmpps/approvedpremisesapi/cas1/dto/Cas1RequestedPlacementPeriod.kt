package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto

import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

data class Cas1RequestedPlacementPeriod(
  val arrival: LocalDate,
  val arrivalFlexible: Boolean?,
  @Schema(description = "Duration requested by the applicant, which may be the default duration if not overridden")
  val duration: Int?,
)
