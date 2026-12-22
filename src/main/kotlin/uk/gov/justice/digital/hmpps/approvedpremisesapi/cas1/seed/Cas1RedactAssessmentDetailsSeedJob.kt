package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.seed

import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationTimelineNoteService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.AssessmentRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import java.util.UUID

@Component
class Cas1RemoveAssessmentDetailsSeedJob(
  private val assessmentRepository: AssessmentRepository,
  private val jsonMapper: JsonMapper,
  private val cas1ApplicationTimelineNoteService: Cas1ApplicationTimelineNoteService,
) : SeedJob<Cas1RemoveAssessmentDetailsSeedCsvRow> {
  override fun requiredHeaders() = setOf(
    "assessment_id",
  )

  private val log = LoggerFactory.getLogger(this::class.java)

  override fun seedFileType() = SeedFileType.approvedPremisesRedactAssessmentDetails

  override fun deserializeRow(columns: Map<String, String>) = Cas1RemoveAssessmentDetailsSeedCsvRow(
    assessmentId = columns["assessment_id"]!!.trim(),
  )

  override fun processRow(row: Cas1RemoveAssessmentDetailsSeedCsvRow) {
    val assessment = assessmentRepository.findByIdOrNull(UUID.fromString(row.assessmentId))
      ?: error("Assessment with identifier '${row.assessmentId}' does not exist")

    assessment.data = removeAllButSufficientInformation(assessment.data)
    assessment.document = removeAllButSufficientInformation(assessment.document)

    assessmentRepository.save(assessment)

    if (assessment.data != null || assessment.document != null) {
      cas1ApplicationTimelineNoteService.saveApplicationTimelineNote(
        applicationId = assessment.application.id,
        note = "Assessment details redacted",
        user = null,
      )
    }

    log.info("Updated JSON for assessment ${assessment.id}")
  }

  fun removeAllButSufficientInformation(json: String?): String? {
    if (json == null) {
      return null
    }

    val dataModel: JsonNode = jsonMapper.readTree(json)

    dataModel.removeAll {
      it.isObject && !it.has("sufficient-information")
    }

    return jsonMapper.writeValueAsString(dataModel)
  }
}

data class Cas1RemoveAssessmentDetailsSeedCsvRow(
  val assessmentId: String,
)
