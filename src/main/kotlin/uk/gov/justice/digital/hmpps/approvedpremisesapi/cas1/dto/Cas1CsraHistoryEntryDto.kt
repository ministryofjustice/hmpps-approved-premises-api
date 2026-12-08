package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto

import java.time.LocalDate

data class Cas1CsraHistoryEntryDto(
  val assessmentDate: LocalDate?,
  val classificationCode: String?,
  val assessmentComment: String?,
)
