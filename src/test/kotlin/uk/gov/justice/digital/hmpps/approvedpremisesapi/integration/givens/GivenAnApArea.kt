package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CruManagementAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase
import java.util.UUID

fun IntegrationTestBase.givenAnApArea(
  id: UUID = UUID.randomUUID(),
  name: String? = null,
  defaultCruManagementArea: Cas1CruManagementAreaEntity? = null,
  identifier: String? = null,
): ApAreaEntity = apAreaEntityFactory.produceAndPersist {
  withId(id)
  if (name != null) {
    withName(name)
  }
  if (identifier != null) {
    withIdentifier(identifier)
  }
  withDefaultCruManagementArea(defaultCruManagementArea ?: givenACas1CruManagementArea())
}
