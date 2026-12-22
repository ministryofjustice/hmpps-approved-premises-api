package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto

import java.time.LocalDate

data class Cas1AuthorisedPlacementPeriod(
  val arrival: LocalDate,
  val arrivalFlexible: Boolean?,
  val duration: Int,
)
