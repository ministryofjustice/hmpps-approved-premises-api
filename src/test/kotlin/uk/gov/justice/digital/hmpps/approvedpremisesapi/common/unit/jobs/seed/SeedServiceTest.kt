package uk.gov.justice.digital.hmpps.approvedpremisesapi.common.unit.jobs.seed

import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SeedFileType
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedJob
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.jobs.seed.SeedService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.config.SeedConfig

class SeedServiceTest {

  @Test
  fun `construction fails when multiple seed jobs share the same seed file type`() {
    val jobs = listOf<SeedJob<*>>(
      seedJob(SeedFileType.user),
      seedJob(SeedFileType.user),
      seedJob(SeedFileType.approvedPremises),
    )

    assertThatThrownBy { createService(jobs) }
      .isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("Multiple seed jobs registered for the same type")
      .hasMessageContaining("user")
  }

  @Test
  fun `construction succeeds when each seed job has a unique seed file type`() {
    val jobs = listOf<SeedJob<*>>(
      seedJob(SeedFileType.user),
      seedJob(SeedFileType.approvedPremises),
    )

    assertThatCode { createService(jobs) }.doesNotThrowAnyException()
  }

  private fun seedJob(type: SeedFileType): SeedJob<*> = mockk<SeedJob<*>> {
    every { seedFileType() } returns type
  }

  private fun createService(jobs: List<SeedJob<*>>) = SeedService(
    seedConfig = SeedConfig(),
    seedJobs = jobs,
    transactionTemplate = mockk(),
    seedLogger = mockk(),
  )
}
