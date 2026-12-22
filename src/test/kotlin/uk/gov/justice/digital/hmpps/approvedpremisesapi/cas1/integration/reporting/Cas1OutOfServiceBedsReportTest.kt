package uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.integration.reporting

import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.kotlinx.dataframe.DataFrame
import org.jetbrains.kotlinx.dataframe.api.ExcessiveColumns
import org.jetbrains.kotlinx.dataframe.api.convertTo
import org.jetbrains.kotlinx.dataframe.api.sortBy
import org.jetbrains.kotlinx.dataframe.api.toList
import org.jetbrains.kotlinx.dataframe.io.readExcel
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ServiceName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1ReportName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1OutOfServiceBedEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1OutOfServiceBedReasonRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole.CAS1_REPORT_VIEWER
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.InitialiseDatabasePerClassTestBase
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAProbationRegion
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAUser
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnApprovedPremises
import uk.gov.justice.digital.hmpps.approvedpremisesapi.integration.givens.givenAnOffender
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.roundNanosToMillisToAccountForLossOfPrecisionInPostgres
import java.time.LocalDate
import java.time.OffsetDateTime

class Cas1OutOfServiceBedsReportTest : InitialiseDatabasePerClassTestBase() {
  lateinit var oosbRecordBed1: Cas1OutOfServiceBedEntity
  lateinit var oosbRecordBed2: Cas1OutOfServiceBedEntity
  lateinit var oosbRecordBed3: Cas1OutOfServiceBedEntity

  @BeforeAll
  fun setup() {
    givenAUser(roles = listOf(CAS1_REPORT_VIEWER)) { userEntity, _ ->
      givenAnOffender { _, _ ->
        val premises = givenAnApprovedPremises(
          name = "ap name",
          qCode = "Q001",
          region = givenAProbationRegion(name = "the region"),
        )

        val bed1 = cas1BedEntityFactory.produceAndPersist {
          withName("bed1")
          withRoom(
            cas1RoomEntityFactory.produceAndPersist {
              withName("room1")
              withPremises(premises)
            },
          )
        }

        val bed2 = cas1BedEntityFactory.produceAndPersist {
          withName("bed2")
          withRoom(
            cas1RoomEntityFactory.produceAndPersist {
              withName("room2")
              withPremises(premises)
            },
          )
        }

        val bed3 = cas1BedEntityFactory.produceAndPersist {
          withName("bed3")
          withRoom(
            cas1RoomEntityFactory.produceAndPersist {
              withName("room3")
              withPremises(premises)
            },
          )
        }

        val bed4 = cas1BedEntityFactory.produceAndPersist {
          withName("bed4")
          withRoom(
            cas1RoomEntityFactory.produceAndPersist {
              withName("room4")
              withPremises(premises)
            },
          )
        }

        oosbRecordBed1 = cas1OutOfServiceBedEntityFactory.produceAndPersist {
          withCreatedAt(OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
          withBed(bed1)
        }.apply {
          this.revisionHistory += cas1OutOfServiceBedRevisionEntityFactory.produceAndPersist {
            withCreatedAt(OffsetDateTime.parse("2020-01-03T10:15:30+01:00").roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
            withCreatedBy(userEntity)
            withReferenceNumber("ref1")
            withOutOfServiceBed(this@apply)
            withStartDate(LocalDate.of(2023, 4, 5))
            withEndDate(LocalDate.of(2023, 7, 8))
            withReason(
              cas1OutOfServiceBedReasonEntityFactory.produceAndPersist {
                withName("Reason1")
              },
            )
            withNotes("Notes on OOSB1 Revision 1")
          }
        }

        oosbRecordBed2 = cas1OutOfServiceBedEntityFactory.produceAndPersist {
          withCreatedAt(OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
          withBed(bed2)
        }.apply {
          this.revisionHistory += cas1OutOfServiceBedRevisionEntityFactory.produceAndPersist {
            withCreatedAt(OffsetDateTime.parse("2020-12-03T10:15:30+01:00").roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
            withCreatedBy(userEntity)
            withReferenceNumber("ref2")
            withOutOfServiceBed(this@apply)
            withStartDate(LocalDate.of(2023, 4, 12))
            withEndDate(LocalDate.of(2023, 7, 5))
            withReason(
              cas1OutOfServiceBedReasonEntityFactory.produceAndPersist {
                withName("Reason2")
              },
            )
            withNotes("Notes on OOSB2 Revision 1")
          }
        }

        oosbRecordBed3 = cas1OutOfServiceBedEntityFactory.produceAndPersist {
          withCreatedAt(OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
          withBed(bed3)
        }.apply {
          this.revisionHistory += cas1OutOfServiceBedRevisionEntityFactory.produceAndPersist {
            withCreatedAt(OffsetDateTime.parse("2020-12-01T14:36:12+01:00").roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
            withCreatedBy(userEntity)
            withReferenceNumber("WORKORDER-2024-12345-EXTENDED-REFERENCE-NUMBER-EXAMPLE")
            withOutOfServiceBed(this@apply)
            withStartDate(LocalDate.of(2023, 4, 1))
            withEndDate(LocalDate.of(2023, 7, 5))
            withReason(
              cas1OutOfServiceBedReasonEntityFactory.produceAndPersist {
                withName("Reason3")
              },
            )
            withNotes("Notes on OOSB3 Revision 1")
          }

          this.cancellation = cas1OutOfServiceBedCancellationEntityFactory.produceAndPersist {
            withCreatedAt(OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
            withOutOfServiceBed(this@apply)
          }
        }

        cas1OutOfServiceBedEntityFactory.produceAndPersist {
          withCreatedAt(OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
          withBed(bed4)
        }.apply {
          this.revisionHistory += cas1OutOfServiceBedRevisionEntityFactory.produceAndPersist {
            withCreatedAt(OffsetDateTime.now().roundNanosToMillisToAccountForLossOfPrecisionInPostgres())
            withCreatedBy(userEntity)
            withOutOfServiceBed(this@apply)
            withStartDate(LocalDate.of(2023, 4, 1))
            withEndDate(LocalDate.of(2023, 7, 5))
            withReason(cas1OutOfServiceBedReasonTestRepository.getReferenceById(Cas1OutOfServiceBedReasonRepository.BED_ON_HOLD_REASON_ID))
          }
        }
      }
    }
  }

  @Test
  fun `Get out-of-service beds report without role`() {
    val (_, jwt) = givenAUser(roles = listOf())

    webTestClient.get()
      .uri("/cas1/reports/${Cas1ReportName.outOfServiceBeds.value}?year=2023&month=4")
      .header("Authorization", "Bearer $jwt")
      .header("X-Service-Name", ServiceName.approvedPremises.value)
      .exchange()
      .expectStatus()
      .isForbidden
  }

  @ParameterizedTest
  @EnumSource(value = UserRole::class, names = ["CAS1_REPORT_VIEWER", "CAS1_MANAGEMENT_REPORTS_VIEWER"], mode = EnumSource.Mode.INCLUDE)
  fun `Get out-of-service beds report without PII`(role: UserRole) {
    val (_, jwt) = givenAUser(roles = listOf(role))
    val startDate = LocalDate.of(2023, 4, 1)
    val endDate = LocalDate.of(2023, 4, 30)

    webTestClient.get()
      .uri("/cas1/reports/${Cas1ReportName.outOfServiceBeds.value}?startDate=$startDate&endDate=$endDate")
      .header("Authorization", "Bearer $jwt")
      .header("X-Service-Name", ServiceName.approvedPremises.value)
      .exchange()
      .expectStatus()
      .isOk
      .expectHeader().valuesMatch(
        "content-disposition",
        """attachment; filename="out-of-service-beds-$startDate-to-$endDate-\d{8}_\d{4}.xlsx"""",
      )
      .expectBody()
      .consumeWith {
        val actual = DataFrame
          .readExcel(it.responseBody!!.inputStream())
          .convertTo<Cas1OutOfServiceBedReportRowWithoutPii>(ExcessiveColumns.Fail)
          .sortBy { row -> row["bedName"] }

        val actualRows = actual.toList()
        assertThat(actualRows).hasSize(3)
        assertThat(actualRows[0].roomName).isEqualTo("room1")
        assertThat(actualRows[0].bedName).isEqualTo("bed1")
        assertThat(actualRows[0].id).isEqualTo(oosbRecordBed1.id.toString())
        assertThat(actualRows[0].workOrderId).isEqualTo("ref1")
        assertThat(actualRows[0].region).isEqualTo("the region")
        assertThat(actualRows[0].ap).isEqualTo("ap name")
        assertThat(actualRows[0].apQCode).isEqualTo("Q001")
        assertThat(actualRows[0].reason).isEqualTo("Reason1")
        assertThat(actualRows[0].startDate).isEqualTo(LocalDate.of(2023, 4, 5))
        assertThat(actualRows[0].endDate).isEqualTo(LocalDate.of(2023, 7, 8))
        assertThat(actualRows[0].lengthDays).isEqualTo(26)
        assertThat(actualRows[0].cancelled).isEqualTo("NO")

        assertThat(actualRows[1].roomName).isEqualTo("room2")
        assertThat(actualRows[1].bedName).isEqualTo("bed2")
        assertThat(actualRows[1].id).isEqualTo(oosbRecordBed2.id.toString())
        assertThat(actualRows[1].workOrderId).isEqualTo("ref2")
        assertThat(actualRows[1].ap).isEqualTo("ap name")
        assertThat(actualRows[1].apQCode).isEqualTo("Q001")
        assertThat(actualRows[1].reason).isEqualTo("Reason2")
        assertThat(actualRows[1].startDate).isEqualTo(LocalDate.of(2023, 4, 12))
        assertThat(actualRows[1].endDate).isEqualTo(LocalDate.of(2023, 7, 5))
        assertThat(actualRows[1].lengthDays).isEqualTo(19)
        assertThat(actualRows[1].cancelled).isEqualTo("NO")

        assertThat(actualRows[2].roomName).isEqualTo("room3")
        assertThat(actualRows[2].bedName).isEqualTo("bed3")
        assertThat(actualRows[2].id).isEqualTo(oosbRecordBed3.id.toString())
        assertThat(actualRows[2].workOrderId).isEqualTo("WORKORDER-2024-12345-EXTENDED-RE")
        assertThat(actualRows[2].ap).isEqualTo("ap name")
        assertThat(actualRows[2].apQCode).isEqualTo("Q001")
        assertThat(actualRows[2].reason).isEqualTo("Reason3")
        assertThat(actualRows[2].startDate).isEqualTo(LocalDate.of(2023, 4, 1))
        assertThat(actualRows[2].endDate).isEqualTo(LocalDate.of(2023, 7, 5))
        assertThat(actualRows[2].lengthDays).isEqualTo(30)
        assertThat(actualRows[2].cancelled).isEqualTo("YES")
      }
  }

  @Test
  fun `Get out-of-service beds report with PII requires report viewer with PII role`() {
    val (_, jwt) = givenAUser(roles = listOf(CAS1_REPORT_VIEWER))

    webTestClient.get()
      .uri("/cas1/reports/${Cas1ReportName.outOfServiceBedsWithPii.value}?year=2023&month=4")
      .header("Authorization", "Bearer $jwt")
      .header("X-Service-Name", ServiceName.approvedPremises.value)
      .exchange()
      .expectStatus()
      .isForbidden()
  }

  @ParameterizedTest
  @EnumSource(value = UserRole::class, names = ["CAS1_REPORT_VIEWER_WITH_PII", "CAS1_MANAGEMENT_REPORTS_VIEWER"], mode = EnumSource.Mode.INCLUDE)
  fun `Get out-of-service beds report with PII`(role: UserRole) {
    val (_, jwt) = givenAUser(roles = listOf(role))
    val startDate = LocalDate.of(2023, 4, 1)
    val endDate = LocalDate.of(2023, 4, 30)

    webTestClient.get()
      .uri("/cas1/reports/${Cas1ReportName.outOfServiceBedsWithPii.value}?startDate=$startDate&endDate=$endDate")
      .header("Authorization", "Bearer $jwt")
      .header("X-Service-Name", ServiceName.approvedPremises.value)
      .exchange()
      .expectStatus()
      .isOk
      .expectHeader().valuesMatch(
        "content-disposition",
        """attachment; filename="out-of-service-beds-with-pii-$startDate-to-$endDate-\d{8}_\d{4}.xlsx"""",
      )
      .expectBody()
      .consumeWith {
        val actual = DataFrame
          .readExcel(it.responseBody!!.inputStream())
          .convertTo<Cas1OutOfServiceBedReportRowWithPii>(ExcessiveColumns.Fail)
          .sortBy { row -> row["bedName"] }

        val actualRows = actual.toList()
        assertThat(actualRows).hasSize(3)
        assertThat(actualRows[0].notes).isEqualTo(
          """Date/Time: Friday 3 January 2020
Reason: Reason1
Notes: Notes on OOSB1 Revision 1""",
        )
        assertThat(actualRows[1].notes).isEqualTo(
          """Date/Time: Thursday 3 December 2020
Reason: Reason2
Notes: Notes on OOSB2 Revision 1""",
        )
        assertThat(actualRows[2].notes).isEqualTo(
          """Date/Time: Tuesday 1 December 2020
Reason: Reason3
Notes: Notes on OOSB3 Revision 1""",
        )
      }
  }
}

data class Cas1OutOfServiceBedReportRowWithoutPii(
  val roomName: String,
  val bedName: String,
  val id: String,
  val workOrderId: String?,
  val region: String,
  val ap: String,
  val apQCode: String,
  val reason: String,
  val startDate: LocalDate,
  val endDate: LocalDate,
  val lengthDays: Int,
  val cancelled: String,
)

data class Cas1OutOfServiceBedReportRowWithPii(
  val roomName: String,
  val bedName: String,
  val id: String,
  val workOrderId: String?,
  val region: String,
  val ap: String,
  val apQCode: String,
  val reason: String,
  val startDate: LocalDate,
  val endDate: LocalDate,
  val lengthDays: Int,
  val notes: String,
  val cancelled: String,
)
