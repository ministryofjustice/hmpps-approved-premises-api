package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jobs.seed

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2ServiceOrigin
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity.Cas2UserType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.transformer.Cas2HdcApplicationsTransformer
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.random.Random

@Component
class Cas2HdcUsersSeedJob(
  private val cas2UserRepository: Cas2UserRepository,
  private val cas2HdcApplicationsTransformer: Cas2HdcApplicationsTransformer,
) : SeedJob<Cas2HdcUserSeedCsvRow> {
  override fun requiredHeaders() = setOf(
    "username",
    "email",
    "name",
    "userType",
    "nomisStaffId",
    "activeNomisCaseloadId",
    "deliusTeamCodes",
    "deliusStaffCode",
    "isEnabled",
    "isActive",
    "serviceOrigin",
    "nomisAccountType",
    "externalType",
  )

  private val log = LoggerFactory.getLogger(this::class.java)

  override fun seedFileType() = SeedFileType.cas2Users

  override fun deserializeRow(columns: Map<String, String>) = Cas2HdcUserSeedCsvRow(
    username = columns["username"]!!.trim().uppercase(),
    email = columns["email"]!!.trim(),
    name = columns["name"]!!.trim(),
    userType = userType(columns["userType"]!!.trim()),
    nomisStaffId = columns["nomisStaffId"]?.trim()?.takeIf { it.isNotEmpty() }?.toLongOrNull(),
    activeNomisCaseloadId = columns["activeNomisCaseloadId"]?.trim()?.takeIf { it.isNotEmpty() },
    deliusTeamCodes = columns["deliusTeamCodes"]?.trim()?.takeIf { it.isNotEmpty() }?.split("|"),
    deliusStaffCode = columns["deliusStaffCode"]?.trim()?.takeIf { it.isNotEmpty() },
    isEnabled = columns["isEnabled"]!!.trim().uppercase() == "TRUE",
    isActive = columns["isActive"]!!.trim().uppercase() == "TRUE",
    serviceOrigin = cas2HdcApplicationsTransformer.serviceOriginFromText(columns["serviceOrigin"]!!.trim()),
    nomisAccountType = columns["nomisAccountType"]!!.trim(),
    externalType = columns["externalType"]!!.trim(),
  )

  @SuppressWarnings("TooGenericExceptionThrown", "TooGenericExceptionCaught")
  override fun processRow(row: Cas2HdcUserSeedCsvRow) {
    log.info("Setting up ${row.username}")

    if (cas2UserRepository.findByUsernameAndServiceOrigin(row.username, row.serviceOrigin) !== null) {
      return log.info("Skipping ${row.username}: already seeded")
    }

    try {
      createCas2HdcUser(row)
    } catch (exception: Exception) {
      throw RuntimeException("Could not create user ${row.username}", exception)
    }
  }

  @SuppressWarnings("MagicNumber")
  private fun createCas2HdcUser(row: Cas2HdcUserSeedCsvRow) {
    cas2UserRepository.save(
      Cas2UserEntity(
        id = UUID.randomUUID(),
        username = row.username,
        email = row.email,
        name = row.name,
        userType = row.userType,
        nomisStaffId = row.nomisStaffId,
        activeNomisCaseloadId = row.activeNomisCaseloadId,
        deliusTeamCodes = row.deliusTeamCodes,
        deliusStaffCode = row.deliusStaffCode,
        isEnabled = row.isEnabled,
        isActive = row.isActive,
        createdAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(Random.nextLong(1, 365)),
        applications = mutableListOf(),
        serviceOrigin = row.serviceOrigin,
        externalType = row.externalType,
        nomisAccountType = row.nomisAccountType,
      ),
    )
  }

  private fun userType(type: String) = when (type) {
    Cas2UserType.NOMIS.toString() -> Cas2UserType.NOMIS
    Cas2UserType.DELIUS.toString() -> Cas2UserType.DELIUS
    else -> Cas2UserType.EXTERNAL
  }
}

data class Cas2HdcUserSeedCsvRow(
  val username: String,
  val email: String,
  val name: String,
  val userType: Cas2UserType,
  val nomisStaffId: Long?,
  val activeNomisCaseloadId: String?,
  val deliusTeamCodes: List<String>?,
  val deliusStaffCode: String?,
  val isEnabled: Boolean,
  val isActive: Boolean,
  val externalType: String,
  val nomisAccountType: String,
  val serviceOrigin: Cas2ServiceOrigin,
)
