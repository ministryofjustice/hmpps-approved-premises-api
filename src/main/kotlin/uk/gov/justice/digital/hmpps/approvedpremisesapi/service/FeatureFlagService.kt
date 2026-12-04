package uk.gov.justice.digital.hmpps.approvedpremisesapi.service

import jakarta.annotation.PostConstruct
import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Service

interface FeatureFlagService {
  fun getBooleanFlag(key: String): Boolean

  companion object {
    const val FEATURE_FLAG_USE_TIER_V3: String = "use-tier-v3"
    const val FEATURE_FLAG_DATA_SCIENCE_REPORTS_SCHEDULED_JOB_ENABLED: String = "data-science-reports-scheduled-job-enabled"
    const val FEATURE_FLAG_CAS1_EXCLUDE_ARCHIVED_TIMELINE_EVENTS: String = "cas1-exclude-archived-timeline-events"
    const val FEATURE_FLAG_USE_PRISONER_SEARCH_API_FOR_INMATE_DETAILS: String = "use-prisoner-search-api-for-inmate-details"
  }
}

@Configuration
class FeatureFlagConfig {

  @Bean
  @ConfigurationProperties(prefix = "feature-flags")
  fun featureFlags(): Map<String, Boolean?> = mutableMapOf()
}

@Service
class SpringConfigFeatureFlagService(
  val featureFlags: Map<String, Boolean>,
) : FeatureFlagService {
  private val log = LoggerFactory.getLogger(this::class.java)

  @PostConstruct
  fun post() {
    log.info("Feature flags are $featureFlags")
  }

  @SuppressWarnings("TooGenericExceptionCaught")
  override fun getBooleanFlag(key: String): Boolean = featureFlags.getOrDefault(key, false)
}
