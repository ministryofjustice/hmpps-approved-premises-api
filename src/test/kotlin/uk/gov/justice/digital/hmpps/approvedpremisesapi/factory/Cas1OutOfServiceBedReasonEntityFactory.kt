package uk.gov.justice.digital.hmpps.approvedpremisesapi.factory

import io.github.bluegroundltd.kfactory.Factory
import io.github.bluegroundltd.kfactory.Yielded
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1OutOfServiceBedReasonEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1OutOfServiceBedReasonEntityReferenceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringMultiCaseWithNumbers
import java.time.OffsetDateTime
import java.util.UUID

class Cas1OutOfServiceBedReasonEntityFactory : Factory<Cas1OutOfServiceBedReasonEntity> {
  private var id: Yielded<UUID> = { UUID.randomUUID() }
  private var createdAt: Yielded<OffsetDateTime> = { OffsetDateTime.now() }
  private var name: Yielded<String> = { randomStringMultiCaseWithNumbers(6) }
  private var isActive: Yielded<Boolean> = { true }
  private var referenceType = { Cas1OutOfServiceBedReasonEntityReferenceType.WORK_ORDER }

  fun withId(id: UUID) = apply {
    this.id = { id }
  }

  fun withCreatedAt(createdAt: OffsetDateTime) = apply {
    this.createdAt = { createdAt }
  }

  fun withName(name: String) = apply {
    this.name = { name }
  }

  fun withIsActive(isActive: Boolean) = apply {
    this.isActive = { isActive }
  }

  fun withReferenceType(referenceType: Cas1OutOfServiceBedReasonEntityReferenceType) = apply {
    this.referenceType = { referenceType }
  }

  override fun produce(): Cas1OutOfServiceBedReasonEntity = Cas1OutOfServiceBedReasonEntity(
    id = this.id(),
    createdAt = this.createdAt(),
    name = this.name(),
    isActive = this.isActive(),
    referenceType = this.referenceType(),
  )
}
