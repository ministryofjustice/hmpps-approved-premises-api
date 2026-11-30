package uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed

import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import java.io.File

interface SeedJob<RowType> {
  fun seedFileType(): SeedFileType

  fun requiredHeaders(): Set<String>? = null

  fun runInTransaction(): Boolean = true

  fun verifyPresenceOfRequiredHeaders(headers: Set<String>) {
    val requiredHeaders = requiredHeaders() ?: return

    val missingHeaders = requiredHeaders - headers

    if (missingHeaders.any()) {
      throw RuntimeException("required headers: $missingHeaders")
    }
  }

  fun preSeed() {
    // by default do nothing
  }

  fun postSeed() {
    // by default do nothing
  }

  fun deserializeRow(columns: Map<String, String>): RowType

  fun processRow(row: RowType) {
    // by default do nothing
  }
}

@Suppress("TooGenericExceptionThrown")
interface ExcelSeedJob {
  fun processXlsx(file: File)
}

class SeedException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
