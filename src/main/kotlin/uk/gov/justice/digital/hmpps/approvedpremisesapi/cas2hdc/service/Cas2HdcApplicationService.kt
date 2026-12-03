package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.service

import jakarta.transaction.Transactional
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.Page
import org.springframework.stereotype.Service
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.Cas2ApplicationSubmittedEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.Cas2ApplicationSubmittedEventDetails
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.Cas2ApplicationSubmittedEventDetailsSubmittedBy
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.Cas2EventCohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.Cas2StaffMember
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.EventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.events.cas2.model.PersonReference
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.AssignmentType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.service.Cas2DomainEventService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.dto.Cas2HdcSubmitApplication
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationSummaryRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2LockableApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.controller.PaginationMetadata
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.ValidationErrors
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.CaseService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.Cas2NotifyTemplates
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.NotifyConfig
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.DomainEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.PersonInfoResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.EmailNotificationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.InmateDetailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.UpstreamApiException
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.PageCriteria
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.getMetadata
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.getPageableOrAllPages
import java.time.OffsetDateTime
import java.util.UUID

@SuppressWarnings("TooGenericExceptionThrown")
@Service
class Cas2HdcApplicationService(
  private val applicationRepository: Cas2ApplicationRepository,
  private val lockableApplicationRepository: Cas2LockableApplicationRepository,
  private val applicationSummaryRepository: Cas2ApplicationSummaryRepository,
  private val inmateDetailService: InmateDetailService,
  private val userAccessService: Cas2HdcUserAccessService,
  private val domainEventService: Cas2DomainEventService,
  private val emailNotificationService: EmailNotificationService,
  private val assessmentService: Cas2HdcAssessmentService,
  private val notifyConfig: NotifyConfig,
  private val jsonMapper: JsonMapper,
  private val caseService: CaseService,
  @Value("\${url-templates.frontend.cas2.application}") private val applicationUrlTemplate: String,
  @Value("\${url-templates.frontend.cas2.submitted-application-overview}") private val submittedApplicationUrlTemplate: String,
) {

  fun getApplicationSummaries(
    user: Cas2UserEntity,
    pageCriteria: PageCriteria<String>,
    assignmentType: AssignmentType,
  ): Pair<List<Cas2ApplicationSummary>, PaginationMetadata?> {
    val response = when (assignmentType) {
      AssignmentType.UNALLOCATED -> applicationSummaryRepository.findUnallocatedApplicationsInSamePrisonAsUser(
        user.activeNomisCaseloadId!!,
        getPageableOrAllPages(pageCriteria),
        Cas2ServiceOrigin.HDC.toString(),
      )

      AssignmentType.IN_PROGRESS -> applicationSummaryRepository.findInProgressApplications(
        user.id,
        getPageableOrAllPages(pageCriteria),
        Cas2ServiceOrigin.HDC.toString(),
      )

      AssignmentType.PRISON -> {
        applicationSummaryRepository.findAllocatedApplicationsInSamePrisonAsUser(
          user.activeNomisCaseloadId!!,
          getPageableOrAllPages(pageCriteria),
          Cas2ServiceOrigin.HDC.toString(),
        )
      }

      AssignmentType.ALLOCATED -> {
        applicationSummaryRepository.findApplicationsAssignedToUser(
          user.id,
          getPageableOrAllPages(pageCriteria),
          Cas2ServiceOrigin.HDC.toString(),
        )
      }

      AssignmentType.DEALLOCATED -> {
        val deallocatedApplicationIds =
          applicationRepository.findPreviouslyAssignedApplicationsInDifferentPrisonToUser(user.id, user.activeNomisCaseloadId!!, Cas2ServiceOrigin.HDC.toString())
        val pageable = getPageableOrAllPages(pageCriteria)
        if (deallocatedApplicationIds.isEmpty()) {
          Page.empty<Cas2ApplicationSummary>(pageable)
        } else {
          applicationSummaryRepository.findAllByServiceOriginAndIdIn(
            Cas2ServiceOrigin.HDC.toString(),
            deallocatedApplicationIds,
            pageable,
          )
        }
      }
    }

    val metadata = getMetadata(response, pageCriteria)
    return Pair(response.content, metadata)
  }

  fun getSubmittedApplicationsByCrn(crn: String): List<Cas2ApplicationEntity> = applicationRepository.findAllByCrnAndSubmittedAtIsNotNullAndAssessmentIdIsNotNull(crn)

  fun findMostRecentApplication(nomsNumber: String): Cas2ApplicationEntity? = applicationRepository.findFirstByNomsNumberAndServiceOriginAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(nomsNumber, Cas2ServiceOrigin.HDC)

  fun findApplicationToAssign(nomsNumber: String): Cas2ApplicationEntity? = findMostRecentApplication(nomsNumber)?.takeIf { !it.isMostRecentStatusUpdateANonAssignableStatus() }

  fun getAllSubmittedApplicationsForAssessor(pageCriteria: PageCriteria<String>): Pair<List<Cas2ApplicationSummary>, PaginationMetadata?> {
    val pageable = getPageableOrAllPages(pageCriteria)

    val response = applicationSummaryRepository.findSubmittedApplications(Cas2ServiceOrigin.HDC.toString(), pageable)

    val metadata = getMetadata(response, pageCriteria)

    return Pair(response.content, metadata)
  }

  fun getSubmittedApplicationForAssessor(applicationId: UUID): CasResult<Cas2ApplicationEntity> {
    val applicationEntity = applicationRepository.findByIdAndServiceOriginAndSubmittedAtIsNotNull(applicationId, Cas2ServiceOrigin.HDC)
      ?: return CasResult.NotFound("Application", applicationId.toString())

    return CasResult.Success(applicationEntity)
  }

  fun getApplicationForUser(applicationId: UUID, user: Cas2UserEntity): CasResult<Cas2ApplicationEntity> {
    val applicationEntity = applicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.HDC)

    if (applicationEntity == null || applicationEntity.abandonedAt != null) {
      return CasResult.NotFound("Application", applicationId.toString())
    }

    val canAccess = userAccessService.userCanViewApplication(user, applicationEntity)

    return if (canAccess) {
      CasResult.Success(
        applicationEntity,
      )
    } else {
      CasResult.Unauthorised()
    }
  }

  fun createApplication(
    personInfoResult: PersonInfoResult.Success.Full,
    user: Cas2UserEntity,
  ): CasResult<Cas2ApplicationEntity> {
    val createdApplication = applicationRepository.save(
      Cas2ApplicationEntity(
        id = UUID.randomUUID(),
        crn = personInfoResult.crn,
        createdByUser = user,
        data = null,
        document = null,
        createdAt = OffsetDateTime.now(),
        submittedAt = null,
        nomsNumber = personInfoResult.offenderDetailSummary.otherIds.nomsNumber!!,
        telephoneNumber = null,
        applicationOrigin = ApplicationOrigin.homeDetentionCurfew,
        serviceOrigin = Cas2ServiceOrigin.HDC,
        cohort = Cas2Cohort.HDC,
      ),
    )
    caseService.ensureCaseExists(personInfoResult.crn)

    return CasResult.Success(createdApplication)
  }

  @SuppressWarnings("ReturnCount")
  fun updateApplication(applicationId: UUID, data: String?, user: Cas2UserEntity): CasResult<Cas2ApplicationEntity> {
    val application = applicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.HDC)
      ?: return CasResult.NotFound("Application", applicationId.toString())

    if (!application.isCreatedBy(user)) {
      return CasResult.Unauthorised()
    }

    if (application.submittedAt != null) {
      return CasResult.GeneralValidationError("This application has already been submitted")
    }

    if (application.abandonedAt != null) {
      return CasResult.GeneralValidationError("This application has been abandoned")
    }

    application.apply {
      this.data = removeXssCharacters(data)
    }

    val savedApplication = applicationRepository.save(application)

    return CasResult.Success(savedApplication)
  }

  @SuppressWarnings("ReturnCount")
  fun abandonApplication(applicationId: UUID, user: Cas2UserEntity): CasResult<Cas2ApplicationEntity> {
    val application = applicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.HDC)
      ?: return CasResult.NotFound("Application", applicationId.toString())

    if (!application.isCreatedBy(user)) {
      return CasResult.Unauthorised()
    }

    if (application.submittedAt != null) {
      return CasResult.ConflictError(applicationId, "This application has already been submitted")
    }

    if (application.abandonedAt != null) {
      return CasResult.Success(application)
    }

    application.apply {
      this.abandonedAt = OffsetDateTime.now()
      this.data = null
    }

    val savedApplication = applicationRepository.save(application)

    return CasResult.Success(savedApplication)
  }

  @SuppressWarnings("ReturnCount")
  @Transactional
  fun submitApplication(
    submitApplication: Cas2HdcSubmitApplication,
    user: Cas2UserEntity,
  ): CasResult<Cas2ApplicationEntity> {
    val applicationId = submitApplication.applicationId

    lockableApplicationRepository.acquirePessimisticLock(applicationId)

    var application = applicationRepository.findByIdAndServiceOrigin(applicationId, Cas2ServiceOrigin.HDC)
      ?: return CasResult.NotFound("Application", applicationId.toString())

    val serializedTranslatedDocument = jsonMapper.writeValueAsString(submitApplication.translatedDocument)

    if (!application.isCreatedBy(user)) {
      return CasResult.Unauthorised()
    }

    if (application.abandonedAt != null) {
      return CasResult.GeneralValidationError("This application has already been abandoned")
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

    try {
      application.apply {
        val prisonCode = retrievePrisonCode(application)
        submittedAt = OffsetDateTime.now()
        document = serializedTranslatedDocument
        referringPrisonCode = prisonCode
        preferredAreas = submitApplication.preferredAreas
        hdcEligibilityDate = submitApplication.hdcEligibilityDate
        conditionalReleaseDate = submitApplication.conditionalReleaseDate
        telephoneNumber = submitApplication.telephoneNumber
        this.createApplicationAssignment(prisonCode = prisonCode, allocatedPomUser = user)
      }
    } catch (error: UpstreamApiException) {
      return CasResult.GeneralValidationError(error.message.toString())
    }

    application = applicationRepository.save(application)

    createCas2HdcApplicationSubmittedEvent(application)

    createAssessment(application)

    sendEmailApplicationSubmitted(user, application)

    return CasResult.Success(application)
  }

  fun createCas2HdcApplicationSubmittedEvent(application: Cas2ApplicationEntity) {
    val domainEventId = UUID.randomUUID()
    val eventOccurredAt = application.submittedAt ?: OffsetDateTime.now()

    domainEventService.saveApplicationSubmittedDomainEvent(
      DomainEvent(
        id = domainEventId,
        applicationId = application.id,
        crn = application.crn,
        nomsNumber = application.nomsNumber,
        occurredAt = eventOccurredAt.toInstant(),
        data = Cas2ApplicationSubmittedEvent(
          id = domainEventId,
          timestamp = eventOccurredAt.toInstant(),
          eventType = EventType.applicationSubmitted,
          eventDetails = Cas2ApplicationSubmittedEventDetails(
            applicationId = application.id,
            applicationUrl = applicationUrlTemplate
              .replace("#id", application.id.toString()),
            submittedAt = eventOccurredAt.toInstant(),
            personReference = PersonReference(
              noms = application.nomsNumber ?: "Unknown NOMS Number",
              crn = application.crn,
            ),
            referringPrisonCode = application.referringPrisonCode,
            preferredAreas = application.preferredAreas,
            hdcEligibilityDate = application.hdcEligibilityDate,
            conditionalReleaseDate = application.conditionalReleaseDate,
            submittedBy = Cas2ApplicationSubmittedEventDetailsSubmittedBy(
              staffMember = Cas2StaffMember(
                staffIdentifier = application.createdByUser.nomisStaffId!!,
                cas2StaffIdentifier = application.createdByUser.staffIdentifier(),
                name = application.createdByUser.name,
                username = application.createdByUser.username,
                usertype = application.getCreatedByUserType(),
              ),
            ),
            applicationOrigin = ApplicationOrigin.homeDetentionCurfew.toString(),
            cohort = application.cohort?.let {
              Cas2EventCohort(code = it.name, longDisplayName = it.longDisplayName)
            },
          ),
        ),
      ),
    )
  }

  fun createAssessment(application: Cas2ApplicationEntity) {
    assessmentService.createCas2HdcAssessment(application)
  }

  @SuppressWarnings("ThrowsCount")
  private fun retrievePrisonCode(application: Cas2ApplicationEntity): String {
    val inmateDetailResult = inmateDetailService.getInmateDetail(
      crn = application.crn,
      nomsNumber = application.nomsNumber.toString(),
    )
    val inmateDetail = when (inmateDetailResult) {
      is CasResult.Success -> inmateDetailResult.value
      is CasResult.NotFound -> throw UpstreamApiException("Inmate Detail not found")
      is CasResult.Unauthorised -> throw UpstreamApiException("Inmate Detail unauthorised")
      is CasResult.Error -> throw UpstreamApiException("Inmate Detail could not be retrieved")
    }

    return inmateDetail?.assignedLivingUnit?.agencyId ?: throw UpstreamApiException("No prison code available")
  }

  private fun sendEmailApplicationSubmitted(user: Cas2UserEntity, application: Cas2ApplicationEntity) {
    emailNotificationService.sendEmail(
      recipientEmailAddress = notifyConfig.emailAddresses.cas2Assessors,
      templateId = Cas2NotifyTemplates.CAS2_APPLICATION_SUBMITTED,
      personalisation = mapOf(
        "name" to user.name,
        "email" to user.email,
        "prisonNumber" to application.nomsNumber,
        "telephoneNumber" to application.telephoneNumber,
        "applicationUrl" to submittedApplicationUrlTemplate.replace("#applicationId", application.id.toString()),
      ),
      replyToEmailId = notifyConfig.emailAddresses.cas2ReplyToId,
    )
  }

  private fun removeXssCharacters(data: String?): String? {
    if (data != null) {
      val xssCharacters = setOf('<', '＜', '〈', '〈', '>', '＞', '〉', '〉')
      var sanitisedData = data
      xssCharacters.forEach { character ->
        sanitisedData = sanitisedData?.replace(character.toString(), "")
      }
      return sanitisedData
    }
    return null
  }
}
