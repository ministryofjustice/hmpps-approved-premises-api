package uk.gov.justice.digital.hmpps.approvedpremisesapi.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.CancellationReasonEntity
import java.util.UUID

@Repository
interface CancellationReasonTestRepository : JpaRepository<CancellationReasonEntity, UUID>
