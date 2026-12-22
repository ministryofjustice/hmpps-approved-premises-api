package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.events

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.LocalDate

data class DatePeriod(

  @get:JsonProperty("startDate", required = true) val startDate: LocalDate,

  @get:JsonProperty("endDate", required = true) val endDate: LocalDate,
)
