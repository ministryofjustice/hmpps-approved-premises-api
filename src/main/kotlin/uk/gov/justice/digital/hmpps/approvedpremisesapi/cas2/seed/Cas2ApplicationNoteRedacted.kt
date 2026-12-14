package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.seed

import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationNoteRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import java.util.UUID

@Component
class Cas2ApplicationNoteRedacted(
  private val cas2ApplicationNoteRepository: Cas2ApplicationNoteRepository,
) : SeedJob<Cas2ApplicationNoteRedactedCsvRow> {
  override fun requiredHeaders() = setOf("application_note_id", "crn")

  override fun seedFileType() = SeedFileType.cas2ApplicationNoteRedacted

  override fun deserializeRow(columns: Map<String, String>) = Cas2ApplicationNoteRedactedCsvRow(
    applicationNoteId = UUID.fromString(columns["application_note_id"]!!.trim()),
    crn = columns["crn"]!!.trim(),
  )

  @SuppressWarnings("TooGenericExceptionThrown")
  override fun processRow(row: Cas2ApplicationNoteRedactedCsvRow) {
    val applicationNoteId = row.applicationNoteId
    val note = cas2ApplicationNoteRepository.findById(applicationNoteId)
      .orElseThrow { RuntimeException("Application note with id $applicationNoteId not found") }
    note.application.crn == row.crn || throw RuntimeException("Application note with id $applicationNoteId does not belong to application with crn ${row.crn}")
    note.body = "REDACTED by application support"
    cas2ApplicationNoteRepository.save(note)
  }
}

data class Cas2ApplicationNoteRedactedCsvRow(
  val applicationNoteId: UUID,
  val crn: String,
)
