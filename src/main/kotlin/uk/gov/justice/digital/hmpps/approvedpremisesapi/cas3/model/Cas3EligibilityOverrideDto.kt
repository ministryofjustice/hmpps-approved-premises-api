package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model

data class Cas3EligibilityOverrideDto(
  val reason: String,
  val supportingInformation: String,
  val approvingManagerName: String,
)
