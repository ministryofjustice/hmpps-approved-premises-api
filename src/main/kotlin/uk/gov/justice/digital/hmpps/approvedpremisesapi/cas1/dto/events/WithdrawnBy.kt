package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty

data class WithdrawnBy(

  @get:JsonProperty("staffMember", required = true) val staffMember: StaffMember,

  @get:JsonProperty("probationArea", required = true) val probationArea: ProbationArea,
)
