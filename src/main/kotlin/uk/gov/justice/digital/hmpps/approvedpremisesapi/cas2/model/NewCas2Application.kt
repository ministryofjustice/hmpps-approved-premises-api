package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApplicationOrigin
import java.time.LocalDate

data class NewCas2Application(

  @get:JsonProperty("crn", required = true) val crn: String,

  @get:JsonProperty("applicationOrigin", required = true) val applicationOrigin: ApplicationOrigin = ApplicationOrigin.homeDetentionCurfew,

  @Schema(example = "1502724704", description = "")
  @get:JsonProperty("convictionId") val convictionId: Long? = null,

  @Schema(example = "7", description = "")
  @get:JsonProperty("deliusEventNumber") val deliusEventNumber: String? = null,

  @Schema(example = "M1502750438", description = "")
  @get:JsonProperty("offenceId") val offenceId: String? = null,

  @get:JsonProperty("bailHearingDate") val bailHearingDate: LocalDate? = null,

  val referredBy: String? = null,

  val referralContext: String? = null,
)
