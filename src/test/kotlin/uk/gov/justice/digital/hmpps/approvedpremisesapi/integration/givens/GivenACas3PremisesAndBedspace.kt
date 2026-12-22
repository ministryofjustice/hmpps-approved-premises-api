package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.integration.givens.givenACas3Premises
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3BedspacesEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.Cas3PremisesEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.model.Cas3PremisesStatus
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import java.time.LocalDate

fun IntegrationTestBase.givenCas3PremisesAndBedspace(
  user: UserEntity,
  startDate: LocalDate = LocalDate.now(),
  endDate: LocalDate? = LocalDate.now().plusDays(100),
  premises: Cas3PremisesEntity = givenACas3Premises(
    probationDeliveryUnit = probationDeliveryUnitFactory.produceAndPersist {
      withProbationRegion(user.probationRegion)
    },
    status = Cas3PremisesStatus.online,
  ),
  bedspace: Cas3BedspacesEntity = cas3BedspaceEntityFactory.produceAndPersist {
    withReference("test-bed")
    withPremises(premises)
    withStartDate(startDate)
    withEndDate(endDate)
  },
) = Pair(premises, bedspace)
