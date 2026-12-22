package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.migration

import com.fasterxml.jackson.databind.json.JsonMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.events.CAS3PersonDepartedEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.generated.events.EventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.migration.MigrationJob
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.migration.MigrationLogger

@Component
class Cas3UpdateDomainEventTypeForPersonDepartureUpdatedJob(
  private val domainEventRepository: DomainEventRepository,
  private val jsonMapper: JsonMapper,
  private val migrationLogger: MigrationLogger,
) : MigrationJob() {
  override val shouldRunInTransaction = true

  @SuppressWarnings("MagicNumber", "TooGenericExceptionCaught", "NestedBlockDepth")
  override fun process(pageSize: Int) {
    val domainEvents = domainEventRepository.findByType(DomainEventType.CAS3_PERSON_DEPARTURE_UPDATED)
    domainEvents.forEach {
      migrationLogger.info("Updating person departure updated domain event. Event id ${it.id}")
      try {
        val domainEvent = domainEventRepository.findById(it.id)
        val domainEventData = domainEvent.get().data
        if (!domainEventData.contains("accommodation.cas3.person.departed.updated")) {
          val departureEvent = jsonMapper.readValue<CAS3PersonDepartedEvent>(domainEventData)
          if (departureEvent.eventType == EventType.personDeparted) {
            val updatedDepartureEvent = departureEvent.copy(
              eventType = EventType.personDepartureUpdated,
            )
            domainEventRepository.updateData(it.id, jsonMapper.writeValueAsString(updatedDepartureEvent))
          }
        }
      } catch (exception: Exception) {
        migrationLogger.error("Unable to update person departure updated domain event ${it.id}", exception)
      }
    }
  }
}
