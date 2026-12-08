package uk.gov.justice.digital.hmpps.approvedpremisesapi.client.csraapi

import java.time.LocalDate

data class CsraHistory(
  val content: List<CsraHistoryRecord>,
  val page: Int,
  val size: Int,
  val totalElements: Long,
  val totalPages: Int,
)

data class CsraHistoryRecord(
  val finalRating: String?,
  val provisionalRating: String?,
  val finalReviewComment: String?,
  val finalRecordedDate: LocalDate?,
  val provisionalReviewComment: String?,
  val provisionalRecordedDate: LocalDate?,
)
