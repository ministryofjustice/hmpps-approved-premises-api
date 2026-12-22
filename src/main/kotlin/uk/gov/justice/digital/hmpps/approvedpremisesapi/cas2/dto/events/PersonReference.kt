package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import com.fasterxml.jackson.annotation.JsonProperty

data class PersonReference(

  @get:JsonProperty("noms", required = true) val noms: String,

  @get:JsonProperty("crn") val crn: String? = null,
)
