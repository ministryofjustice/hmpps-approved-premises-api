package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.integration.seed

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.seed.Cas2ApplicationNoteRedactedCsvRow
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationNoteEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.CsvBuilder
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.seed.SeedTestBase
import java.util.UUID

class Cas2ApplicationNoteRedactedSeedJobTest : SeedTestBase() {
  @Test
  fun `rejects a CSV missing the CRN header without changing notes`() {
    val note = createNote(crn = "A123456", body = "Original note")

    seed(SeedFileType.cas2ApplicationNoteRedacted, "application_note_id\n${note.id}\n")

    assertThat(logEntries).anyMatch {
      it.level == "error" &&
        it.message == "Unable to complete Seed Job" &&
        it.throwable?.message?.contains("required headers: [crn]") == true
    }
    assertThat(cas2NoteRepository.findById(note.id).orElseThrow().body).isEqualTo("Original note")
  }

  @Test
  fun `rejects invalid note identifiers without changing any notes`() {
    val note = createNote(crn = "A123456", body = "Original note")

    seed(
      SeedFileType.cas2ApplicationNoteRedacted,
      """
        application_note_id,crn
        ${note.id},A123456
        invalid-uuid,A123456
      """.trimIndent(),
    )

    assertThat(logEntries).anyMatch {
      it.level == "error" &&
        it.message == "Unable to complete Seed Job" &&
        it.throwable?.message?.contains("Unable to deserialize CSV at row: 2: Invalid UUID string: invalid-uuid") == true
    }
    assertThat(cas2NoteRepository.findById(note.id).orElseThrow().body).isEqualTo("Original note")
  }

  @Test
  fun `rejects missing notes and rolls back earlier redactions`() {
    val note = createNote(crn = "A123456", body = "Original note")
    val missingId = UUID.randomUUID()

    seed(
      SeedFileType.cas2ApplicationNoteRedacted,
      rowsToCsv(
        listOf(
          Cas2ApplicationNoteRedactedCsvRow(note.id, "A123456"),
          Cas2ApplicationNoteRedactedCsvRow(missingId, "A123456"),
        ),
      ),
    )

    assertError(2, "Application note with id $missingId not found")
    assertThat(cas2NoteRepository.findById(note.id).orElseThrow().body).isEqualTo("Original note")
  }

  @Test
  fun `rejects a mismatched CRN and rolls back earlier redactions`() {
    val first = createNote(crn = "A123456", body = "First note")
    val second = createNote(crn = "B123456", body = "Second note")

    seed(
      SeedFileType.cas2ApplicationNoteRedacted,
      rowsToCsv(
        listOf(
          Cas2ApplicationNoteRedactedCsvRow(first.id, "A123456"),
          Cas2ApplicationNoteRedactedCsvRow(second.id, "C123456"),
        ),
      ),
    )

    assertError(2, "Application note with id ${second.id} does not belong to application with crn C123456")
    assertThat(cas2NoteRepository.findById(first.id).orElseThrow().body).isEqualTo("First note")
    assertThat(cas2NoteRepository.findById(second.id).orElseThrow().body).isEqualTo("Second note")
  }

  @Test
  fun `redacts only the specified notes when identifiers and CRNs match`() {
    val first = createNote(crn = "A123456", body = "First note")
    val second = createNote(crn = "B123456", body = "Second note")
    val unchanged = createNote(crn = "C123456", body = "Unchanged note")

    seed(
      SeedFileType.cas2ApplicationNoteRedacted,
      rowsToCsv(
        listOf(
          Cas2ApplicationNoteRedactedCsvRow(first.id, "A123456"),
          Cas2ApplicationNoteRedactedCsvRow(second.id, "B123456"),
        ),
      ),
    )

    assertThat(logEntries).noneMatch { it.level == "error" }
    assertThat(cas2NoteRepository.findById(first.id).orElseThrow().body).isEqualTo("REDACTED by application support")
    assertThat(cas2NoteRepository.findById(second.id).orElseThrow().body).isEqualTo("REDACTED by application support")
    assertThat(cas2NoteRepository.findById(unchanged.id).orElseThrow().body).isEqualTo("Unchanged note")
  }

  private fun createNote(crn: String, body: String): Cas2ApplicationNoteEntity {
    val user = cas2UserEntityFactory.produceAndPersist()
    val application = cas2ApplicationEntityFactory.produceAndPersist {
      withCreatedByUser(user)
      withCrn(crn)
    }

    return cas2NoteEntityFactory.produceAndPersist {
      withApplication(application)
      withCreatedByUser(user)
      withBody(body)
    }
  }

  private fun rowsToCsv(rows: List<Cas2ApplicationNoteRedactedCsvRow>): String {
    val builder = CsvBuilder()
      .withUnquotedFields("application_note_id", "crn")
      .newRow()

    rows.forEach {
      builder.withQuotedFields(it.applicationNoteId, it.crn).newRow()
    }

    return builder.build()
  }
}
