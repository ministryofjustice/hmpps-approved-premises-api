package uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer

import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.Prisoner
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.AssignedLivingUnit
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi.InmateStatus

@Component
class PrisonerTransformer {

  fun transformToInmateDetail(prisoner: Prisoner, nomsNumber: String): InmateDetail? {
    val custodyStatus = InmateStatus.fromNomisStatus(prisoner.status) ?: return null

    return InmateDetail(
      offenderNo = nomsNumber,
      custodyStatus = custodyStatus,
      assignedLivingUnit = prisoner.prisonId?.let {
        AssignedLivingUnit(
          agencyId = it,
          locationId = null,
          description = null,
          agencyName = prisoner.prisonName,
        )
      },
      bookingId = prisoner.bookingId?.toLongOrNull(),
    )
  }
}
