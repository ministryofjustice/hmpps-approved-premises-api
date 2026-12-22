package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.service

import jakarta.transaction.Transactional
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3BookingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ProbationDeliveryUnitRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalCurrentApplicationDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3ExternalLatestBookingPremisesDto
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.Cas3SubmitApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.transformer.Cas3ApplicationTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.CaseSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApplicationSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.LockableApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ProbationRegionRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.TemporaryAccommodationApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.TemporaryAccommodationApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.ValidationErrors
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.validatedCasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonRisks
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonSummaryInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.AssessmentService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderRisksService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.OffenderService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UserAccessService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UserService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas3LaoStrategy
import java.time.Clock
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Service
class Cas3ApplicationService(
  private val applicationRepository: ApplicationRepository,
  private val temporaryAccommodationApplicationRepository: TemporaryAccommodationApplicationRepository,
  private val lockableApplicationRepository: LockableApplicationRepository,
  private val probationDeliveryUnitRepository: ProbationDeliveryUnitRepository,
  private val probationRegionRepository: ProbationRegionRepository,
  private val userRepository: UserRepository,
  private val cas3BookingRepository: Cas3BookingRepository,
  private val userService: UserService,
  private val userAccessService: UserAccessService,
  private val assessmentService: AssessmentService,
  private val cas3DomainEventService: Cas3DomainEventService,
  private val offenderService: OffenderService,
  private val offenderRisksService: OffenderRisksService,
  private val jsonMapper: JsonMapper,
  private val cas3BookingService: Cas3BookingService,
  private val clock: Clock,
  private val transformer: Cas3ApplicationTransformer,
  private val caseService: CaseService,
) {
  fun getApplicationSummariesForUser(user: UserEntity): List<ApplicationSummary> = applicationRepository.findAllTemporaryAccommodationSummariesCreatedByUser(user.id)

  fun getCurrentPremisesByCrn(crn: String): Cas3ExternalLatestBookingPremisesDto? = temporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn)
    .firstNotNullOfOrNull { application ->
      cas3BookingService.getLatestArrivedBooking(application.id)
        ?.let { transformer.transformToCas3PremisesSummary(it) }
    }

  fun getCurrentApplication(crn: String): Cas3ExternalCurrentApplicationDto? = temporaryAccommodationApplicationRepository.findByCrnOrderByCreatedAtDesc(crn)
    .firstOrNull {
      val now = OffsetDateTime.now(clock)
      val draftExpiryLimitMonths = 2L
      when {
        it.arrivalDate != null -> it.arrivalDate!! >= now
        it.personReleaseDate != null -> it.personReleaseDate!! >= now.toLocalDate()
        else -> it.createdAt >= now.minusMonths(draftExpiryLimitMonths)
      }
    }
    ?.let {
      transformer.transformToExternalCurrentApplicationDto(
        application = it,
        bookings = cas3BookingRepository.findAllBookingEntityCreatedAtDesc(it.id),
      )
    }

  @Suppress("TooGenericExceptionThrown")
  fun getApplicationForUsername(
    applicationId: UUID,
    userDistinguishedName: String,
  ): CasResult<TemporaryAccommodationApplicationEntity> {
    val applicationEntity = temporaryAccommodationApplicationRepository.findByIdOrNull(applicationId)
      ?: return CasResult.NotFound("Application", applicationId.toString())

    if (applicationEntity.deletedAt != null) {
      return CasResult.NotFound("Application", applicationId.toString())
    }

    val userEntity = userRepository.findByDeliusUsername(userDistinguishedName)
      ?: throw RuntimeException("Could not get user")

    val canAccess = userAccessService.userCanViewCas3Application(userEntity, applicationEntity)

    return if (canAccess) {
      CasResult.Success(applicationEntity)
    } else {
      CasResult.Unauthorised()
    }
  }

  fun createApplication(
    crn: String,
    user: UserEntity,
    convictionId: Long?,
    deliusEventNumber: String?,
    offenceId: String?,
    createWithRisks: Boolean? = true,
    personInfo: PersonInfoResult.Success.Full,
    referredBy: String? = null,
    referralContext: String? = null,
  ): CasResult<TemporaryAccommodationApplicationEntity> {
    if (!user.hasRole(UserRole.CAS3_REFERRER)) {
      return CasResult.Unauthorised()
    }

    return validatedCasResult {
      val caseSummary =
        when (
          val personSummaryInfoResult = offenderService.getPersonSummaryInfoResult(crn, user.cas3LaoStrategy(), includeTier = false)
        ) {
          is PersonSummaryInfoResult.NotFound -> return@validatedCasResult "$.crn" hasSingleValidationError "doesNotExist"
          is PersonSummaryInfoResult.Success.Restricted ->
            return@validatedCasResult "$.crn" hasSingleValidationError "userPermission"

          is PersonSummaryInfoResult.Success.Full -> personSummaryInfoResult.summary
        }

      if (convictionId == null) {
        "$.convictionId" hasValidationError "empty"
      }

      if (deliusEventNumber == null) {
        "$.deliusEventNumber" hasValidationError "empty"
      }

      if (offenceId == null) {
        "$.offenceId" hasValidationError "empty"
      }

      if (validationErrors.any()) {
        return@validatedCasResult fieldValidationError
      }

      val case = caseService.ensureCaseExists(crn)

      val riskRatings: PersonRisks? = if (createWithRisks == true) {
        offenderRisksService.getPersonRisks(case)
      } else {
        null
      }

      val prisonName = getPrisonName(personInfo)

      val createdApplication = applicationRepository.save(
        createApplicationEntity(
          crn,
          user,
          convictionId,
          deliusEventNumber,
          offenceId,
          riskRatings,
          caseSummary,
          prisonName,
          referredBy,
          referralContext,
        ),
      )

      success(createdApplication)
    }
  }

  @SuppressWarnings("ReturnCount")
  fun updateApplication(
    applicationId: UUID,
    data: String,
  ): CasResult<TemporaryAccommodationApplicationEntity> {
    lockableApplicationRepository.acquirePessimisticLock(applicationId)
    val application = applicationRepository.findByIdOrNull(applicationId)
      ?: return CasResult.NotFound("Application", applicationId.toString())

    if (application !is TemporaryAccommodationApplicationEntity) {
      return CasResult.GeneralValidationError("onlyCas3Supported")
    }

    val user = userService.getUserForRequest()

    if (application.createdByUser != user) {
      return CasResult.Unauthorised()
    }

    if (application.deletedAt != null) {
      return CasResult.GeneralValidationError("This application has already been deleted")
    }

    if (application.submittedAt != null) {
      return CasResult.GeneralValidationError("This application has already been submitted")
    }

    application.apply {
      this.data = data
    }

    val savedApplication = applicationRepository.save(application)

    return CasResult.Success(savedApplication)
  }

  @SuppressWarnings("ReturnCount")
  @Transactional
  fun submitApplication(
    applicationId: UUID,
    submitApplication: Cas3SubmitApplication,
  ): CasResult<ApplicationEntity> {
    lockableApplicationRepository.acquirePessimisticLock(applicationId)
    var application =
      applicationRepository.findByIdOrNull(
        applicationId,
      ) ?: return CasResult.NotFound("TemporaryAccommodationApplicationEntity", applicationId.toString())

    if (application.deletedAt != null) {
      return CasResult.GeneralValidationError("This application has already been deleted")
    }

    val serializedTranslatedDocument = jsonMapper.writeValueAsString(submitApplication.translatedDocument)

    val user = userService.getUserForRequest()

    if (application.createdByUser != user) {
      return CasResult.Unauthorised()
    }

    if (application.submittedAt != null) {
      return CasResult.GeneralValidationError("This application has already been submitted")
    }

    val validationErrors = ValidationErrors()
    val applicationData = application.data

    if (applicationData == null) {
      validationErrors["$.data"] = "empty"
    }

    if (validationErrors.any()) {
      return CasResult.FieldValidationError(validationErrors)
    }

    (application as TemporaryAccommodationApplicationEntity).apply {
      submittedAt = OffsetDateTime.now()
      document = serializedTranslatedDocument
      arrivalDate = OffsetDateTime.of(submitApplication.arrivalDate, LocalTime.MIDNIGHT, ZoneOffset.UTC)
      isRegisteredSexOffender = submitApplication.isRegisteredSexOffender
      isHistoryOfSexualOffence = submitApplication.isHistoryOfSexualOffence
      isConcerningSexualBehaviour = submitApplication.isConcerningSexualBehaviour
      needsAccessibleProperty = submitApplication.needsAccessibleProperty
      hasHistoryOfArson = submitApplication.hasHistoryOfArson
      isConcerningArsonBehaviour = submitApplication.isConcerningArsonBehaviour
      isDutyToReferSubmitted = submitApplication.isDutyToReferSubmitted
      dutyToReferSubmissionDate = submitApplication.dutyToReferSubmissionDate
      dutyToReferOutcome = submitApplication.dutyToReferOutcome
      isEligible = submitApplication.isApplicationEligible
      eligibilityReason = submitApplication.eligibilityReason
      dutyToReferLocalAuthorityAreaName = submitApplication.dutyToReferLocalAuthorityAreaName
      personReleaseDate = submitApplication.personReleaseDate
      prisonReleaseTypes = submitApplication.prisonReleaseTypes?.joinToString(",")
      probationRegion = when (submitApplication.outOfRegionProbationRegionId) {
        null -> user.probationRegion
        else -> probationRegionRepository.findByIdOrNull(submitApplication.outOfRegionProbationRegionId)!!
      }
      probationDeliveryUnit = when (submitApplication.outOfRegionPduId) {
        null -> probationDeliveryUnitRepository.findByIdOrNull(submitApplication.probationDeliveryUnitId)
        else -> probationDeliveryUnitRepository.findByIdOrNull(submitApplication.outOfRegionPduId)
      }
      eligibilityOverrideReason = submitApplication.eligibilityOverride?.reason
      eligibilityOverrideSupportingInformation = submitApplication.eligibilityOverride?.supportingInformation
      eligibilityOverrideApprovingManagerName = submitApplication.eligibilityOverride?.approvingManagerName
      previousReferralProbationRegion = submitApplication.outOfRegionProbationRegionId?.let { user.probationRegion }
      previousReferralProbationDeliveryUnit = submitApplication.outOfRegionPduId?.let { probationDeliveryUnitRepository.findByIdOrNull(submitApplication.probationDeliveryUnitId)!! }
    }

    assessmentService.createTemporaryAccommodationAssessment(application, submitApplication.summaryData)

    application = applicationRepository.save(application)

    cas3DomainEventService.saveReferralSubmittedEvent(application)

    return CasResult.Success(application)
  }

  @Transactional
  fun markApplicationAsDeleted(applicationId: UUID): CasResult<Unit> {
    val user = userService.getUserForRequest()
    val application = applicationRepository.findByIdOrNull(applicationId)
      ?: return CasResult.NotFound("TemporaryAccommodationApplication", applicationId.toString())

    if (!isUserAuthorizedToAccessApplication(user, application)) {
      return CasResult.Unauthorised()
    }

    return if (application.submittedAt == null) {
      markAsDeleted(application, user)
    } else {
      CasResult.GeneralValidationError("Cannot mark as deleted: temporary accommodation application already submitted.")
    }
  }

  private fun createApplicationEntity(
    crn: String,
    user: UserEntity,
    convictionId: Long?,
    deliusEventNumber: String?,
    offenceId: String?,
    riskRatings: PersonRisks?,
    caseSummary: CaseSummary,
    prisonName: String?,
    referredBy: String? = null,
    referralContext: String? = null,
  ): TemporaryAccommodationApplicationEntity = TemporaryAccommodationApplicationEntity(
    id = UUID.randomUUID(),
    crn = crn,
    createdByUser = user,
    data = null,
    document = null,
    createdAt = OffsetDateTime.now(),
    submittedAt = null,
    deletedAt = null,
    convictionId = convictionId!!,
    eventNumber = deliusEventNumber!!,
    offenceId = offenceId!!,
    riskRatings = riskRatings,
    assessments = mutableListOf(),
    probationRegion = user.probationRegion,
    nomsNumber = caseSummary.nomsId,
    arrivalDate = null,
    isRegisteredSexOffender = null,
    needsAccessibleProperty = null,
    hasHistoryOfArson = null,
    isDutyToReferSubmitted = null,
    dutyToReferSubmissionDate = null,
    isEligible = null,
    eligibilityReason = null,
    dutyToReferLocalAuthorityAreaName = null,
    dutyToReferOutcome = null,
    prisonNameOnCreation = prisonName,
    personReleaseDate = null,
    name = "${caseSummary.name.forename} ${caseSummary.name.surname}",
    isHistoryOfSexualOffence = null,
    isConcerningSexualBehaviour = null,
    isConcerningArsonBehaviour = null,
    prisonReleaseTypes = null,
    probationDeliveryUnit = null,
    previousReferralProbationRegion = null,
    previousReferralProbationDeliveryUnit = null,
    referredBy = referredBy,
    referralContext = referralContext,
  )

  private fun getPrisonName(personInfo: PersonInfoResult.Success.Full): String? {
    val prisonName = when (personInfo.inmateDetail?.custodyStatus) {
      InmateStatus.IN,
      InmateStatus.TRN,
      -> {
        personInfo.inmateDetail.assignedLivingUnit?.agencyName ?: personInfo.inmateDetail.assignedLivingUnit?.agencyId
      }
      else -> null
    }
    return prisonName
  }

  private fun isUserAuthorizedToAccessApplication(user: UserEntity, application: ApplicationEntity): Boolean = userAccessService.userCanAccessTemporaryAccommodationApplication(user, application)

  private fun markAsDeleted(application: ApplicationEntity, user: UserEntity): CasResult<Unit> {
    application.deletedAt = OffsetDateTime.now()
    applicationRepository.saveAndFlush(application)
    cas3DomainEventService.saveDraftReferralDeletedEvent(application, user)
    return CasResult.Success(Unit)
  }
}
