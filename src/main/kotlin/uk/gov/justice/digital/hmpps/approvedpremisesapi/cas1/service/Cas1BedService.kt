package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1BedRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CharacteristicEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CharacteristicRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1DomainBedSummary
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import java.util.UUID

@Service
class Cas1BedService(
  private val cas1BedRepository: Cas1BedRepository,
  private val cas1CharacteristicRepository: Cas1CharacteristicRepository,
) {

  fun getBedAndRoomCharacteristics(id: UUID): CasResult<Pair<Cas1DomainBedSummary, List<Cas1CharacteristicEntity>>> {
    val bedDetail = cas1BedRepository.getDetailById(id) ?: return CasResult.NotFound("Bed", id.toString())
    val characteristics = cas1CharacteristicRepository.findAllForRoomId(bedDetail.roomId)

    return CasResult.Success(
      Pair(bedDetail, characteristics),
    )
  }
}
