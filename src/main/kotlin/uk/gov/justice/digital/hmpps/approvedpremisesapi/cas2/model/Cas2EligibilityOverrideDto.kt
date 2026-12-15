package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model

data class Cas2EligibilityOverrideDto(
  val reason: String,
  val supportingInformation: String,
  val approvingManagerName: String,
)
