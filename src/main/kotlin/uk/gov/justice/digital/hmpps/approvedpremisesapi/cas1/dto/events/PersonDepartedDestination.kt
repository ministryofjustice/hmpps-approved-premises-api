package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty

data class PersonDepartedDestination(

  @get:JsonProperty("moveOnCategory", required = true) val moveOnCategory: MoveOnCategory,

  @get:JsonProperty("premises") val premises: DestinationPremises? = null,

  @get:JsonProperty("destinationProvider") val destinationProvider: DestinationProvider? = null,
)
