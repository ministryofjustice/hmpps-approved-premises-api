package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity

import java.time.LocalDate

data class Cas1PlacementApplicationDates(
  val expectedArrival: LocalDate,
  val duration: Int?,
) {
  fun expectedDeparture(): LocalDate? = duration?.let { expectedArrival.plusDays(it.toLong()) }
}
