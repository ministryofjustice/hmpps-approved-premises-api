package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.Person
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ApplicationTimeline
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1SmokerStatusDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.CaseDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.health.DietAndAllergyResponse
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.licence.Licence
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.BookingDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.CsraSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.NotFoundProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.OfflineApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.jpa.entity.UserPermission
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.HealthAndMedicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.LicenceService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderRisksService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.SentryService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UserService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1ApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1UserAccessService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1LaoStrategy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.BoxedApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.Cas1ApplicationTimelineModel
import uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer.cas1.Cas1PersonalTimelineTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.extractEntityFromCasResult

@Cas1Controller
@Tag(name = "CAS1 People")
class Cas1PeopleController(
  private val userService: UserService,
  private val offenderDetailService: OffenderDetailService,
  private val cas1ApplicationService: Cas1ApplicationService,
  private val cas1PersonalTimelineTransformer: Cas1PersonalTimelineTransformer,
  private val cas1TimelineService: Cas1TimelineService,
  private val sentryService: SentryService,
  private val offenderRiskService: OffenderRisksService,
  private val userAccessService: Cas1UserAccessService,
  private val licenceService: LicenceService,
  private val offenderService: OffenderService,
  private val healthAndMedicationService: HealthAndMedicationService,
  private val caseService: CaseService,
) {

  companion object {
    const val TIMELINE_APPLICATION_LIMIT = 50
  }

  @Operation(summary = "Returns a timeline of all applications for a Person.")
  @GetMapping("/people/{crn}/timeline")
  fun getTimelineForCrn(@PathVariable crn: String): ResponseEntity<Cas1PersonalTimeline> {
    val user = userService.getUserForRequest()

    val timeline = when (val personInfoResult = offenderDetailService.getPersonInfoResult(crn, user.cas1LaoStrategy(), includeTier = false)) {
      is PersonInfoResult.NotFound -> throw NotFoundProblem(crn, "Offender")
      is PersonInfoResult.Success.Full -> buildPersonInfoWithTimeline(personInfoResult, crn)
      is PersonInfoResult.Success.Restricted -> buildPersonInfoWithoutTimeline(personInfoResult)
    }

    return ResponseEntity.ok(timeline)
  }

  @Operation(
    summary = "Returns a risk profile for a Person.",
    description = "Returns a 404 if a case for the CRN has not been previously registered in CAS.",
  )
  @GetMapping("/people/{crn}/risk-profile")
  fun getPersonRiskProfile(@PathVariable crn: String): ResponseEntity<PersonRisks> {
    val case = caseService.getCase(crn)
      ?: throw NotFoundProblem(crn, "Case").also { sentryService.captureException(it) }

    val personRisks = offenderRiskService.getPersonRisks(case)
    return ResponseEntity.ok(personRisks)
  }

  @Operation(summary = "Returns a licence and it's conditions for a Person.")
  @GetMapping("/people/{crn}/licence-details")
  fun getPersonLicence(@PathVariable crn: String): ResponseEntity<Licence> {
    userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_AP_RESIDENT_PROFILE)

    val licence = licenceService.getLicence(crn)
    return ResponseEntity.ok(extractEntityFromCasResult(licence))
  }

  @Operation(summary = "Returns a list of CSRA summaries for a Person.")
  @GetMapping("/people/{crn}/csra-summaries")
  fun getCsraSummaries(@PathVariable crn: String): ResponseEntity<List<CsraSummary>> {
    userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_AP_RESIDENT_PROFILE)
    val laoStrategy = LaoStrategy.checkUserAccess(userService.getDeliusUserNameForRequest())

    val csraSummaries = offenderService.getCsraSummariesForOffender(crn, laoStrategy)

    return ResponseEntity.ok(extractEntityFromCasResult(csraSummaries))
  }

  @Deprecated("Use /people/{crn}/smoker-status instead")
  @Operation(summary = "Returns booking details for a Person.")
  @GetMapping("/people/{crn}/booking-details")
  fun getOffenderBookingDetails(@PathVariable crn: String): ResponseEntity<BookingDetails> {
    userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_AP_RESIDENT_PROFILE)

    val bookingDetails = extractEntityFromCasResult(offenderService.getOffenderBookingDetails(crn))

    return ResponseEntity.ok(bookingDetails)
  }

  @Operation(summary = "Returns smoker status for a Person.")
  @GetMapping("/people/{crn}/smoker-status")
  fun getOffenderSmokerStatus(@PathVariable crn: String): ResponseEntity<Cas1SmokerStatusDto> {
    userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_AP_RESIDENT_PROFILE)

    val smokingStatus = extractEntityFromCasResult(offenderService.getOffenderSmokerStatus(crn))

    return ResponseEntity.ok(smokingStatus)
  }

  @Operation(summary = "Returns diet and allergy details for a Person.")
  @GetMapping("/people/{crn}/diet-and-allergy-details")
  fun getOffenderDietAndAllergyDetails(@PathVariable crn: String): ResponseEntity<DietAndAllergyResponse> {
    userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_AP_RESIDENT_PROFILE)

    val dietAndAllergyDetails = extractEntityFromCasResult(healthAndMedicationService.getDietAndAllergyDetails(crn))

    return ResponseEntity.ok(dietAndAllergyDetails)
  }

  @Operation(summary = "Returns the case detail for a Person.")
  @GetMapping("/people/{crn}/case-detail")
  fun getOffenderCaseDetail(@PathVariable crn: String): ResponseEntity<CaseDetail> {
    userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_AP_RESIDENT_PROFILE)

    val caseDetail = extractEntityFromCasResult(offenderService.getCaseDetail(crn))

    return ResponseEntity.ok(caseDetail)
  }

  private fun buildPersonInfoWithoutTimeline(personInfo: PersonInfoResult.Success.Restricted): Cas1PersonalTimeline = cas1PersonalTimelineTransformer.transformApplicationTimelineModels(personInfo, emptyList())

  @SuppressWarnings("MagicNumber")
  private fun buildPersonInfoWithTimeline(personInfo: PersonInfoResult.Success.Full, crn: String): Cas1PersonalTimeline {
    val regularSubmittedApplications = getRegularSubmittedApplications(crn)
    val offlineApplications = getOfflineApplications(crn)
    val combinedApplications = (regularSubmittedApplications + offlineApplications).take(TIMELINE_APPLICATION_LIMIT)

    if (combinedApplications.size == TIMELINE_APPLICATION_LIMIT) {
      sentryService.captureErrorMessage(
        "Person Timeline results truncated to 50 applications. CRN: $crn. Regular: ${regularSubmittedApplications.size}, Offline: ${offlineApplications.size}. Consider adding paging.",
      )
    }

    val applicationTimelineModels = combinedApplications.map { application ->
      val applicationId = application.map(
        ApprovedPremisesApplicationEntity::id,
        OfflineApplicationEntity::id,
      )
      val cas1timelineEvents = cas1TimelineService.getApplicationTimelineEvents(applicationId)
      Cas1ApplicationTimelineModel(application, cas1timelineEvents)
    }.sortedByDescending { it.application.createdAt() }

    return cas1PersonalTimelineTransformer.transformApplicationTimelineModels(personInfo, applicationTimelineModels)
  }

  private fun getRegularSubmittedApplications(crn: String) = cas1ApplicationService
    .getSubmittedApplicationsForCrn(crn, limit = TIMELINE_APPLICATION_LIMIT)
    .map { BoxedApplication.of(it) }

  private fun getOfflineApplications(crn: String) = cas1ApplicationService
    .getOfflineApplicationsForCrn(crn, limit = TIMELINE_APPLICATION_LIMIT)
    .map { BoxedApplication.of(it) }
}

data class Cas1PersonalTimeline(
  val person: Person,
  val applications: List<Cas1ApplicationTimeline>,
)
