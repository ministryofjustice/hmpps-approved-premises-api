package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.enums.ParameterIn
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.core.io.Resource
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ServiceName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ReportName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ReportService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ReportService.ReportDateRange
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1UserAccessService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.controller.ContentType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.controller.generateStreamingResponse
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserPermission
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.BadRequestProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.ForbiddenProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.NotAllowedProblem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private const val MONTH_MAX = 12
private const val MONTH_MIN = 1

@Cas1Controller
@Tag(name = "Reports")
class Cas1ReportsController(
  private val cas1ReportService: Cas1ReportService,
  private val userAccessService: Cas1UserAccessService,
) {

  companion object {
    val TIMESTAMP_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuuMMdd_HHmm")
  }

  @Operation(
    summary = "Returns a spreadsheet of all data metrics for the 'reportName'.",
    responses = [
      ApiResponse(responseCode = "200", description = "Successfully retrieved the report", content = [Content(schema = Schema(implementation = Resource::class))]),
    ],
  )
  @GetMapping(
    value = ["/reports/{reportName}"],
    produces = ["application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"],
  )
  @SuppressWarnings("CyclomaticComplexMethod", "ThrowsCount")
  fun getReportByName(
    @Parameter(
      description = "Validates user for this service has access to the report",
      `in` = ParameterIn.HEADER,
      schema = Schema(allowableValues = ["approved-premises", "cas2", "cas2v2", "temporary-accommodation"]),
    )
    @RequestHeader("X-Service-Name")
    xServiceName: ServiceName,
    @Parameter(
      description = "Name of the report to download",
    )
    @PathVariable reportName: Cas1ReportName,
    @RequestParam year: Int?,
    @RequestParam month: Int?,
    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate?,
    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) endDate: LocalDate?,
  ): ResponseEntity<StreamingResponseBody> {
    if (xServiceName !== ServiceName.approvedPremises) {
      throw NotAllowedProblem("This endpoint only supports CAS1")
    }

    validateDateInputs(year, month, startDate, endDate)

    val reportDateRange = computeReportDateRange(year, month, startDate, endDate)

    return when (reportName) {
      Cas1ReportName.applicationsV2 -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("applications", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        cas1ReportService.createApplicationReportV2(reportDateRange, includePii = false, outputStream)
      }
      Cas1ReportName.applicationsV2WithPii -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("applications-with-pii", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW_WITH_PII)
        cas1ReportService.createApplicationReportV2(reportDateRange, includePii = true, outputStream)
      }
      Cas1ReportName.dailyMetrics -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("daily-metrics", reportDateRange),
      ) { outputStream ->
        if (!(
            userAccessService.currentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW) ||
              userAccessService.currentUserHasPermission(UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW)
            )
        ) {
          throw ForbiddenProblem(
            "Permission ${UserPermission.CAS1_REPORTS_VIEW} " +
              "or ${UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW} is required",
          )
        }
        cas1ReportService.createDailyMetricsReport(reportDateRange, outputStream)
      }
      Cas1ReportName.outOfServiceBeds -> return generateStreamingResponse(
        contentType = ContentType.XLSX,
        fileName = createCas1ReportName("out-of-service-beds", reportDateRange, ContentType.XLSX),
      ) { outputStream ->
        if (!(
            userAccessService.currentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW) ||
              userAccessService.currentUserHasPermission(UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW)
            )
        ) {
          throw ForbiddenProblem("Permission ${UserPermission.CAS1_REPORTS_VIEW} or ${UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW} is required")
        }
        cas1ReportService.createOutOfServiceBedReport(reportDateRange, outputStream, includePii = false)
      }
      Cas1ReportName.outOfServiceBedsWithPii -> return generateStreamingResponse(
        contentType = ContentType.XLSX,
        fileName = createCas1ReportName("out-of-service-beds-with-pii", reportDateRange, ContentType.XLSX),
      ) { outputStream ->
        if (!(
            (
              userAccessService.currentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW) &&
                userAccessService.currentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW_WITH_PII)
              ) ||
              userAccessService.currentUserHasPermission(UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW)
            )
        ) {
          throw ForbiddenProblem(
            "Either both permissions ${UserPermission.CAS1_REPORTS_VIEW} and ${UserPermission.CAS1_REPORTS_VIEW_WITH_PII} " +
              "or permission ${UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW} alone is required",
          )
        }
        cas1ReportService.createOutOfServiceBedReport(reportDateRange, outputStream, includePii = true)
      }
      Cas1ReportName.requestsForPlacement -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("requests-for-placement", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        cas1ReportService.createRequestForPlacementReport(reportDateRange, includePii = false, outputStream)
      }
      Cas1ReportName.requestsForPlacementWithPii -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("requests-for-placement-with-pii", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW_WITH_PII)
        cas1ReportService.createRequestForPlacementReport(reportDateRange, includePii = true, outputStream)
      }
      Cas1ReportName.placementMatchingOutcomesV2 -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("placement-matching-outcomes", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        cas1ReportService.createPlacementMatchingOutcomesV2Report(reportDateRange, includePii = false, outputStream)
      }
      Cas1ReportName.placementMatchingOutcomesV2WithPii -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("placement-matching-outcomes-with-pii", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW_WITH_PII)
        cas1ReportService.createPlacementMatchingOutcomesV2Report(reportDateRange, includePii = true, outputStream)
      }
      Cas1ReportName.placements -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("placements", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        cas1ReportService.createPlacementReport(reportDateRange, includePii = false, outputStream)
      }
      Cas1ReportName.placementsWithPii -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("placements-with-pii", reportDateRange),
      ) { outputStream ->
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW)
        userAccessService.ensureCurrentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW_WITH_PII)
        cas1ReportService.createPlacementReport(reportDateRange, includePii = true, outputStream)
      }

      Cas1ReportName.overduePlacements -> generateStreamingResponse(
        contentType = ContentType.CSV,
        fileName = createCas1ReportName("overdue-placements", reportDateRange),
      ) { outputStream ->
        if (!(
            userAccessService.currentUserHasPermission(UserPermission.CAS1_REPORTS_VIEW) ||
              userAccessService.currentUserHasPermission(UserPermission.CAS1_OPERATIONAL_REPORTS_VIEW) ||
              userAccessService.currentUserHasPermission(UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW)
            )
        ) {
          throw ForbiddenProblem(
            "Permission ${UserPermission.CAS1_REPORTS_VIEW.name} " +
              "or ${UserPermission.CAS1_OPERATIONAL_REPORTS_VIEW}" +
              "or ${UserPermission.CAS1_MANAGEMENT_REPORTS_VIEW} is required",
          )
        }
        cas1ReportService.createOverduePlacementsReport(reportDateRange, outputStream)
      }
    }
  }

  @SuppressWarnings("MagicNumber")
  fun computeReportDateRange(
    year: Int? = null,
    month: Int? = null,
    startDate: LocalDate? = null,
    endDate: LocalDate? = null,
  ): ReportDateRange = when {
    year != null && month != null -> {
      val start = LocalDate.of(year, month, 1).atStartOfDay()
      val end = YearMonth.of(year, month).atEndOfMonth().atTime(23, 59, 59)
      ReportDateRange(start, end)
    }

    startDate != null && endDate != null -> {
      val start = startDate.atStartOfDay()
      val end = endDate.atTime(23, 59, 59)
      ReportDateRange(start, end)
    }
    else -> throw IllegalArgumentException("Either year/month or startDate/endDate must be provided")
  }

  private fun createCas1ReportName(
    name: String,
    reportDateRange: ReportDateRange,
    fileType: ContentType = ContentType.CSV,
  ): String {
    val timestamp = LocalDateTime.now().format(TIMESTAMP_FORMAT)
    val startFormatted = reportDateRange.start.format(DateTimeFormatter.ISO_DATE)
    val endFormatted = reportDateRange.end.format(DateTimeFormatter.ISO_DATE)

    return "$name-$startFormatted-to-$endFormatted-$timestamp.${fileType.extension}"
  }

  @SuppressWarnings("ThrowsCount")
  fun validateDateInputs(
    year: Int? = null,
    month: Int? = null,
    startDate: LocalDate? = null,
    endDate: LocalDate? = null,
  ) {
    when {
      areMixedInputs(year, month, startDate, endDate) ->
        throw BadRequestProblem(errorDetail = "Provide either year/month or startDate/endDate, but not both")

      isYearMonthMode(year, month) -> validateYearAndMonth(year, month)

      isDateRangeMode(startDate, endDate) -> {
        if (startDate == null) {
          throw BadRequestProblem(errorDetail = "Start date must be provided")
        }
        if (endDate == null) {
          throw BadRequestProblem(errorDetail = "End date must be provided")
        }

        validateDateRange(startDate, endDate)
      }

      else ->
        throw BadRequestProblem(errorDetail = "Either year/month or startDate/endDate must be provided")
    }
  }

  private fun areMixedInputs(year: Int?, month: Int?, startDate: LocalDate?, endDate: LocalDate?) = (year != null || month != null) && (startDate != null || endDate != null)

  private fun isYearMonthMode(year: Int?, month: Int?) = year != null || month != null

  private fun isDateRangeMode(startDate: LocalDate?, endDate: LocalDate?) = startDate != null || endDate != null

  @SuppressWarnings("MagicNumber")
  private fun validateYearAndMonth(year: Int?, month: Int?) {
    if (year == null || month == null) {
      throw BadRequestProblem(errorDetail = "Both year and month must be provided")
    }
    if (month !in MONTH_MIN..MONTH_MAX) {
      throw BadRequestProblem(errorDetail = "Month must be between 1 and 12")
    }
  }

  @SuppressWarnings("MagicNumber")
  private fun validateDateRange(startDate: LocalDate, endDate: LocalDate) {
    if (startDate.isAfter(endDate)) {
      throw BadRequestProblem(errorDetail = "Start date cannot be after end date")
    }
    if (ChronoUnit.DAYS.between(startDate, endDate) > 366) {
      throw BadRequestProblem(errorDetail = "The date range must not exceed one year")
    }
  }
}
