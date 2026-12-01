package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2hdc.jpa.entity

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.UUID

/**
 * The ids of the closed statuses
 * (see [uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus.closedStatusIds]).
 */
private const val CLOSED_STATUS_IDS =
  ":#{T(uk.gov.justice.digital.hmpps.approvedpremisesapi.cas2.model.Cas2AssessmentStatus).closedStatusIds()}"

/**
 * `application_summaries`: joins each application to its latest status update, latest assignment and latest assessment,
 * projecting the [Cas2ApplicationSummary] properties. The 'latest' joins use `DISTINCT ON`, aligning with the
 * `cas_2_application_summary` view this query replaced.
 *
 * The `DISTINCT ON` sub-queries are written as `ORDER /* */ BY` deliberately. Without JSqlParser on the classpath,
 * Spring Data uses a regex to decide whether to append the [Pageable] sort as `ORDER BY ...` or `, ...`. That regex
 * counts every `ORDER BY` in the query but treats all sub-queries as one, so multiple sub-query `ORDER BY`s cause it
 * to append `, ...` and produce invalid SQL. Postgres treats the comment as whitespace.
 *
 * An application is excluded when one of the following is true
 * 1. The application has been abandoned (i.e. before submission)
 * 2. The application has no status, has a cohort 'HDC', 'PRISON_BAIL' or 'COURT_BAIL' and has a conditional release date < today
 * 3. The application has a closed status (see [CLOSED_STATUS_IDS]) set 32 or more days ago
 *
 * Note that 'has no status' in point 2 is mostly likely a bug, because as soon as a status is set it'll become visible again
 */
private const val CAS2_APPLICATION_SUMMARIES_CTE = """
WITH application_summaries AS (
  SELECT
    a.id AS id,
    a.crn AS crn,
    a.noms_number AS nomsNumber,
    a.created_by_cas2_user_id AS userId,
    created_by_user.name AS userName,
    latest_assignment.allocated_pom_cas_2_user_id AS allocatedPomUserId,
    allocated_pom_user.name AS allocatedPomName,
    a.created_at AS createdAt,
    a.submitted_at AS submittedAt,
    a.hdc_eligibility_date AS hdcEligibilityDate,
    latest_status_update.label AS latestStatusUpdateLabel,
    latest_status_update.status_id AS latestStatusUpdateStatusId,
    a.referring_prison_code AS prisonCode,
    latest_assignment.prison_code AS currentPrisonCode,
    latest_assignment.created_at AS assignmentDate,
    a.bail_hearing_date AS bailHearingDate,
    a.application_origin AS applicationOrigin,
    a.cohort AS cohort,
    latest_assessment.nacro_referral_id AS nacroReferralId
  FROM cas_2_applications a
  LEFT JOIN (
    SELECT DISTINCT ON (status_update.application_id)
      status_update.application_id,
      status_update.label,
      status_update.status_id,
      status_update.created_at
    FROM cas_2_status_updates status_update
    ORDER /* */ BY status_update.application_id, status_update.created_at DESC
  ) latest_status_update ON latest_status_update.application_id = a.id
  LEFT JOIN (
    SELECT DISTINCT ON (assignment.application_id) assignment.*
    FROM cas_2_application_assignments assignment
    ORDER /* */ BY assignment.application_id, assignment.created_at DESC
  ) latest_assignment ON latest_assignment.application_id = a.id
  LEFT JOIN (
    SELECT DISTINCT ON (assessment.application_id)
      assessment.application_id,
      assessment.nacro_referral_id
    FROM cas_2_assessments assessment
    ORDER /* */ BY assessment.application_id, assessment.created_at DESC, assessment.id DESC
  ) latest_assessment ON latest_assessment.application_id = a.id
  LEFT JOIN cas_2_users created_by_user ON created_by_user.id = a.created_by_cas2_user_id
  LEFT JOIN cas_2_users allocated_pom_user ON allocated_pom_user.id = latest_assignment.allocated_pom_cas_2_user_id
  WHERE (
    (
      latest_status_update.status_id IS NULL
      AND a.abandoned_at IS NULL
      AND (
        a.conditional_release_date IS NULL
        OR a.conditional_release_date >= CURRENT_DATE
        OR a.cohort IS NULL
        OR a.cohort NOT IN ('HDC', 'PRISON_BAIL', 'COURT_BAIL')
      )
    )
    OR latest_status_update.status_id NOT IN (""" + CLOSED_STATUS_IDS + """)
    OR (
      latest_status_update.status_id IN (""" + CLOSED_STATUS_IDS + """)
      AND latest_status_update.created_at > CURRENT_DATE - INTERVAL '32 days'
    )
  )
  AND a.service_origin = :serviceOrigin
)
"""

private const val CAS2_APPLICATION_SUMMARY_QUERY = CAS2_APPLICATION_SUMMARIES_CTE + """
SELECT application_summaries.* FROM application_summaries WHERE
"""

private const val CAS2_APPLICATION_SUMMARY_COUNT_QUERY = CAS2_APPLICATION_SUMMARIES_CTE + """
SELECT COUNT(*) FROM application_summaries WHERE
"""

private const val SEARCH_FILTER = """
  (CAST(:userId AS uuid) IS NULL OR application_summaries.userId = :userId)
  AND (
    :crnOrNomsNumber IS NULL
    OR application_summaries.crn = :crnOrNomsNumber
    OR application_summaries.nomsNumber = :crnOrNomsNumber
  )
  AND (:prisonCode IS NULL OR application_summaries.prisonCode = :prisonCode)
  AND (:applicationOrigin IS NULL OR application_summaries.applicationOrigin = :applicationOrigin)
  AND (
    :isSubmittedProvided IS FALSE
    OR (:isSubmitted IS TRUE AND application_summaries.submittedAt IS NOT NULL)
    OR (:isSubmitted IS FALSE AND application_summaries.submittedAt IS NULL)
  )
"""

private const val IN_PROGRESS_FILTER = """
  application_summaries.submittedAt IS NULL
  AND application_summaries.userId = :userId
"""

private const val ASSIGNED_TO_USER_FILTER = """
  application_summaries.submittedAt IS NOT NULL
  AND application_summaries.allocatedPomUserId = :userId
"""

private const val ALLOCATED_IN_PRISON_FILTER = """
  application_summaries.submittedAt IS NOT NULL
  AND application_summaries.currentPrisonCode = :prisonCode
  AND application_summaries.allocatedPomUserId IS NOT NULL
"""

private const val UNALLOCATED_IN_PRISON_FILTER = """
  application_summaries.submittedAt IS NOT NULL
  AND application_summaries.currentPrisonCode = :prisonCode
  AND application_summaries.allocatedPomUserId IS NULL
"""

private const val SUBMITTED_FILTER = "application_summaries.submittedAt IS NOT NULL"

private const val SUBMITTED_CRN_NOMS_OR_NACRO_REFERRAL_ID_FILTER = SUBMITTED_FILTER + """
  AND (
    lower(application_summaries.crn) LIKE lower(:crnNomisOrNacroRef)
    OR lower(application_summaries.nomsNumber) LIKE lower(:crnNomisOrNacroRef)
    OR lower(application_summaries.nacroReferralId) LIKE lower(:crnNomisOrNacroRef)
  )
"""

/**
 * Returns summaries of CAS2 applications. See [CAS2_APPLICATION_SUMMARIES_CTE] for the definition.
 *
 * Results can be sorted using the [Cas2ApplicationSummary] property names (e.g. `createdAt`, `submittedAt`).
 */
@Repository
interface Cas2ApplicationSummaryRepository : JpaRepository<Cas2ApplicationEntity, UUID> {

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + SEARCH_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + SEARCH_FILTER,
    nativeQuery = true,
  )
  @Suppress("LongParameterList")
  fun findCas2ApplicationSummaries(
    serviceOrigin: String,
    userId: UUID?,
    crnOrNomsNumber: String?,
    prisonCode: String?,
    applicationOrigin: String?,
    isSubmittedProvided: Boolean,
    isSubmitted: Boolean,
    pageable: Pageable,
  ): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + IN_PROGRESS_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + IN_PROGRESS_FILTER,
    nativeQuery = true,
  )
  fun findInProgressApplications(userId: UUID, pageable: Pageable, serviceOrigin: String): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + ASSIGNED_TO_USER_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + ASSIGNED_TO_USER_FILTER,
    nativeQuery = true,
  )
  fun findApplicationsAssignedToUser(userId: UUID, pageable: Pageable, serviceOrigin: String): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + ALLOCATED_IN_PRISON_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + ALLOCATED_IN_PRISON_FILTER,
    nativeQuery = true,
  )
  fun findAllocatedApplicationsInSamePrisonAsUser(prisonCode: String, pageable: Pageable, serviceOrigin: String): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + UNALLOCATED_IN_PRISON_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + UNALLOCATED_IN_PRISON_FILTER,
    nativeQuery = true,
  )
  fun findUnallocatedApplicationsInSamePrisonAsUser(prisonCode: String, pageable: Pageable, serviceOrigin: String): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + "application_summaries.id IN (:ids)",
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + "application_summaries.id IN (:ids)",
    nativeQuery = true,
  )
  fun findAllByServiceOriginAndIdIn(serviceOrigin: String, ids: List<UUID>, pageable: Pageable): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + SUBMITTED_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + SUBMITTED_FILTER,
    nativeQuery = true,
  )
  fun findSubmittedApplications(serviceOrigin: String, pageable: Pageable): Page<Cas2ApplicationSummary>

  @Query(
    value = CAS2_APPLICATION_SUMMARY_QUERY + SUBMITTED_CRN_NOMS_OR_NACRO_REFERRAL_ID_FILTER,
    countQuery = CAS2_APPLICATION_SUMMARY_COUNT_QUERY + SUBMITTED_CRN_NOMS_OR_NACRO_REFERRAL_ID_FILTER,
    nativeQuery = true,
  )
  fun findSubmittedApplicationsByCrnOrNomsNumberOrNacroReferralId(
    serviceOrigin: String,
    crnNomisOrNacroRef: String,
    pageable: Pageable,
  ): Page<Cas2ApplicationSummary>
}
