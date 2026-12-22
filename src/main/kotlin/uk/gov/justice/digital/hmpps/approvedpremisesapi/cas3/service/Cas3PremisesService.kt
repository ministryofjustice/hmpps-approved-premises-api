package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.service

import com.fasterxml.jackson.databind.json.JsonMapper
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3PremisesCharacteristicEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3PremisesCharacteristicRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3PremisesEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3PremisesRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3PremisesSummaryResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.LocalAuthorityAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.LocalAuthorityAreaRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ProbationDeliveryUnitEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ProbationDeliveryUnitRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.CAS3PremisesArchiveEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.CAS3PremisesUnarchiveEvent
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3PremisesArchiveAction
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3PremisesStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.DomainEventType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ProbationRegionEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResultValidatedScope
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResultValidatedScope.Companion.NDELIUS_MAX_POSTCODE_LENGTH
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.validatedCasResult
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Service
class Cas3PremisesService(
  private val cas3PremisesRepository: Cas3PremisesRepository,
  private val cas3DomainEventService: Cas3DomainEventService,
  private val localAuthorityAreaRepository: LocalAuthorityAreaRepository,
  private val probationDeliveryUnitRepository: ProbationDeliveryUnitRepository,
  private val cas3PremisesCharacteristicRepository: Cas3PremisesCharacteristicRepository,
  private val cas3UserAccessService: Cas3UserAccessService,
  private val jsonMapper: JsonMapper,
) {

  companion object {
    const val MAX_LENGTH_BEDSPACE_REFERENCE: Long = 3
    const val MAX_DAYS_UNARCHIVE_PREMISES: Long = 14
    const val MAX_DAYS_ARCHIVE_PREMISES_IN_PAST: Long = 7
    const val MAX_MONTHS_ARCHIVE_PREMISES_IN_FUTURE: Long = 3
    const val MAX_DAYS_CREATE_BEDSPACE: Long = 7
    const val MAX_DAYS_UNARCHIVE_BEDSPACE: Long = 14
    const val MAX_DAYS_ARCHIVE_BEDSPACE_IN_PAST: Long = 7
    const val MAX_MONTHS_ARCHIVE_BEDSPACE_IN_FUTURE: Long = 3
  }

  fun getValidatedPremises(premisesId: UUID): CasResult<Cas3PremisesEntity> {
    val premises = cas3PremisesRepository.findByIdOrNull(premisesId)
    if (premises == null) return CasResult.NotFound("Cas3Premises", premisesId.toString())
    premises.postcode = premises.postcode.trim()
    if (!cas3UserAccessService.currentUserCanViewOrUpdatePremises(premises.probationDeliveryUnit.probationRegion.id)) return CasResult.Unauthorised()
    return CasResult.Success(premises)
  }
  fun getPremises(premisesId: UUID): Cas3PremisesEntity? = cas3PremisesRepository.findByIdOrNull(premisesId)

  fun getAllPremisesSummaries(regionId: UUID, postcodeOrAddress: String?, premisesStatus: Cas3PremisesStatus): List<Cas3PremisesSummaryResult> {
    val postcodeOrAddressWithoutWhitespace = postcodeOrAddress?.filter { !it.isWhitespace() }
    return cas3PremisesRepository.findAllCas3PremisesSummary(regionId, postcodeOrAddress, postcodeOrAddressWithoutWhitespace, premisesStatus.value)
  }

  fun unarchivePremisesAndSaveDomainEvent(premises: Cas3PremisesEntity, restartDate: LocalDate, transactionId: UUID) {
    val currentStartDate = premises.startDate
    val currentEndDate = premises.endDate
    premises.startDate = restartDate
    premises.endDate = null
    premises.status = Cas3PremisesStatus.online
    cas3PremisesRepository.save(premises)
    cas3DomainEventService.savePremisesUnarchiveEvent(
      premises,
      currentStartDate,
      newStartDate = restartDate,
      currentEndDate,
      transactionId,
    )
  }

  @Transactional
  fun createNewPremises(
    reference: String,
    addressLine1: String,
    addressLine2: String?,
    town: String?,
    postcode: String,
    localAuthorityAreaId: UUID?,
    probationRegionId: UUID,
    probationDeliveryUnitId: UUID,
    characteristicIds: List<UUID>,
    notes: String?,
    turnaroundWorkingDays: Int?,
  ): CasResult<Cas3PremisesEntity> = validatedCasResult {
    val localAuthorityArea = localAuthorityAreaId?.let { localAuthorityAreaRepository.findByIdOrNull(it) }
    val probationDeliveryUnit =
      probationDeliveryUnitRepository.findByIdAndProbationRegionId(probationDeliveryUnitId, probationRegionId)

    val trimmedPostcode = postcode.trim()

    validatePremises(
      probationDeliveryUnit?.probationRegion,
      localAuthorityAreaId,
      localAuthorityArea,
      probationDeliveryUnit,
      reference,
      addressLine1,
      trimmedPostcode,
      turnaroundWorkingDays,
    ) {
      isUniqueName(reference = reference, probationDeliveryUnitId = probationDeliveryUnitId)
    }

    val validatedPremisesCharacteristics = getValidatedCharacteristics(characteristicIds)

    if (validationErrors.any()) {
      return fieldValidationError
    }

    val premises = Cas3PremisesEntity(
      id = UUID.randomUUID(),
      name = reference,
      addressLine1 = addressLine1,
      addressLine2 = addressLine2,
      town = town,
      postcode = trimmedPostcode,
      localAuthorityArea = localAuthorityArea,
      notes = notes.orEmpty(),
      status = Cas3PremisesStatus.online,
      probationDeliveryUnit = probationDeliveryUnit!!,
      characteristics = validatedPremisesCharacteristics.toMutableList(),
      turnaroundWorkingDays = turnaroundWorkingDays ?: 2,
      bookings = mutableListOf(),
      bedspaces = mutableListOf(),
      startDate = LocalDate.now(),
      endDate = null,
      createdAt = OffsetDateTime.now(),
      lastUpdatedAt = null,
    )

    return success(cas3PremisesRepository.save(premises))
  }

  @SuppressWarnings("ReturnCount")
  fun updatePremises(
    premisesId: UUID,
    reference: String,
    addressLine1: String,
    addressLine2: String?,
    town: String?,
    postcode: String,
    localAuthorityAreaId: UUID?,
    characteristicIds: List<UUID>,
    notes: String?,
    probationDeliveryUnitId: UUID,
    turnaroundWorkingDays: Int?,
  ): CasResult<Cas3PremisesEntity> = validatedCasResult {
    val premises = cas3PremisesRepository.findByIdOrNull(premisesId)
      ?: return CasResult.NotFound("Cas3Premises", premisesId.toString())

    val probationDeliveryUnit = probationDeliveryUnitRepository.findByIdOrNull(probationDeliveryUnitId)
      ?: return CasResult.NotFound("ProbationDeliveryUnit", probationDeliveryUnitId.toString())

    if (!cas3UserAccessService.currentUserCanViewOrUpdatePremises(premises.probationDeliveryUnit.probationRegion.id) ||
      !cas3UserAccessService.currentUserCanViewOrUpdatePremises(probationDeliveryUnit.probationRegion.id)
    ) {
      return CasResult.Unauthorised()
    }

    val localAuthorityArea = localAuthorityAreaId?.let { localAuthorityAreaRepository.findByIdOrNull(it) }

    val trimmedPostcode = postcode.trim()

    validatePremises(
      probationDeliveryUnit.probationRegion,
      localAuthorityAreaId,
      localAuthorityArea,
      probationDeliveryUnit,
      reference,
      addressLine1,
      trimmedPostcode,
      turnaroundWorkingDays,
    ) {
      isUniqueName(reference = reference, probationDeliveryUnitId = probationDeliveryUnitId, premisesId = premisesId)
    }
    val validatedPremisesCharacteristics = getValidatedCharacteristics(characteristicIds)

    if (validationErrors.any()) {
      return fieldValidationError
    }

    premises
      .apply {
        premises.name = reference
        premises.addressLine1 = addressLine1
        premises.addressLine2 = addressLine2
        premises.town = town
        premises.postcode = trimmedPostcode
        premises.localAuthorityArea = localAuthorityArea
        premises.characteristics = validatedPremisesCharacteristics.toMutableList()
        premises.notes = notes.orEmpty()
        premises.probationDeliveryUnit = probationDeliveryUnit
        premises.turnaroundWorkingDays = turnaroundWorkingDays ?: 2
        premises.lastUpdatedAt = OffsetDateTime.now()
      }

    return success(cas3PremisesRepository.save(premises))
  }

  fun getPremisesArchiveHistory(premisesId: UUID): CasResult<List<Cas3PremisesArchiveAction>> = validatedCasResult {
    val archiveHistory = cas3DomainEventService.getPremisesActiveDomainEvents(
      premisesId,
      listOf(DomainEventType.CAS3_PREMISES_ARCHIVED, DomainEventType.CAS3_PREMISES_UNARCHIVED),
    )
      .mapNotNull { domainEventEntity ->
        when (domainEventEntity.type) {
          DomainEventType.CAS3_PREMISES_UNARCHIVED -> {
            val newStartDate = jsonMapper.readValue(domainEventEntity.data, CAS3PremisesUnarchiveEvent::class.java).eventDetails.newStartDate
            if (newStartDate <= LocalDate.now()) {
              Cas3PremisesArchiveAction(
                status = Cas3PremisesStatus.online,
                date = newStartDate,
              )
            } else {
              null
            }
          }

          DomainEventType.CAS3_PREMISES_ARCHIVED -> {
            val endDate =
              jsonMapper.readValue(domainEventEntity.data, CAS3PremisesArchiveEvent::class.java).eventDetails.endDate
            if (endDate <= LocalDate.now()) {
              Cas3PremisesArchiveAction(
                status = Cas3PremisesStatus.archived,
                date = endDate,
              )
            } else {
              null
            }
          }

          else -> return CasResult.GeneralValidationError("Incorrect domain event type for archive history: ${domainEventEntity.type}, ${domainEventEntity.id}")
        }
      }
      .sortedBy { it.date }

    return CasResult.Success(archiveHistory)
  }

  private fun <T> CasResultValidatedScope<T>.getValidatedCharacteristics(premisesCharacteristicIds: List<UUID>): List<Cas3PremisesCharacteristicEntity> {
    val validatedCharacteristics =
      cas3PremisesCharacteristicRepository.findActiveCharacteristicsByIdIn(premisesCharacteristicIds)

    val validatedCharacteristicIds = validatedCharacteristics.map { it.id }

    premisesCharacteristicIds.forEach {
      if (!validatedCharacteristicIds.contains(it)) {
        validationErrors["$.premisesCharacteristics[$it]"] = "doesNotExist"
      }
    }
    return validatedCharacteristics
  }

  private fun isUniqueName(reference: String, probationDeliveryUnitId: UUID): Boolean = !cas3PremisesRepository.existsByNameIgnoreCaseAndProbationDeliveryUnitId(reference, probationDeliveryUnitId)

  private fun isUniqueName(premisesId: UUID, reference: String, probationDeliveryUnitId: UUID): Boolean = !cas3PremisesRepository.existsByNameIgnoreCaseAndProbationDeliveryUnitIdAndIdNot(
    reference,
    probationDeliveryUnitId,
    id = premisesId,
  )
}

@Suppress("LongParameterList")
fun <T> CasResultValidatedScope<T>.validatePremises(
  probationRegion: ProbationRegionEntity?,
  localAuthorityAreaId: UUID?,
  localAuthorityArea: LocalAuthorityAreaEntity?,
  probationDeliveryUnit: ProbationDeliveryUnitEntity?,
  reference: String,
  addressLine1: String,
  postcode: String,
  turnaroundWorkingDays: Int?,
  isUniqueName: () -> Boolean,
) {
  if (localAuthorityAreaId != null && localAuthorityArea == null) {
    "$.localAuthorityAreaId" hasValidationError "doesNotExist"
  }

  if (probationRegion == null) {
    "$.probationRegionId" hasValidationError "doesNotExist"
  }

  if (probationDeliveryUnit == null) {
    "$.probationDeliveryUnitId" hasValidationError "doesNotExist"
  }

  if (reference.isEmpty()) {
    "$.reference" hasValidationError "empty"
  } else if (!isUniqueName()) {
    "$.reference" hasValidationError "notUnique"
  }

  if (addressLine1.isEmpty()) {
    "$.address" hasValidationError "empty"
  }

  if (postcode.isEmpty()) {
    "$.postcode" hasValidationError "empty"
  }

  if (postcode.length > NDELIUS_MAX_POSTCODE_LENGTH) {
    "$.postcode" hasValidationError "isNot8OrLessCharacters"
  }

  if (turnaroundWorkingDays != null && turnaroundWorkingDays < 0) {
    "$.turnaroundWorkingDays" hasValidationError "isNotAPositiveInteger"
  }
}
