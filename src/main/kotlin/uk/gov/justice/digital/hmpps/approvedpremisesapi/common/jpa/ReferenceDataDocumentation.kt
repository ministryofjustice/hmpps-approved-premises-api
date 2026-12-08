package uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jpa

/**
 * Used to provide reference data documentation in a structured manner to simplify generating documentation
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class ReferenceDataDocumentation(
  val sourceType: ReferenceDataSourceType,
  val usage: ReferenceDataUsage,
  val masteredBy: String,
  val usedBy: String,
  val examples: Array<String>,
  val apiName: String = "",
  val getEndpoints: Array<String> = [],
  val populatedBy: Array<String> = [],
  val apiPath: String = "",
  val cacheName: String = "",
  val consumers: Array<String> = [],
  val lifecycle: ReferenceDataLifecycle = ReferenceDataLifecycle.ACTIVE,
)

enum class ReferenceDataSourceType {
  DATABASE,
  IN_CODE,
  UPSTREAM_API,
}

enum class ReferenceDataUsage {
  API,
  INTERNAL,
}

enum class ReferenceDataLifecycle {
  ACTIVE,
  DEPRECATED,
}
