package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto

data class Cas1SmokerStatusDto(
  val status: Cas1SmokerStatus?,
)

@Suppress("ktlint:standard:enum-entry-name-case", "EnumNaming")
enum class Cas1SmokerStatus {
  smoker,
  nonSmoker,
  vaper,
}
