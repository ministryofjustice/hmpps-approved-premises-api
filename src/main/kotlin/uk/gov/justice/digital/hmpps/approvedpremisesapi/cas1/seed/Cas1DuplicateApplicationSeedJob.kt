package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.seed

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationCreationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationTimelineNoteService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.ForbiddenProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.NotFoundProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.asApiType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.ApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.extractEntityFromCasResult
import java.util.UUID

/**
 * Creates a duplicated version of an existing application, up to the point of submission.
 *
 * There are limitations to this approach:
 *
 * 1. Depending upon the age of the source application, the JSON data stored in 'data' may not be in the format
 * expected by the latest version of the UI, and as such it may be not be possible to submit the application
 * 2. The index offence event number for the source application must still be active, otherwise delius processing of events will fail
 * 3. Unlike when a new application is created, fresh Risk data will not be retrieved from OASys.
 * It is the user's responsibility to ensure this is up-to-date
 *
 * Given this, the seed job should be used judiciously and only in situations where it is not practical/reasonable
 * for the user to recreate the application manually.
 *
 * Using this seed job against a given application should always be tested in pre-prod to ensure that all the pages
 * of the application can be traversed, and the application can be submitted.
 */
@Component
class Cas1DuplicateApplicationSeedJob(
  private val applicationService: ApplicationService,
  private val offenderDetailService: OffenderDetailService,
  private val cas1ApplicationTimelineNoteService: Cas1ApplicationTimelineNoteService,
  private val cas1ApplicationCreationService: Cas1ApplicationCreationService,
) : SeedJob<Cas1DuplicateApplicationSeedCsvRow> {
  override fun requiredHeaders() = setOf(
    "application_id",
  )

  private val log = LoggerFactory.getLogger(this::class.java)

  override fun seedFileType() = SeedFileType.approvedPremisesDuplicateApplication

  override fun deserializeRow(columns: Map<String, String>) = Cas1DuplicateApplicationSeedCsvRow(
    applicationId = UUID.fromString(columns["application_id"]!!.trim()),
  )

  override fun processRow(row: Cas1DuplicateApplicationSeedCsvRow) {
    val applicationIdToDuplicate = row.applicationId

    log.info("Duplicating application $applicationIdToDuplicate")

    val sourceApplication = applicationService.getApplication(applicationIdToDuplicate)
      ?: error("Could not find application if id $applicationIdToDuplicate")

    if (sourceApplication !is ApprovedPremisesApplicationEntity) {
      error("Application $applicationIdToDuplicate is not cas 1")
    }

    val personInfo =
      when (
        val personInfoResult = offenderDetailService.getPersonInfoResult(
          crn = sourceApplication.crn,
          laoStrategy = LaoStrategy.Ignore,
        )
      ) {
        is PersonInfoResult.NotFound -> throw NotFoundProblem(
          personInfoResult.crn,
          "Offender",
        )

        is PersonInfoResult.Success.Restricted -> throw ForbiddenProblem()
        is PersonInfoResult.Success.Full -> personInfoResult
      }

    val createdByUser = sourceApplication.createdByUser

    val newApplication = extractEntityFromCasResult(
      cas1ApplicationCreationService.createApplication(
        crn = personInfo.offenderDetailSummary.otherIds.crn,
        user = createdByUser,
        convictionId = sourceApplication.convictionId,
        deliusEventNumber = sourceApplication.eventNumber,
        offenceId = sourceApplication.offenceId,
      ),
    )

    cas1ApplicationCreationService.updateApplication(
      applicationId = newApplication.applicationId,
      updateFields = Cas1ApplicationCreationService.Cas1ApplicationUpdateFields(
        isWomensApplication = sourceApplication.isWomensApplication,
        apType = sourceApplication.apType.asApiType(),
        releaseType = sourceApplication.releaseType?.apiType,
        arrivalDate = sourceApplication.arrivalDate?.toLocalDate(),
        data = sourceApplication.data!!,
        isInapplicable = sourceApplication.isInapplicable,
        noticeType = sourceApplication.noticeType,
        document = sourceApplication.document,
      ),
      createdByUser,
    )

    cas1ApplicationTimelineNoteService.saveApplicationTimelineNote(
      applicationId = newApplication.applicationId,
      note = "Application automatically created by Application Support by duplicating existing application ${sourceApplication.id}",
      user = null,
    )

    log.info("Have duplicated application $applicationIdToDuplicate as ${newApplication.applicationId}")
  }
}

data class Cas1DuplicateApplicationSeedCsvRow(
  val applicationId: UUID,
)
