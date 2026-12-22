package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty

data class BookingMadeBookedBy(

  @get:JsonProperty("staffMember") val staffMember: StaffMember? = null,

  @get:JsonProperty("cru") val cru: Cru? = null,
)
