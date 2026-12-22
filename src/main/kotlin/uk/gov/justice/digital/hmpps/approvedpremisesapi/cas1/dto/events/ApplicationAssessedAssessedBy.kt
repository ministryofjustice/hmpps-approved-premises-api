package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty

data class ApplicationAssessedAssessedBy(

  @get:JsonProperty("staffMember") val staffMember: StaffMember? = null,

  @get:JsonProperty("probationArea") val probationArea: ProbationArea? = null,

  @get:JsonProperty("cru") val cru: Cru? = null,
)
