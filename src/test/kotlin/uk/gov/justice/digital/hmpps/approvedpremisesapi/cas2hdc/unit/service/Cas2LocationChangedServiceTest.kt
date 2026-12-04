package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.unit.service

import io.mockk.every
import io.mockk.impl.annotations.InjectMockKs
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2ApplicationEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.factory.Cas2UserEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2ApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.service.Cas2HdcApplicationService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.service.Cas2HdcEmailService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.service.Cas2HdcLocationChangedService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.PrisonerSearchClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.InvalidDomainEventException
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PrisonerFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.domainevent.AdditionalInformation
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.domainevent.HmppsDomainEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.domainevent.PersonIdentifier
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.domainevent.PersonReference
import java.time.Instant
import java.time.ZoneId

@ExtendWith(MockKExtension::class)
class Cas2LocationChangedServiceTest {

  @MockK
  lateinit var applicationRepository: Cas2ApplicationRepository

  @MockK
  lateinit var applicationService: Cas2HdcApplicationService

  @MockK
  lateinit var prisonerSearchClient: PrisonerSearchClient

  @MockK
  lateinit var cas2HdcEmailService: Cas2HdcEmailService

  @InjectMockKs
  lateinit var locationChangedService: Cas2HdcLocationChangedService

  private val prisonCode = "A1234AB"
  private val prisoner = PrisonerFactory().withPrisonId(prisonCode).withPrisonName("LONDON").produce()
  private val eventType = "prisoner-offender-search.prisoner.updated"
  private val nomsNumber = "NOMSABC"
  private val detailUrl = "some/url"

  private val user = Cas2UserEntityFactory().produce()

  private val occurredAt = Instant.now().atZone(ZoneId.systemDefault())

  private val locationEvent = HmppsDomainEvent(
    eventType = eventType,
    version = 1,
    detailUrl = detailUrl,
    occurredAt = occurredAt,
    description = "anything",
    additionalInformation = AdditionalInformation(mutableMapOf("categoriesChanged" to listOf("LOCATION"))),
    personReference = PersonReference(listOf(PersonIdentifier("NOMS", nomsNumber))),
  )

  @Test
  fun `handle Location Changed Event and save assignment`() {
    val application = Cas2ApplicationEntityFactory().withNomsNumber(nomsNumber).withCreatedByUser(user).produce()

    application.createApplicationAssignment(prisonCode = "OLDID", allocatedPomUser = user)

    every { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) } returns ClientResult.Success(HttpStatus.OK, prisoner)
    every { applicationService.findApplicationToAssign(eq(nomsNumber)) } returns application
    every { applicationRepository.save(any()) } returns application
    every { cas2HdcEmailService.sendLocationChangedEmails(any(), any(), any()) } returns Unit

    locationChangedService.process(locationEvent)

    verify(exactly = 1) { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) }
    verify(exactly = 1) { applicationService.findApplicationToAssign(eq(nomsNumber)) }
    verify(exactly = 1) { applicationRepository.save(any()) }
    verify(exactly = 1) { cas2HdcEmailService.sendLocationChangedEmails(any(), any(), user.id) }
  }

  @Test
  fun `handle Location Changed Event and no further action as prison location not changed`() {
    val application = Cas2ApplicationEntityFactory().withReferringPrisonCode(prisonCode).withNomsNumber(nomsNumber).withCreatedByUser(user).produce()
    application.createApplicationAssignment(prisonCode = prisonCode, allocatedPomUser = user)

    every { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) } returns ClientResult.Success(HttpStatus.OK, prisoner)
    every { applicationService.findApplicationToAssign(eq(nomsNumber)) } returns application

    locationChangedService.process(locationEvent)

    verify(exactly = 1) { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) }
    verify(exactly = 1) { applicationService.findApplicationToAssign(eq(nomsNumber)) }
    verify(exactly = 0) { applicationRepository.save(any()) }
  }

  @ParameterizedTest
  @ValueSource(strings = ["OUT", "TRN"])
  fun `no action taken when updated prison code is $`(ignorableCode: String) {
    val application = Cas2ApplicationEntityFactory().withReferringPrisonCode(prisonCode).withNomsNumber(nomsNumber).withCreatedByUser(user).produce()
    application.createApplicationAssignment(prisonCode = prisonCode, allocatedPomUser = user)

    val releasedPrisoner = PrisonerFactory().withPrisonId(ignorableCode).produce()

    every { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) } returns ClientResult.Success(HttpStatus.OK, releasedPrisoner)
    every { applicationService.findApplicationToAssign(any()) } returns application

    locationChangedService.process(locationEvent)

    verify(exactly = 1) { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) }
    verify(exactly = 1) { applicationService.findApplicationToAssign(any()) }
    verify(exactly = 0) { applicationRepository.save(any()) }
  }

  @Test
  fun `handle Location Changed Event and throw error when prisoner not found from event detailUrl`() {
    val application = Cas2ApplicationEntityFactory().withNomsNumber(nomsNumber).withCreatedByUser(user).produce()

    every { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) } returns ClientResult.Failure.StatusCode(
      HttpMethod.GET,
      "/",
      HttpStatus.NOT_FOUND,
      body = null,
    )

    every { applicationService.findApplicationToAssign(eq(nomsNumber)) } returns application

    assertThrows<RuntimeException> { locationChangedService.process(locationEvent) }
  }

  @Test
  fun `handle Location Changed Event and throw error when prisoner has no prison id`() {
    val application = Cas2ApplicationEntityFactory().withNomsNumber(nomsNumber).withCreatedByUser(user).produce()
    val prisonerWithoutPrison = PrisonerFactory().withPrisonId(null).produce()

    every { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) } returns ClientResult.Success(HttpStatus.OK, prisonerWithoutPrison)
    every { applicationService.findApplicationToAssign(eq(nomsNumber)) } returns application

    assertThatThrownBy { locationChangedService.process(locationEvent) }
      .isInstanceOf(IllegalArgumentException::class.java)
      .hasMessage("No prison id returned from prisoner search for $nomsNumber")
    verify(exactly = 0) { applicationRepository.save(any()) }
  }

  @Test
  fun `handle Location Changed Event and throw error when there is no detailUrl in the event`() {
    val eventWithNoDetailUrl = locationEvent.copy(detailUrl = null)

    assertThrows<InvalidDomainEventException> { locationChangedService.process(eventWithNoDetailUrl) }
  }

  @Test
  fun `handle Location Changed Event and throw error when there is no nomsNumber in the event`() {
    val eventWithNoNomsNumber = locationEvent.copy(personReference = PersonReference())
    assertThrows<InvalidDomainEventException> { locationChangedService.process(eventWithNoNomsNumber) }
  }

  @Test
  fun `handle Location Changed Event and do nothing if there is no application associated with the event`() {
    every { prisonerSearchClient.getPrisonerByDetailUrl(detailUrl) } returns ClientResult.Success(HttpStatus.OK, prisoner)
    every { applicationService.findApplicationToAssign(eq(nomsNumber)) } returns null

    locationChangedService.process(locationEvent)

    verify(exactly = 0) { prisonerSearchClient.getPrisonerByDetailUrl(any()) }
    verify(exactly = 1) { applicationService.findApplicationToAssign(eq(nomsNumber)) }
  }
}
