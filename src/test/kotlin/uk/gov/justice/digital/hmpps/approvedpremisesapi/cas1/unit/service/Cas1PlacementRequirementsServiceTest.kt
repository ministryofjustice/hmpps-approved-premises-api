package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.unit.service

import io.mockk.every
import io.mockk.impl.annotations.InjectMockKs
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.slot
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PlacementCriteria
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.PlacementRequirements
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CharacteristicRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequirementsEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequirementsRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PostcodeDistrictRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1PlacementRequirementsService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.ApprovedPremisesAssessmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PostCodeDistrictEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.cas1.Cas1CharacteristicEntityFactory

@ExtendWith(MockKExtension::class)
class Cas1PlacementRequirementsServiceTest {

  @MockK
  private lateinit var postcodeDistrictRepository: PostcodeDistrictRepository

  @MockK
  private lateinit var cas1CharacteristicRepository: Cas1CharacteristicRepository

  @MockK
  private lateinit var placementRequirementsRepository: PlacementRequirementsRepository

  @InjectMockKs
  private lateinit var service: Cas1PlacementRequirementsService

  @Nested
  inner class CreatePlacementRequirements {

    @Test
    fun success() {
      val assessment = ApprovedPremisesAssessmentEntityFactory()
        .withDefaults()
        .produce()

      fun createCas1Characteristic(propertyName: String) = Cas1CharacteristicEntityFactory()
        .withPropertyName(propertyName)
        .produce()

      val characteristicIsSingle = createCas1Characteristic("isSingle")
      val characteristicIsPipe = createCas1Characteristic("isPIPE")
      val characteristicIsEsap = createCas1Characteristic("isESAP")
      val characteristicIsCatered = createCas1Characteristic("isCatered")

      every { postcodeDistrictRepository.findByOutcode("outcode value") } returns PostCodeDistrictEntityFactory().produce()

      val savedRequirementsCaptor = slot<PlacementRequirementsEntity>()
      every {
        placementRequirementsRepository.save(capture(savedRequirementsCaptor))
      } returnsArgument 0

      every {
        cas1CharacteristicRepository.findAllWherePropertyNameIn(
          listOf(
            "isSingle",
            "isPIPE",
          ),
        )
      } returns listOf(characteristicIsSingle, characteristicIsPipe)

      every {
        cas1CharacteristicRepository.findAllWherePropertyNameIn(
          listOf(
            "isESAP",
            "isCatered",
          ),
        )
      } returns listOf(characteristicIsEsap, characteristicIsCatered)

      val returnedRequirements = service.createPlacementRequirements(
        assessment = assessment,
        requirements = PlacementRequirements(
          type = ApType.normal,
          location = "outcode value",
          radius = 5,
          essentialCriteria = listOf(PlacementCriteria.isSingle, PlacementCriteria.isPIPE),
          desirableCriteria = listOf(PlacementCriteria.isESAP, PlacementCriteria.isCatered),
        ),
      )

      val savedRequirements = savedRequirementsCaptor.captured
      assertThat(returnedRequirements).isSameAs(savedRequirements)

      assertThat(savedRequirements.essentialCriteria)
        .containsExactlyInAnyOrder(characteristicIsSingle, characteristicIsPipe)

      assertThat(savedRequirements.desirableCriteria)
        .containsExactlyInAnyOrder(characteristicIsEsap, characteristicIsCatered)
    }
  }
}
