package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.seed

import org.slf4j.LoggerFactory
import org.springframework.core.io.DefaultResourceLoader
import org.springframework.stereotype.Component
import org.springframework.util.FileCopyUtils
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ApplicationStatusSeeding.activeStatuses
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.transformer.Cas2ApplicationsTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2AssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2AssessmentRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2StatusUpdateEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2StatusUpdateRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedColumns
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.insertHdcDates
import java.io.IOException
import java.io.InputStreamReader
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Component
@SuppressWarnings("LongParameterList")
class Cas2ApplicationsSeedJob(
  private val repository: Cas2ApplicationRepository,
  private val cas2UserRepository: Cas2UserRepository,
  private val statusUpdateRepository: Cas2StatusUpdateRepository,
  private val assessmentRepository: Cas2AssessmentRepository,
  private val cas2ApplicationsTransformer: Cas2ApplicationsTransformer,
) : SeedJob<Cas2ApplicationSeedCsvRow> {
  override fun requiredHeaders() = setOf("id", "nomsNumber", "crn", "state", "createdBy", "createdAt", "applicationOrigin", "bailHearingDate", "submittedAt", "statusUpdates", "location")

  private val log = LoggerFactory.getLogger(this::class.java)

  override fun seedFileType() = SeedFileType.cas2v2Applications

  override fun deserializeRow(columns: Map<String, String>) = Cas2ApplicationSeedCsvRow(
    id = UUID.fromString(columns["id"]!!.trim()),
    nomsNumber = columns["nomsNumber"]!!.trim(),
    crn = columns["crn"]!!.trim(),
    state = columns["state"]!!.trim(),
    createdBy = columns["createdBy"]!!.trim(),
    createdAt = OffsetDateTime.parse(columns["createdAt"]),
    applicationOrigin = cas2ApplicationsTransformer.applicationOriginFromText(columns["applicationOrigin"]!!.trim()),
    bailHearingDate = OffsetDateTime.parse(columns["bailHearingDate"]),
    submittedAt = parseDateIfNotNull(emptyToNull(columns["submittedAt"])),
    statusUpdates = columns["statusUpdates"]!!.trim(),
    location = columns["location"]!!.trim(),
    referringPrisonCode = columns["referringPrisonCode"]!!.trim(),
    cohort = SeedColumns(columns).getStringOrNull("cohort")?.let { Cas2Cohort.valueOf(it) },
  )

  @SuppressWarnings("TooGenericExceptionThrown", "TooGenericExceptionCaught")
  override fun processRow(row: Cas2ApplicationSeedCsvRow) {
    log.info("Setting up Application id ${row.id}")
    if (repository.findById(row.id).isPresent) {
      return log.info("Skipping ${row.id}: already seeded")
    }

    val applicant = cas2UserRepository.findByUsernameAndServiceOrigin(row.createdBy, Cas2ServiceOrigin.BAIL) ?: throw RuntimeException("Could not find applicant with cas2v2user ${row.createdBy}")

    try {
      createApplication(row, applicant)
    } catch (exception: Exception) {
      throw RuntimeException("Could not create application ${row.id}", exception)
    }
  }

  private fun createApplication(row: Cas2ApplicationSeedCsvRow, cas2UserEntity: Cas2UserEntity) {
    val application = repository.save(
      Cas2ApplicationEntity(
        id = row.id,
        crn = row.crn,
        nomsNumber = row.nomsNumber,
        createdAt = row.createdAt,
        createdByUser = cas2UserEntity,
        applicationOrigin = row.applicationOrigin,
        bailHearingDate = row.bailHearingDate.toLocalDate(),
        data = dataFor(state = row.state, nomsNumber = row.nomsNumber),
        document = documentFor(state = row.state, nomsNumber = row.nomsNumber),
        submittedAt = row.submittedAt,
        serviceOrigin = Cas2ServiceOrigin.BAIL,
        cohort = row.cohort,
      ),
    )
    if (row.submittedAt != null) {
      applyFirstClassFields(application, row)

      createAssessment(application)
    }
    if (row.statusUpdates != "0") {
      repeat(row.statusUpdates.toInt()) { idx -> createStatusUpdate(idx, application) }
    }
  }

  private fun applyFirstClassFields(application: Cas2ApplicationEntity, row: Cas2ApplicationSeedCsvRow) {
    repository.saveAndFlush(
      application.apply {
        referringPrisonCode = row.referringPrisonCode
        preferredAreas = "Happisburgh | Norfolk"
        hdcEligibilityDate = LocalDate.now()
        conditionalReleaseDate = LocalDate.now().plusMonths(2)
        telephoneNumber = "0800 123 456"
      },
    )
  }

  private fun createStatusUpdate(idx: Int, application: Cas2ApplicationEntity) {
    log.info("Seeding status update $idx for application ${application.id}")
    val assessor = cas2UserRepository.findByUserTypeAndServiceOrigin(Cas2UserType.EXTERNAL, Cas2ServiceOrigin.BAIL).random()
    val status = findStatusAtPosition(idx)
    statusUpdateRepository.save(
      Cas2StatusUpdateEntity(
        id = UUID.randomUUID(),
        application = application,
        assessment = application.assessment,
        assessor = assessor,
        description = status.description,
        label = status.label,
        statusId = status.id,
        createdAt = OffsetDateTime.now(),
      ),
    )
  }

  private fun createAssessment(application: Cas2ApplicationEntity) {
    val id = UUID.randomUUID()
    log.info("Seeding assessment $id for application ${application.id}")
    val assessment = assessmentRepository.save(
      Cas2AssessmentEntity(
        id = id,
        createdAt = OffsetDateTime.now(),
        application = application,
        serviceOrigin = application.serviceOrigin,
      ),
    )
    application.assessment = assessment
  }

  private fun findStatusAtPosition(idx: Int): Cas2AssessmentStatus = activeStatuses()[idx]

  private fun dataFor(state: String, nomsNumber: String): String {
    if (state != "NOT_STARTED") {
      return insertHdcDates(dataFixtureFor(nomsNumber))
    }
    return "{}"
  }

  private fun documentFor(state: String, nomsNumber: String): String {
    if (listOf("SUBMITTED", "IN_REVIEW").contains(state)) {
      return documentFixtureFor(nomsNumber)
    }
    return "{}"
  }

  private fun dataFixtureFor(nomsNumber: String): String = loadFixtureAsResource("data_$nomsNumber.json")

  private fun documentFixtureFor(nomsNumber: String): String = loadFixtureAsResource("document_$nomsNumber.json")

  private fun loadFixtureAsResource(filename: String): String {
    val path = "db/seed/dev+test/cas2v2_application_data/$filename"
    val loader = DefaultResourceLoader()
    return try {
      val resource = loader.getResource(path)
      val reader = InputStreamReader(resource.inputStream, "UTF-8")
      FileCopyUtils.copyToString(reader)
    } catch (e: IOException) {
      log.warn("FAILED to load seed fixture: " + e.message!!)
      "{}"
    }
  }

  private fun emptyToNull(value: String?) = value?.ifBlank { null }
  private fun parseDateIfNotNull(date: String?) = date?.let { OffsetDateTime.parse(it) }
}

data class Cas2ApplicationSeedCsvRow(
  val id: UUID,
  val nomsNumber: String,
  val crn: String,
  val applicationOrigin: ApplicationOrigin,
  val bailHearingDate: OffsetDateTime,
  // NOT_STARTED | IN-PROGRESS | SUBMITTED | IN_REVIEW
  val state: String,
  val createdBy: String,
  val createdAt: OffsetDateTime,
  val submittedAt: OffsetDateTime?,
  val statusUpdates: String,
  val location: String,
  val referringPrisonCode: String?,
  val cohort: Cas2Cohort?,
)
