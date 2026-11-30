package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.seed

import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.AssessmentRepository
import java.util.UUID

@Component
class Cas1FurtherInfoBugFixSeedJob(
  private val assessmentRepository: AssessmentRepository,
) : SeedJob<Cas1FurtherInfoBugFixSeedCsvRow> {
  override fun requiredHeaders() = setOf(
    "assessment_id",
  )

  private val log = LoggerFactory.getLogger(this::class.java)

  override fun seedFileType() = SeedFileType.approvedPremisesAssessmentMoreInfoBugFix

  override fun deserializeRow(columns: Map<String, String>) = Cas1FurtherInfoBugFixSeedCsvRow(
    assessmentId = columns["assessment_id"]!!.trim(),
  )

  override fun processRow(row: Cas1FurtherInfoBugFixSeedCsvRow) {
    val assessment = assessmentRepository.findByIdOrNull(UUID.fromString(row.assessmentId))
      ?: error("Assessment with identifier '${row.assessmentId}' does not exist")

    val updatedJson = assessment.data?.replace(
      Regex("sufficient-information-confirm\"\\s*:\\s*\\{\\s*\"confirm\"\\s*:\\s*\"no\"\\s*}"),
      "sufficient-information-confirm\":{\"confirm\":\"yes\"}",
    )

    if (updatedJson != null) {
      assessment.data = updatedJson
      assessmentRepository.save(assessment)
      log.info("Updated JSON for assessment ${assessment.id}")
    }
  }
}

data class Cas1FurtherInfoBugFixSeedCsvRow(
  val assessmentId: String,
)
