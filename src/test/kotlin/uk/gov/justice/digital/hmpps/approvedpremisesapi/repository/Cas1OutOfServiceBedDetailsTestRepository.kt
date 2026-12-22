package uk.gov.justice.digital.hmpps.approvedpremisesapi.repository

import org.springframework.data.jpa.repository.JpaRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1OutOfServiceBedRevisionEntity
import java.util.UUID

interface Cas1OutOfServiceBedDetailsTestRepository : JpaRepository<Cas1OutOfServiceBedRevisionEntity, UUID>
