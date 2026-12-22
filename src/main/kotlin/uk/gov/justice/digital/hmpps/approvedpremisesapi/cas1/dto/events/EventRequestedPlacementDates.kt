package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import java.time.LocalDate

data class EventRequestedPlacementDates(
  val startDate: LocalDate,
  val endDate: LocalDate?,
)
