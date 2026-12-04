package uk.gov.justice.digital.hmpps.approvedpremisesapi.client.prisonsapi

import com.fasterxml.jackson.annotation.JsonAlias
import com.fasterxml.jackson.annotation.JsonProperty

data class InmateDetail(
  val offenderNo: String,
  @JsonProperty("status")
  val custodyStatus: InmateStatus,
  val assignedLivingUnit: AssignedLivingUnit?,
  val bookingId: Long?,
)

data class AssignedLivingUnit(
  val agencyId: String,
  val locationId: Long?,
  val description: String?,
  val agencyName: String?,
)

enum class InmateStatus {
  @JsonProperty("ACTIVE IN")
  IN,

  @JsonProperty("ACTIVE OUT")
  @JsonAlias("INACTIVE OUT")
  OUT,

  @JsonProperty("INACTIVE TRN")
  TRN,
  ;

  companion object {
    /**
     * Maps a NOMIS booking status (as returned by the Prisons API `status` field and the
     * Prisoner Search API `status` field) to an [InmateStatus]. Must stay consistent with the
     * Jackson mappings declared on the entries above.
     */
    fun fromNomisStatus(status: String?): InmateStatus? = when (status) {
      "ACTIVE IN" -> IN
      "ACTIVE OUT", "INACTIVE OUT" -> OUT
      "INACTIVE TRN" -> TRN
      else -> null
    }
  }
}
