package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import java.time.Instant

data class Cas2ArrivalEventDetails(
  val markedAsArrivedDateTime: Instant,
  val arrivedByUsername: String,
)
