package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.scheduled

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events.ApplicationExpired
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApplicationExpiryService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1DomainEventService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.SaveCas1DomainEventWithPayload
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.TriggerSourceType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.model.ApprovedPremisesApplicationStatus
import java.time.Instant
import java.util.UUID

@Service
class Cas1ExpireUnsubmittedApplicationsScheduledJob(
  private val domainEventService: Cas1DomainEventService,
  private val applicationExpiryService: Cas1ApplicationExpiryService,
  private val approvedPremisesApplicationRepository: ApprovedPremisesApplicationRepository,
  private val transactionTemplate: TransactionTemplate,
) {

  private val log = LoggerFactory.getLogger(this::class.java)

  @SuppressWarnings("MagicNumber", "TooGenericExceptionCaught")
  @Scheduled(cron = "0 0 3 * * ?")
  @SchedulerLock(name = "cas1_expire_unsubmitted_applications", lockAtMostFor = "5m", lockAtLeastFor = "1m")
  fun expireApplicationsOlderThanSixMonths() {
    val applicationIdsToExpire =
      approvedPremisesApplicationRepository.findIdsForUnsubmittedApplicationsOlderThanSixMonths()

    log.info("Found ${applicationIdsToExpire.size} unsubmitted applications older than six months to expire")

    val batchSize = 100
    applicationIdsToExpire.chunked(batchSize).forEach { batch ->
      log.info("Processing batch of ${batch.size} applications")

      transactionTemplate.executeWithoutResult {
        expireApplications(approvedPremisesApplicationRepository.findAllById(batch))
      }
    }
  }

  fun expireApplications(applications: List<ApprovedPremisesApplicationEntity>) {
    applications.forEach { application ->
      application.status = ApprovedPremisesApplicationStatus.EXPIRED
    }

    approvedPremisesApplicationRepository.saveAll(applications)

    applications.forEach { applicationExpiryService.applicationExpired(it) }

    log.info("Successfully updated batch of ${applications.size} applications with EXPIRED status")

    applications.forEach { application ->
      val previousStatus = ApprovedPremisesApplicationStatus.STARTED.name
      val applicationExpiredPayload = ApplicationExpired(
        application.id,
        previousStatus,
        application.status.name,
        statusBeforeExpiry = previousStatus,
        expiryReason = ApplicationExpired.ExpiryReason.unsubmittedApplicationExpired,
      )

      domainEventService.save(
        SaveCas1DomainEventWithPayload(
          id = UUID.randomUUID(),
          applicationId = application.id,
          crn = application.crn,
          nomsNumber = application.nomsNumber,
          occurredAt = Instant.now(),
          data = applicationExpiredPayload,
          triggerSource = TriggerSourceType.SYSTEM,
          schemaVersion = 2,
          type = DomainEventType.APPROVED_PREMISES_APPLICATION_EXPIRED,
          assessmentId = null,
          cas1SpaceBookingId = null,
          metadata = emptyMap(),
          emit = true,
        ),
      )
      log.info("Domain event raised for application ID: ${application.id}")
    }
  }
}
