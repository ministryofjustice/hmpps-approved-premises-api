# Reference Data

<details>
<summary>Regenerating this document</summary>

Use the
[`reference-data-documentation` skill](../../.github/skills/reference-data-documentation/SKILL.md)
to regenerate this document from `@ReferenceDataDocumentation` annotations and
the annotated declarations' KDoc. No generator script is required.

### Sample prompt

```text
Use the reference-data-documentation skill to regenerate
doc/data-dictionary/reference-data.md from the current local Kotlin annotations
and KDoc. Follow .github/skills/reference-data-documentation/SKILL.md if the skill
is not available by name. Change only the Markdown and report metadata gaps.
```

Repository instructions require the skill when annotated declarations or their
documented behaviour change. Regeneration is agent-driven, not an automatic build
check; the skill includes coverage, metadata and link checks.

</details>

Reference data used or provided by the CAS API. Source values identify database tables (`db table: <table_name>`), code-defined data (`in code: <class>`), or upstream APIs (`upstream api: <API name>`).

- **Internal only**: `Yes` means not directly exposed by a reference-data endpoint, even if derived values reach other API responses; `No` means returned by one or more reference-data endpoints. This follows `internalOnly`, which defaults to `false`.
- **Used by**: CAS UIs that actively use the data, directly or indirectly as described in each section

Upstream descriptions use `upstreamApiName` and `upstreamApiPath` to show
which API and path CAS calls. These paths are not CAS reference-data endpoints.

Database tables are maintained by the mechanisms listed for each source below. These tables are not written by the CAS API.

To retrieve the reference data table contents, use '/script/export_reference_data'

| Source | Internal only | Used by |
| --- | --- | --- |
| [db table: ap_areas](#ap_areas) | No | cas1 |
| [db table: approved_premises](#approved_premises) | No | cas1 |
| [db table: cancellation_reasons](#cancellation_reasons) | No | cas1, cas3 |
| [db table: cas1_characteristics](#cas1_characteristics) | No | cas1 |
| [db table: cas1_cru_management_areas](#cas1_cru_management_areas) | No | cas1 |
| [db table: cas1_out_of_service_bed_reasons](#cas1_out_of_service_bed_reasons) | No | cas1 |
| [db table: cas1_premises_base](#cas1_premises_base) | No | cas1 |
| [db table: cas3_bedspace_characteristics](#cas3_bedspace_characteristics) | No | cas3 |
| [db table: cas3_premises_characteristics](#cas3_premises_characteristics) | No | cas3 |
| [db table: cas3_void_bedspace_reasons](#cas3_void_bedspace_reasons) | No | cas3 |
| [db table: departure_reasons](#departure_reasons) | No | cas1, cas3 |
| [db table: local_authority_areas](#local_authority_areas) | No | cas3 |
| [db table: move_on_categories](#move_on_categories) | No | cas1, cas3 |
| [db table: non_arrival_reasons](#non_arrival_reasons) | No | cas1 |
| [db table: offender_management_units](#offender_management_units) | Yes | cas2-hdc |
| [db table: postcode_districts](#postcode_districts) | Yes | cas1 |
| [db table: probation_area_probation_region_mappings](#probation_area_probation_region_mappings) | Yes | cas1, cas3 |
| [db table: probation_delivery_units](#probation_delivery_units) | No | cas3 |
| [db table: probation_regions](#probation_regions) | No | cas1, cas3 |
| [db table: referral_rejection_reasons](#referral_rejection_reasons) | No | cas3 |
| [in code: Cas2AssessmentStatus](#cas2assessmentstatus) | No | cas2, cas2-hdc |
| [in code: Cas2AssessmentStatusDetail](#cas2assessmentstatusdetail) | No | cas2, cas2-hdc |
| [in code: TierService#getAvailableTiersV3](#tierservicegetavailabletiersv3) | No | cas1 |
| [upstream api: GOV.UK Bank Holidays](#govuk-bank-holidays) | Yes | cas1, cas3 |
| [upstream api: Prison Register](#prison-register) | Yes | cas2-hdc |

## Deprecated reference data

| Source | Internal only | Used by |
| --- | --- | --- |
| [db table: destination_providers](#destination_providers) | No | - |

## Reference data details

UI usage includes direct and indirect use: ✓ means active use; ✗ means no active use found.

### ap_areas

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`ApAreaEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/ApAreaEntity.kt).

Geographic groupings for CAS1.

Every CAS1 user ([`UserEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/UserEntity.kt)) is automatically assigned an AP area based on their geographical region (see `Cas1ApAreaMappingService`).

**GET endpoint:** `/reference-data/ap-areas`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `London (identifier: LON)`; `Midlands (identifier: Mids)`; `North East (identifier: NE)`; `North West (identifier: NW)`; `South East & Eastern (identifier: SEE)`; `South West & South Central (identifier: SWSC)`; `Wales (identifier: Wales)`.

### approved_premises

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`ApprovedPremisesEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/Cas1PremisesBaseEntity.kt).

Provides information about a CAS1 Premises and its rooms.

Both the premises and rooms have characteristics that are used when creating space bookings to ensure there is availability for the booking's requirements.

The data in this table is mastered by the Approved Premises Site Surveys, which can be loaded into the tables using the following seed jobs:

- [`Cas1SeedPremisesFromSiteSurveyXlsxJob`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/seed/Cas1SeedPremisesFromSiteSurveyXlsxJob.kt)
- [`Cas1SeedRoomsFromSiteSurveyXlsxJob`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/seed/Cas1SeedRoomsFromSiteSurveyXlsxJob.kt)

For historic reasons some information is provided via the base table `cas1_premises_base`; ideally we'd merge these two tables into one.

CAS3 premises data isn't considered reference data because it is actively managed by users via the API. No CAS2 premises data is maintained.

**GET endpoints:** `/cas1/premises/{premisesId}` and `/cas1/premises/summary`.

**Mastered by:** Approved Premises Team (Site Surveys).
**Populated by:** Seed job: cas1_import_site_survey_premises; Seed job: cas1_import_site_survey_rooms.

### cancellation_reasons

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`CancellationReasonEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/CancellationReasonEntity.kt).

Reasons for cancelling CAS1 space bookings and CAS3 bookings.

Ideally, CAS1 and CAS3 would have separate reasons.

**GET endpoint:** `/reference-data/cancellation-reasons`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `AP has appealed placement`; `Other alternative accommodation provided (e.g. friends or family)`.

### cas1_characteristics

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`Cas1CharacteristicEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/Cas1CharacteristicEntity.kt).

Describes a feature that a CAS1 premises or room may have. Used when determining availability when creating a space booking.

**GET endpoint:** `/reference-data/characteristics`.

**Mastered by:** CAS1 Business Unit (via Site Surveys).
**Populated by:** Flyway; Seed job: characteristics.
**Examples:** `hasLift`; `hasSmokeDetector`.

### cas1_cru_management_areas

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`Cas1CruManagementAreaEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/Cas1CruManagementAreaEntity.kt).

When an application is submitted it will be assigned to a CRU Management Area. This will then be used to determine which CRU Members should manage assessment and matching for the application.

Whilst similar to [`ApAreaEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/ApAreaEntity.kt), CRU Management Areas are not neccessarily tied to geographical regions

**GET endpoint:** `/cas1/reference-data/cru-management-areas`.

**Mastered by:** CAS.
**Populated by:** Flyway; Seed job: approved_premises_cru_management_areas.
**Examples:** `Midlands`; `London`; `Women's APs`.

### cas1_out_of_service_bed_reasons

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`Cas1OutOfServiceBedReasonEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/Cas1OutOfServiceBedReasonEntity.kt).

Reasons for taking a CAS1 bed out of service.

**GET endpoint:** `/cas1/reference-data/out-of-service-bed-reasons`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `Planned FM works required`; `Flood / Fire requiring FM repair`.

### cas1_premises_base

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`Cas1PremisesBaseEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/Cas1PremisesBaseEntity.kt).

Base table for CAS1 premises info. More information is provided by `approved_premises`.

**GET endpoints:** `/cas1/premises/{premisesId}` and `/cas1/premises/summary`.

**Mastered by:** Approved Premises Team (Site Surveys).
**Populated by:** Seed job: cas1_import_site_survey_premises; Seed job: cas1_import_site_survey_rooms.

### cas3_bedspace_characteristics

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`Cas3BedspaceCharacteristicEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas3/jpa/entity/Cas3BedspaceCharacteristicEntity.kt).

Features of individual CAS3 bedspaces used in management and search.

**GET endpoint:** `/cas3/reference-data?type=BEDSPACE_CHARACTERISTICS`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `hasSharedKitchen`; `isGroundFloor`.

### cas3_premises_characteristics

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`Cas3PremisesCharacteristicEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas3/jpa/entity/Cas3PremisesCharacteristicEntity.kt).

Features of CAS3 properties used in management and search.

**GET endpoint:** `/cas3/reference-data?type=PREMISES_CHARACTERISTICS`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `isSchoolNearBy`; `hasSharedEntrance`.

### cas3_void_bedspace_reasons

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`Cas3VoidBedspaceReasonEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas3/jpa/entity/Cas3VoidBedspaceReasonEntity.kt).

Reasons for marking a CAS3 bedspace as void.

**GET endpoints:** `/cas3/reference-data?type=VOID_BEDSPACE_REASONS` and `/reference-data/lost-bed-reasons` (deprecated).

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `Needle sweep`; `Deep clean`.

### departure_reasons

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`DepartureReasonEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/DepartureReasonEntity.kt).

Reasons why a resident departed their accommodation.

**GET endpoints:** `/reference-data/departure-reasons` and `/cas1/reference-data/departure-reasons`.

**Mastered by:** CAS, aligned with NDelius Codes.
**Populated by:** Flyway.
**Examples:** `Curfew`; `Bed Withdrawn – Person on probation no longer in property`.

### destination_providers

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`DestinationProviderEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/DestinationProviderEntity.kt).

Legacy list of accommodation providers associated with departures.

**GET endpoint:** `/reference-data/destination-providers`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Lifecycle:** Deprecated.

### local_authority_areas

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`LocalAuthorityAreaEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas3/jpa/entity/LocalAuthorityAreaEntity.kt).

Council areas used when recording CAS3 premises and referrals.

**GET endpoint:** `/reference-data/local-authority-areas`.

**Mastered by:** Not documented.
**Populated by:** Flyway.
**Examples:** `Allerdale`; `Amber Valley`.

### move_on_categories

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`MoveOnCategoryEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/MoveOnCategoryEntity.kt).

Categories describing where a resident moved after departure.

**GET endpoints:** `/reference-data/move-on-categories` and `/cas1/reference-data/move-on-categories`.

**Mastered by:** CAS, aligned with NDelius Codes.
**Populated by:** Flyway.
**Examples:** `Homeless – rough sleeping`; `CAS2`.

### non_arrival_reasons

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`NonArrivalReasonEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/NonArrivalReasonEntity.kt).

Reasons for a resident not arriving as planned.

**GET endpoints:** `/cas1/reference-data/non-arrival-reasons` and `/reference-data/non-arrival-reasons` (deprecated).

**Mastered by:** CAS, aligned with NDelius Codes.
**Populated by:** Flyway.
**Examples:** `Parole release not granted`; `Failed to arrive as planned`.

### offender_management_units

**Used by:**
- ✗ cas1
- ✗ cas2
- ✓ cas2-hdc
- ✗ cas3

**Entity:** [`OffenderManagementUnitEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas2hdc/jpa/entity/OffenderManagementUnitEntity.kt).

Used by CAS2 HDC transformers and `Cas2HdcEmailService` to look up prison names and OMU email addresses by prison code. Names and email addresses are returned in application and submission details.

**GET endpoint(s):** Not returned by a reference-data endpoint.

**Mastered by:** Not documented.
**Populated by:** Seed job: short_term_accommodation_create_omus.
**Examples:** `ASI - Ashfield (HMP)`; `FEI - Fosse Way (HMP)`.
**Internal consumers:** `CAS2 HDC transformers`, `Cas2HdcEmailService`.

### postcode_districts

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Entity:** [`PostCodeDistrictEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/entity/PostCodeDistrictEntity.kt).

Used by `Cas1PlacementRequirementsService`, `Cas1PremisesSearchService` and CAS1 seed jobs for postcode lookups and distance-based search. Distances are returned in CAS1 space search results.

**GET endpoint(s):** Not returned by a reference-data endpoint.

**Mastered by:** Not documented.
**Populated by:** Flyway.
**Internal consumers:** `Cas1PlacementRequirementsService`, `Cas1PremisesSearchService`, `CAS1 seed jobs`.

### probation_area_probation_region_mappings

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`ProbationAreaProbationRegionMappingEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/ProbationAreaProbationRegionMappingEntity.kt).

Used by `UserService` to resolve a Delius probation area (provided when retrieving a user) to a CAS probation region. The derived region (and CAS1 AP area) is returned in user profiles.

**GET endpoint(s):** Not returned by a reference-data endpoint.

**Mastered by:** CAS, but aligned with NDelius probationa reas.
**Populated by:** Flyway.
**Examples:** `N53 -> 0544d95a-f6bb-43f8-9be7-aae66e3bf244`.
**Internal consumers:** `UserService`.

### probation_delivery_units

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`ProbationDeliveryUnitEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas3/jpa/entity/ProbationDeliveryUnitEntity.kt).

Local probation units within a probation region. These currently map to NDelius Team Boroughs, although this mapping isn't guaranteed in the future.

**GET endpoint:** `/reference-data/probation-delivery-units`.

**Mastered by:** CAS, aligned with NDelius Borough Codes.
**Populated by:** Flyway.
**Examples:** `Norfolk -> N56NOSU`.

### probation_regions

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`ProbationRegionEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/entity/ProbationRegionEntity.kt).

Probation regions used to group staff, referrals and premises (e.g. North East, South West South Central).

**GET endpoint:** `/reference-data/probation-regions`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `North West -> N51`.

### referral_rejection_reasons

**Used by:**
- ✗ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Entity:** [`ReferralRejectionReasonEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas3/jpa/entity/ReferralRejectionReasonEntity.kt).

Reasons for rejecting a CAS3 referral.

**GET endpoint:** `/reference-data/referral-rejection-reasons`.

**Mastered by:** CAS.
**Populated by:** Flyway.
**Examples:** `Not enough time on their licence`; `CAS2 alternative accommodation provided`.

### Cas2AssessmentStatus

**Used by:**
- ✗ cas1
- ✓ cas2
- ✓ cas2-hdc
- ✗ cas3

**Declaration:** [`Cas2AssessmentStatus`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas2/model/Cas2AssessmentStatus.kt).

Defines all assessment statuses that can be set by assessors for a CAS2 application

These are mastered 'in memory'. The IDs defined in this structure are then persisted in [`Cas2StatusUpdateEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas2hdc/jpa/entity/StatusUpdateEntity.kt)

**GET endpoints:** `/cas2/reference-data/application-status` and `/cas2-hdc/reference-data/application-status`.

**Mastered by:** CAS.
**Examples:** `More information requested`; `Awaiting decision`.

### Cas2AssessmentStatusDetail

**Used by:**
- ✗ cas1
- ✓ cas2
- ✓ cas2-hdc
- ✗ cas3

**Declaration:** [`Cas2AssessmentStatusDetail`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas2/model/Cas2AssessmentStatusDetail.kt).

Defines all assessment sub-statuses that can be set by assessors for a CAS2 application

These are mastered 'in memory'. The IDs defined in this structure are then persisted in [`Cas2StatusUpdateDetailEntity`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas2hdc/jpa/entity/StatusUpdateDetailEntity.kt)

Some entries are only applicable to cas2 and/or cas-hdc

**GET endpoints:** `/cas2/reference-data/application-status` and `/cas2-hdc/reference-data/application-status`.

**Mastered by:** CAS.
**Examples:** `More information requested -> Personal information`; `More information requested -> Applicant details`.

### TierService#getAvailableTiersV3

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✗ cas3

**Declaration:** [`TierService#getAvailableTiersV3`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/common/service/TierService.kt).

Available v3 tier values used to filter the CAS1 CRU dashboard.

**GET endpoint:** `/reference-data/tiers`.

**Mastered by:** Tier Service.
**Populated by:** TierV3Score.
**Examples:** `A`; `B`; `MISSING`.

### GOV.UK Bank Holidays

**Used by:**
- ✓ cas1
- ✗ cas2
- ✗ cas2-hdc
- ✓ cas3

**Client method:** [`GovUKBankHolidaysApiClient.getUKBankHolidays`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/client/GovUKBankHolidaysApiClient.kt).

Fetches UK bank holiday dates from the GOV.UK Bank Holidays API at
`/bank-holidays.json` for CAS1 and CAS3 working-day calculations.

**GET endpoint(s):** Not returned by a reference-data endpoint.

**Mastered by:** Gov UK Bank Holiday.
**Cache:** `ukBankHolidaysCache`.
**Internal consumers:** `WorkingDayService`.

### Prison Register

**Used by:**
- ✗ cas1
- ✗ cas2
- ✓ cas2-hdc
- ✗ cas3

**Client method:** [`PrisonRegisterClient.getPrisonById`](https://github.com/ministryofjustice/hmpps-approved-premises-api/blob/main/src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/client/PrisonRegisterClient.kt).

Fetches prison details from the Prison Register API at `/prisons/id/{prisonId}`
so CAS2 HDC can resolve prison names.

**GET endpoint(s):** Not returned by a reference-data endpoint.

**Mastered by:** Prison Register API.
**Cache:** `prisonsCache`.
**Internal consumers:** `PrisonNameService`.
