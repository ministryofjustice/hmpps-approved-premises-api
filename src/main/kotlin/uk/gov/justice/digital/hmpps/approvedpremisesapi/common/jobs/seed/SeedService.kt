package uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed

import com.github.doyaaaaaken.kotlincsv.dsl.csvReader
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.SeedConfig
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.findRootCause
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.io.path.absolutePathString

@Service
class SeedService(
  private val seedConfig: SeedConfig,
  private val seedJobs: List<SeedJob<*>>,
  private val transactionTemplate: TransactionTemplate,
  private val seedLogger: SeedLogger,
) {
  init {
    val duplicates = seedJobs.groupBy { it.seedFileType() }.filterValues { it.size > 1 }
    check(duplicates.isEmpty()) {
      "Multiple seed jobs registered for the same type: " +
        duplicates.entries.joinToString { (type, jobs) -> "$type -> ${jobs.map { it::class.simpleName }}" }
    }
  }

  @Async
  fun seedDataAsync(seedFileType: SeedFileType, filename: String) = seedData(seedFileType, filename)

  fun seedData(seedFileType: SeedFileType, filename: String) = seedData(seedFileType, filename) { "${seedConfig.filePrefix}/$filename" }

  @SuppressWarnings("CyclomaticComplexMethod", "TooGenericExceptionThrown", "TooGenericExceptionCaught")
  fun seedData(seedFileType: SeedFileType, filename: String, resolveCsvPath: SeedJob<*>.() -> String) {
    try {
      val seedDescription = "'$seedFileType' for file '$filename'"
      seedLogger.info("Starting seed request: $seedDescription")

      if (filename.contains("/") || filename.contains("\\")) {
        throw RuntimeException("Filename must be just the filename of a .csv file in the /seed directory, e.g. for /seed/upload.csv, just `upload` should be supplied")
      }

      val job: SeedJob<*> = seedJobs.firstOrNull { it.seedFileType() == seedFileType }
        ?: throw RuntimeException("No seed job found for type '$seedFileType'")

      val seedStarted = LocalDateTime.now()

      val rowsProcessed = if (job.runInTransaction()) {
        transactionTemplate.execute { processJob(job, resolveCsvPath) }
      } else {
        processJob(job, resolveCsvPath)
      }

      val timeTaken = ChronoUnit.MILLIS.between(seedStarted, LocalDateTime.now())
      seedLogger.info("Seed request complete for $seedDescription. Took $timeTaken millis and processed $rowsProcessed rows")
    } catch (exception: Throwable) {
      seedLogger.error("Unable to complete Seed Job", exception)
    }
  }

  private fun <T> processJob(job: SeedJob<T>, resolveCsvPath: SeedJob<T>.() -> String): Int {
    // During processing, the CSV file is processed one row at a time to avoid OOM issues.
    // It is preferable to fail fast rather than processing half of a file before stopping,
    // so we first do a full pass but only deserializing each row
    seedLogger.info("Processing CSV file ${Path.of(job.resolveCsvPath()).absolutePathString()}")
    enforcePresenceOfRequiredHeaders(job, resolveCsvPath)
    val rowCount = ensureCsvCanBeDeserialized(job, resolveCsvPath)

    job.preSeed()
    val rowsProcessed = processCsv(
      job = job,
      resolveCsvPath = resolveCsvPath,
      rowCount = rowCount,
    )
    job.postSeed()

    return rowsProcessed
  }

  @SuppressWarnings("TooGenericExceptionThrown", "MagicNumber", "ThrowsCount")
  private fun <T> processCsv(
    job: SeedJob<T>,
    resolveCsvPath: SeedJob<T>.() -> String,
    rowCount: Int,
  ): Int {
    val context = JobExecutionContext(job, rowCount, mutableListOf())
    var rowNumber = 0

    seedLogger.info("Processing $rowCount rows")

    try {
      csvReader().open(job.resolveCsvPath()) {
        readAllWithHeaderAsSequence().forEach { row ->
          rowNumber += 1
          processRow(context, row, rowNumber)
        }
      }
    } catch (exception: Exception) {
      throw RuntimeException("Unable to process CSV at row $rowNumber", exception)
    }

    if (context.errors.isNotEmpty()) {
      throw RuntimeException("The following row-level errors were raised: ${context.errors.joinToString("\n")}")
    }

    return rowNumber
  }

  data class JobExecutionContext<T>(
    val job: SeedJob<T>,
    val rowCount: Int,
    val errors: MutableList<String>,
  )

  @SuppressWarnings("MagicNumber")
  private fun <T> processRow(
    context: JobExecutionContext<T>,
    row: Map<String, String>,
    rowNumber: Int,
  ) {
    val deserializedRow = context.job.deserializeRow(row)
    try {
      context.job.processRow(deserializedRow)
    } catch (exception: RuntimeException) {
      val rootCauseException = findRootCause(exception)
      context.errors.add("Error on row $rowNumber: ${exception.message} ${if (rootCauseException != null) rootCauseException.message else "no exception cause"}")
      seedLogger.error("Error on row $rowNumber:", exception)
    } finally {
      if ((rowNumber % 10_000) == 0) {
        seedLogger.info("Have processed $rowNumber of ${context.rowCount} rows")
      }
    }
  }

  private fun <T> enforcePresenceOfRequiredHeaders(job: SeedJob<T>, resolveCsvPath: SeedJob<T>.() -> String) {
    seedLogger.info("Checking that required headers are present...")

    val headerRow = try {
      csvReader().open(job.resolveCsvPath()) {
        readAllWithHeaderAsSequence().first().keys
      }
    } catch (exception: Exception) {
      throw RuntimeException("There was an issue opening the CSV file", exception)
    }

    try {
      job.verifyPresenceOfRequiredHeaders(headerRow)
    } catch (exception: Exception) {
      throw RuntimeException("The headers provided: $headerRow did not include ${exception.message}")
    }
  }

  private fun <T> ensureCsvCanBeDeserialized(job: SeedJob<T>, resolveCsvPath: SeedJob<T>.() -> String): Int {
    seedLogger.info("Validating that CSV can be fully read")
    var rowNumber = 0
    val errors = mutableListOf<String>()

    try {
      csvReader().open(job.resolveCsvPath()) {
        readAllWithHeaderAsSequence().forEach { row ->
          rowNumber += 1
          try {
            job.deserializeRow(row)
          } catch (exception: Exception) {
            errors += "Unable to deserialize CSV at row: $rowNumber: ${exception.message} ${exception.stackTrace.joinToString("\n")}"
          }
        }
      }
    } catch (exception: Exception) {
      throw RuntimeException("There was an issue opening the CSV file", exception)
    }

    if (errors.any()) {
      throw RuntimeException("There were issues deserializing the CSV:\n${errors.joinToString(", \n")}")
    }

    return rowNumber
  }
}
