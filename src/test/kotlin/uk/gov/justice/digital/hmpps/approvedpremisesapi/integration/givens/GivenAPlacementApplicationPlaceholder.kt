package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementApplicationPlaceholderEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ApprovedPremisesApplicationEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.PlacementApplicationPlaceholderEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase

fun IntegrationTestBase.givenAPlacementApplicationPlaceholder(
  application: ApprovedPremisesApplicationEntity,
): PlacementApplicationPlaceholderEntity = placementApplicationPlaceholderRepository.save(
  PlacementApplicationPlaceholderEntityFactory()
    .withApplication(application)
    .produce(),
)
