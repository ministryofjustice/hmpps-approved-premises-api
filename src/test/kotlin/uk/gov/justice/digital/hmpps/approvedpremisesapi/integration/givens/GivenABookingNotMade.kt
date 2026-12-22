package uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens

import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.BookingNotMadeEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.PlacementRequestEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.IntegrationTestBase

fun IntegrationTestBase.givenABookingNotMade(
  placementRequest: PlacementRequestEntity,
): BookingNotMadeEntity = bookingNotMadeFactory.produceAndPersist {
  withPlacementRequest(placementRequest)
}
