package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory

import io.github.bluegroundltd.kfactory.Factory
import io.github.bluegroundltd.kfactory.Yielded
import io.mockk.mockk
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationAssignmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationNoteEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2AssessmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2Cohort
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2StatusUpdateEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomDateTimeBefore
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomInt
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomNumberChars
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringMultiCaseWithNumbers
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringUpperCase
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

class Cas2ApplicationEntityFactory : Factory<Cas2ApplicationEntity> {
  private var id: Yielded<UUID> = { UUID.randomUUID() }
  private var crn: Yielded<String> = { randomStringMultiCaseWithNumbers(8) }
  private var createdByUser: Yielded<Cas2UserEntity>? = null
  private var data: Yielded<String?> = { "{}" }
  private var document: Yielded<String?> = { "{}" }
  private var createdAt: Yielded<OffsetDateTime> = { OffsetDateTime.now().randomDateTimeBefore(30) }
  private var submittedAt: Yielded<OffsetDateTime?> = { null }
  private var abandonedAt: Yielded<OffsetDateTime?> = { null }
  private var statusUpdates: Yielded<MutableList<Cas2StatusUpdateEntity>> = { mutableListOf() }
  private var eventNumber: Yielded<String> = { randomInt(1, 9).toString() }
  private var nomsNumber: Yielded<String?> = { randomStringUpperCase(6) }
  private var telephoneNumber: Yielded<String?> = { randomNumberChars(12) }
  private var notes: Yielded<MutableList<Cas2ApplicationNoteEntity>> = { mutableListOf() }
  private var assessment: Yielded<Cas2AssessmentEntity?> = { null }
  private var applicationAssignments: Yielded<MutableList<Cas2ApplicationAssignmentEntity>> = { mutableListOf() }
  private var referringPrisonCode: Yielded<String?> = { null }
  private var preferredAreas: Yielded<String?> = { null }
  private var hdcEligibilityDate: Yielded<LocalDate?> = { null }
  private var conditionalReleaseDate: Yielded<LocalDate?> = { null }
  private var accommodationStartDate: Yielded<LocalDate?> = { null }
  private var applicationOrigin: Yielded<ApplicationOrigin> = { ApplicationOrigin.homeDetentionCurfew }
  private var serviceOrigin: Yielded<Cas2ServiceOrigin> = { Cas2ServiceOrigin.HDC }
  private var bailHearingDate: Yielded<LocalDate?> = { null }
  private var cohort: Yielded<Cas2Cohort?> = { null }
  private var referredBy: Yielded<String?> = { null }
  private var referralContext: Yielded<String?> = { null }
  private var eligibilityOverrideReason: Yielded<String?> = { null }
  private var eligibilityOverrideSupportingInformation: Yielded<String?> = { null }
  private var eligibilityOverrideApprovingManagerName: Yielded<String?> = { null }

  fun withId(id: UUID) = apply {
    this.id = { id }
  }

  fun withCrn(crn: String) = apply {
    this.crn = { crn }
  }

  fun withNomsNumber(nomsNumber: String?) = apply {
    this.nomsNumber = { nomsNumber }
  }

  fun withCreatedByUser(createdByUser: Cas2UserEntity) = apply {
    this.createdByUser = { createdByUser }
  }

  fun withYieldedCreatedByUser(createdByUser: Yielded<Cas2UserEntity>) = apply {
    this.createdByUser = createdByUser
  }

  fun withData(data: String?) = apply {
    this.data = { data }
  }

  fun withDocument(document: String?) = apply {
    this.document = { document }
  }

  fun withCreatedAt(createdAt: OffsetDateTime) = apply {
    this.createdAt = { createdAt }
  }

  fun withSubmittedAt(submittedAt: OffsetDateTime?) = apply {
    this.submittedAt = { submittedAt }
  }

  fun withAbandonedAt(abandonedAt: OffsetDateTime?) = apply {
    this.abandonedAt = { abandonedAt }
  }

  fun withStatusUpdates(statusUpdates: MutableList<Cas2StatusUpdateEntity>) = apply {
    this.statusUpdates = { statusUpdates }
  }

  fun withNotes(notes: MutableList<Cas2ApplicationNoteEntity>) = apply {
    this.notes = { notes }
  }

  fun withEventNumber(eventNumber: String) = apply {
    this.eventNumber = { eventNumber }
  }

  fun withAssessment(assessmentEntity: Cas2AssessmentEntity) = apply {
    this.assessment = { assessmentEntity }
  }

  fun withApplicationAssignments(applicationAssignments: MutableList<Cas2ApplicationAssignmentEntity>) = apply {
    this.applicationAssignments = { applicationAssignments }
  }

  fun withApplicationAssignments(
    prisonCode: String = "PRI",
    user: Cas2UserEntity = Cas2UserEntityFactory().produce(),
  ) = apply {
    this.applicationAssignments = {
      mutableListOf(
        Cas2ApplicationAssignmentEntity(
          id = UUID.randomUUID(),
          application = mockk(),
          prisonCode = prisonCode,
          allocatedPomUser = user,
          createdAt = OffsetDateTime.now(),
        ),
      )
    }
  }

  fun withReferringPrisonCode(referringPrisonCode: String?) = apply {
    this.referringPrisonCode = { referringPrisonCode }
  }

  fun withPreferredAreas(preferredAreas: String) = apply {
    this.preferredAreas = { preferredAreas }
  }

  fun withTelephoneNumber(telephoneNumber: String) = apply {
    this.telephoneNumber = { telephoneNumber }
  }

  fun withHdcEligibilityDate(hdcEligibilityDate: LocalDate) = apply {
    this.hdcEligibilityDate = { hdcEligibilityDate }
  }

  fun withConditionalReleaseDate(conditionalReleaseDate: LocalDate?) = apply {
    this.conditionalReleaseDate = { conditionalReleaseDate }
  }

  fun withAccommodationStartDate(accommodationStartDate: LocalDate?) = apply {
    this.accommodationStartDate = { accommodationStartDate }
  }

  fun withApplicationOrigin(applicationOrigin: ApplicationOrigin) = apply {
    this.applicationOrigin = { applicationOrigin }
  }

  fun withServiceOrigin(serviceOrigin: Cas2ServiceOrigin) = apply {
    this.serviceOrigin = { serviceOrigin }
  }

  fun withBailHearingDate(bailHearingDate: LocalDate) = apply {
    this.bailHearingDate = { bailHearingDate }
  }

  fun withCohort(cohort: Cas2Cohort?) = apply {
    this.cohort = { cohort }
  }

  fun withReferredBy(referredBy: String?) = apply {
    this.referredBy = { referredBy }
  }

  fun withEligibilityOverrideReason(eligibilityOverrideReason: String?) = apply {
    this.eligibilityOverrideReason = { eligibilityOverrideReason }
  }

  fun withEligibilityOverrideSupportingInformation(eligibilityOverrideSupportingInformation: String?) = apply {
    this.eligibilityOverrideSupportingInformation = { eligibilityOverrideSupportingInformation }
  }

  fun withEligibilityOverrideApprovingManagerName(eligibilityOverrideApprovingManagerName: String?) = apply {
    this.eligibilityOverrideApprovingManagerName = { eligibilityOverrideApprovingManagerName }
  }

  fun withReferralContext(referralContext: String?) = apply {
    this.referralContext = { referralContext }
  }

  @SuppressWarnings("TooGenericExceptionThrown")
  override fun produce(): Cas2ApplicationEntity {
    val application = Cas2ApplicationEntity(
      id = this.id(),
      crn = this.crn(),
      createdByUser = this.createdByUser?.invoke() ?: throw RuntimeException("Must provide a createdByUser"),
      data = this.data(),
      document = this.document(),
      createdAt = this.createdAt(),
      submittedAt = this.submittedAt(),
      abandonedAt = this.abandonedAt(),
      statusUpdates = this.statusUpdates(),
      nomsNumber = this.nomsNumber(),
      telephoneNumber = this.telephoneNumber(),
      notes = this.notes(),
      assessment = this.assessment(),
      applicationAssignments = this.applicationAssignments(),
      referringPrisonCode = this.referringPrisonCode(),
      hdcEligibilityDate = this.hdcEligibilityDate(),
      conditionalReleaseDate = this.conditionalReleaseDate(),
      preferredAreas = this.preferredAreas(),
      applicationOrigin = this.applicationOrigin(),
      bailHearingDate = this.bailHearingDate(),
      accommodationStartDate = this.accommodationStartDate(),
      serviceOrigin = this.serviceOrigin(),
      cohort = this.cohort(),
      referredBy = this.referredBy(),
      referralContext = this.referralContext(),
      eligibilityOverrideReason = this.eligibilityOverrideReason(),
      eligibilityOverrideSupportingInformation = this.eligibilityOverrideSupportingInformation(),
      eligibilityOverrideApprovingManagerName = this.eligibilityOverrideApprovingManagerName(),
    )
    return application
  }
}
