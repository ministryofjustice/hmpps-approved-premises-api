package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto

import java.time.LocalDate

data class Cas1EligibilityOverrideDto(
  val reason: String,
  val supportingInformation: String,
  val approvingManagerName: String,
  val approvalDate: LocalDate,
)
