package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import java.time.LocalDateTime

data class EventTier(
  val tierScore: String,
  val calculationDate: LocalDateTime,
  val provisional: Boolean?,
  val version: EventTierVersion,
)

enum class EventTierVersion {
  V2,
  V3,
}
