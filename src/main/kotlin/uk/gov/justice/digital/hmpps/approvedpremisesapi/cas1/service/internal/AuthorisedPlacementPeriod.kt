package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.internal

import java.time.LocalDate

data class AuthorisedPlacementPeriod(
  val arrival: LocalDate,
  val arrivalFlexible: Boolean?,
  val duration: Int,
)
