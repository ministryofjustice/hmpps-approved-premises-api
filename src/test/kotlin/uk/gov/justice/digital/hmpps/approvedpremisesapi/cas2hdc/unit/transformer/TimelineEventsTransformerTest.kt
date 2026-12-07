package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.unit.transformer

import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.TimelineEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2TimelineEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2ApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2AssessmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2StatusUpdateEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationAssignmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationNoteEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2StatusUpdateDetailEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.transformer.Cas2HdcTimelineEventsTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.service.PrisonNameService
import java.time.OffsetDateTime
import java.util.UUID

class TimelineEventsTransformerTest {

  private val user = Cas2UserEntityFactory().produce()

  private val cas2ApplicationFactory = Cas2ApplicationEntityFactory().withCreatedByUser(user)

  private val submittedCas2ApplicationFactory = Cas2ApplicationEntityFactory()
    .withCreatedByUser(user)
    .withSubmittedAt(OffsetDateTime.now())

  private val mockPrisonNameService = mockk<PrisonNameService>()

  private val timelineEventTransformer = Cas2HdcTimelineEventsTransformer(mockPrisonNameService)

  @Nested
  inner class WhenThereAreTimelineEvents {
    @Test
    fun `transforms the timeline events from a submitted application`() {
      val statusCreatedAt = OffsetDateTime.now().minusDays(2)
      val statusUpdateEntity = Cas2StatusUpdateEntityFactory()
        .withCreatedAt(statusCreatedAt)
        .withLabel("status update")
        .withApplication(submittedCas2ApplicationFactory.produce())
        .withAssessor(
          Cas2UserEntityFactory().withUserType(Cas2UserType.EXTERNAL).withName("Anne Assessor")
            .produce(),
        ).produce()

      val statusWithDetailCreatedAt = OffsetDateTime.now().minusDays(1)
      val statusUpdateWithDetailsEntity = Cas2StatusUpdateEntityFactory()
        .withStatusUpdateDetails(
          mutableListOf(
            Cas2StatusUpdateDetailEntity(
              id = UUID.randomUUID(),
              statusDetailId = UUID.fromString("fc38f750-e9d2-4270-b542-d38286b9855c"),
              label = "first detail",
              statusUpdate = Cas2StatusUpdateEntityFactory()
                .withAssessor(Cas2UserEntityFactory().withUserType(Cas2UserType.EXTERNAL).produce())
                .withApplication(submittedCas2ApplicationFactory.produce()).produce(),
            ),
            Cas2StatusUpdateDetailEntity(
              id = UUID.randomUUID(),
              statusDetailId = UUID.fromString("fc38f750-e9d2-4270-b542-d38286b9855c"),
              label = "second detail",
              statusUpdate = Cas2StatusUpdateEntityFactory()
                .withAssessor(Cas2UserEntityFactory().withUserType(Cas2UserType.EXTERNAL).produce())
                .withApplication(submittedCas2ApplicationFactory.produce())
                .produce(),
            ),
          ),
        )
        .withCreatedAt(statusWithDetailCreatedAt)
        .withLabel("status update with details")
        .withApplication(submittedCas2ApplicationFactory.produce())
        .withAssessor(
          Cas2UserEntityFactory().withUserType(Cas2UserType.EXTERNAL).withName("Anne Other Assessor")
            .produce(),
        )
        .produce()

      val nomisUser = Cas2UserEntityFactory().withName("Some Nomis User").produce()

      val noteCreatedAt = OffsetDateTime.now().minusDays(3)
      val note = Cas2ApplicationNoteEntity(
        id = UUID.randomUUID(),
        createdAt = noteCreatedAt,
        createdByUser = nomisUser,
        application = submittedCas2ApplicationFactory.produce(),
        body = "a comment",
        assessment = Cas2AssessmentEntityFactory().produce(),
      )

      val pomUser = Cas2UserEntityFactory().withName("Pom User").produce()
      val application = submittedCas2ApplicationFactory.produce()

      val firstApplicationAssignment = Cas2ApplicationAssignmentEntity(
        id = UUID.randomUUID(),
        createdAt = OffsetDateTime.now().minusDays(70),
        prisonCode = "FEI",
        allocatedPomUser = nomisUser,
        application = application,
      )

      val newPomAssignedApplicationAssignment = Cas2ApplicationAssignmentEntity(
        id = UUID.randomUUID(),
        createdAt = OffsetDateTime.now().minusDays(55),
        prisonCode = "FEI",
        allocatedPomUser = pomUser,
        application = application,
      )

      val prisonTransferApplicationAssignment = Cas2ApplicationAssignmentEntity(
        id = UUID.randomUUID(),
        createdAt = OffsetDateTime.now().minusDays(13),
        prisonCode = "MDI",
        allocatedPomUser = null,
        application = application,
      )

      val applicationAssignments = mutableListOf(
        firstApplicationAssignment,
        newPomAssignedApplicationAssignment,
        prisonTransferApplicationAssignment,
      )

      val submittedAt = OffsetDateTime.now().minusDays(4)

      val jpaEntity = submittedCas2ApplicationFactory
        .withSubmittedAt(submittedAt)
        .withCreatedByUser(nomisUser)
        .withStatusUpdates(mutableListOf(statusUpdateEntity, statusUpdateWithDetailsEntity))
        .withNotes(mutableListOf(note))
        .withApplicationAssignments(applicationAssignments)
        .produce()

      every { mockPrisonNameService.getPrisonName("MDI") } returns "Moorland (HMP & YOI)"
      every { mockPrisonNameService.getPrisonName("FEI") } returns "Fosse Way (HMP)"

      val transformation = timelineEventTransformer.transformApplicationToTimelineEvents(jpaEntity)

      Assertions.assertThat(transformation).isEqualTo(
        listOf(
          Cas2TimelineEvent(
            type = TimelineEventType.cas2StatusUpdate,
            occurredAt = statusWithDetailCreatedAt.toInstant(),
            label = statusUpdateWithDetailsEntity.label,
            createdByName = statusUpdateWithDetailsEntity.assessor.name,
            body = "first detail, second detail",
          ),
          Cas2TimelineEvent(
            type = TimelineEventType.cas2StatusUpdate,
            occurredAt = statusCreatedAt.toInstant(),
            label = statusUpdateEntity.label,
            createdByName = statusUpdateEntity.assessor.name,
            body = null,
          ),
          Cas2TimelineEvent(
            type = TimelineEventType.cas2Note,
            occurredAt = noteCreatedAt.toInstant(),
            label = "Note",
            createdByName = note.createdByUser.name,
            body = "a comment",
          ),
          Cas2TimelineEvent(
            type = TimelineEventType.cas2ApplicationSubmitted,
            occurredAt = submittedAt.toInstant(),
            label = "Application submitted",
            createdByName = "Some Nomis User",
          ),
          Cas2TimelineEvent(
            type = TimelineEventType.cas2PrisonTransfer,
            occurredAt = prisonTransferApplicationAssignment.createdAt.toInstant(),
            label = "Prison transfer from Fosse Way (HMP) to Moorland (HMP & YOI)",
            createdByName = null,
          ),
          Cas2TimelineEvent(
            type = TimelineEventType.cas2NewPomAssigned,
            occurredAt = newPomAssignedApplicationAssignment.createdAt.toInstant(),
            label = "New Prison offender manager Pom User allocated",
            createdByName = null,
          ),
        ),
      )
    }

    @Test
    fun `falls back to prison code when prison name lookup returns null`() {
      val nomisUser = Cas2UserEntityFactory().withName("Some Nomis User").produce()
      val application = submittedCas2ApplicationFactory.produce()

      val firstAssignment = Cas2ApplicationAssignmentEntity(
        id = UUID.randomUUID(),
        createdAt = OffsetDateTime.now().minusDays(10),
        prisonCode = "UNKNOWN1",
        allocatedPomUser = nomisUser,
        application = application,
      )

      val transferAssignment = Cas2ApplicationAssignmentEntity(
        id = UUID.randomUUID(),
        createdAt = OffsetDateTime.now().minusDays(5),
        prisonCode = "UNKNOWN2",
        allocatedPomUser = null,
        application = application,
      )

      val jpaEntity = submittedCas2ApplicationFactory
        .withSubmittedAt(OffsetDateTime.now().minusDays(1))
        .withCreatedByUser(nomisUser)
        .withApplicationAssignments(mutableListOf(firstAssignment, transferAssignment))
        .produce()

      every { mockPrisonNameService.getPrisonName("UNKNOWN1") } returns null
      every { mockPrisonNameService.getPrisonName("UNKNOWN2") } returns null

      val transformation = timelineEventTransformer.transformApplicationToTimelineEvents(jpaEntity)

      val transferEvent = transformation.firstOrNull { it.type == TimelineEventType.cas2PrisonTransfer }
      Assertions.assertThat(transferEvent).isNotNull
      Assertions.assertThat(transferEvent?.label).isEqualTo("Prison transfer from UNKNOWN1 to UNKNOWN2")
    }
  }

  @Nested
  inner class WhenThereAreNoTimelineEvents {
    @Test
    fun `returns an empty list on an in progress application`() {
      val jpaEntity = cas2ApplicationFactory
        .produce()

      val transformation = timelineEventTransformer.transformApplicationToTimelineEvents(jpaEntity)

      Assertions.assertThat(transformation).isEqualTo(
        emptyList<Cas2TimelineEvent>(),
      )
    }
  }
}
