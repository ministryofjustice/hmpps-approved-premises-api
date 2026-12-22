package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.ApplicationTimelineNoteEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.ApplicationTimelineNoteRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import java.time.OffsetDateTime
import java.util.UUID

@Service
class Cas1ApplicationTimelineNoteService(
  private val applicationTimelineNoteRepository: ApplicationTimelineNoteRepository,
) {

  fun getApplicationTimelineNotesByApplicationId(applicationId: UUID): List<ApplicationTimelineNoteEntity> = applicationTimelineNoteRepository.findApplicationTimelineNoteEntitiesByApplicationIdAndDeletedAtIsNull(
    applicationId,
  )

  fun saveApplicationTimelineNote(
    applicationId: UUID,
    note: String,
    user: UserEntity?,
    cas1SpaceBookingId: UUID? = null,
  ): ApplicationTimelineNoteEntity = applicationTimelineNoteRepository.save(
    ApplicationTimelineNoteEntity(
      id = UUID.randomUUID(),
      applicationId = applicationId,
      createdBy = user,
      createdAt = OffsetDateTime.now(),
      body = note,
      cas1SpaceBookingId = cas1SpaceBookingId,
      deletedAt = null,
    ),
  )
}
