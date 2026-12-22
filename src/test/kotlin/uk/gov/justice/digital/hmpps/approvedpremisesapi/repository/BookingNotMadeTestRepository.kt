package uk.gov.justice.digital.hmpps.approvedpremisesapi.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.BookingNotMadeEntity
import java.util.UUID

@Repository
interface BookingNotMadeTestRepository : JpaRepository<BookingNotMadeEntity, UUID>
