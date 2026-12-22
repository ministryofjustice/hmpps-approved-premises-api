package uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PlacementCriteria
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PlacementRequirements
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CharacteristicRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.JpaApType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequirementsEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequirementsRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PostcodeDistrictRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesAssessmentEntity
import java.time.OffsetDateTime
import java.util.UUID

@Service
class Cas1PlacementRequirementsService(
  private val postcodeDistrictRepository: PostcodeDistrictRepository,
  private val cas1CharacteristicRepository: Cas1CharacteristicRepository,
  private val placementRequirementsRepository: PlacementRequirementsRepository,
) {
  @SuppressWarnings("TooGenericExceptionThrown")
  fun createPlacementRequirements(
    assessment: ApprovedPremisesAssessmentEntity,
    requirements: PlacementRequirements,
  ): PlacementRequirementsEntity {
    val outcode = requirements.location
    val postcodeDistrict = postcodeDistrictRepository.findByOutcode(outcode)
      ?: error("Postcode outcode '$outcode' not found")

    val desirableCriteria = toCharacteristics(requirements.desirableCriteria)
    val essentialCriteria = toCharacteristics(requirements.essentialCriteria)

    val placementRequirementsEntity = placementRequirementsRepository.save(
      PlacementRequirementsEntity(
        id = UUID.randomUUID(),
        apType = JpaApType.fromApiType(requirements.type),
        postcodeDistrict = postcodeDistrict,
        radius = requirements.radius,
        desirableCriteria = desirableCriteria,
        essentialCriteria = essentialCriteria,
        createdAt = OffsetDateTime.now(),
        application = assessment.application as ApprovedPremisesApplicationEntity,
        assessment = assessment,
      ),
    )

    return placementRequirementsEntity
  }

  private fun toCharacteristics(criteria: List<PlacementCriteria>) = cas1CharacteristicRepository.findAllWherePropertyNameIn(
    names = criteria.map { it.toString() },
  )
}
