package uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonregister

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

@JsonIgnoreProperties(ignoreUnknown = true)
data class PrisonDetails(
  val prisonId: String,
  val prisonName: String,
)
