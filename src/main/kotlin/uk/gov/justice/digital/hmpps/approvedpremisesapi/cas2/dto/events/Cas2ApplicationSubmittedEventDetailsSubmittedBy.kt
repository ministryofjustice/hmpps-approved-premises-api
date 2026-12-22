package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.dto.events

import com.fasterxml.jackson.annotation.JsonProperty

data class Cas2ApplicationSubmittedEventDetailsSubmittedBy(

  @get:JsonProperty("staffMember", required = true) val staffMember: Cas2StaffMember,
)
