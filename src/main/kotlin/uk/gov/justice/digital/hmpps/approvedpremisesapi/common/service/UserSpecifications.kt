package uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service

import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.CriteriaQuery
import jakarta.persistence.criteria.Predicate
import jakarta.persistence.criteria.Root
import org.springframework.data.jpa.domain.Specification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApArea
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.dto.Cas1CruManagementArea
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ProbationRegionEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualificationAssignmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRoleAssignmentEntity
import java.util.UUID

@SuppressWarnings("LongParameterList")
fun buildUserSpecification(
  qualifications: List<UserQualification>?,
  roles: List<UserRole>?,
  region: UUID?,
  apArea: UUID?,
  cruManagementArea: UUID?,
  nameOrEmail: String?,
): Specification<UserEntity> = Specification { root: Root<UserEntity>, query: CriteriaQuery<*>?, criteriaBuilder: CriteriaBuilder ->
  val predicates = mutableListOf<Predicate>()

  if (qualifications?.isNotEmpty() == true) {
    val userQualifications = root
      .join<UserEntity, MutableList<UserQualificationAssignmentEntity>>(UserEntity::qualifications.name)
      .get<UserQualificationAssignmentEntity>(UserQualificationAssignmentEntity::qualification.name)

    predicates.add(
      criteriaBuilder.and(
        userQualifications.`in`(qualifications),
      ),
    )
  }

  if (roles?.isNotEmpty() == true) {
    val userRoles = root
      .join<UserEntity, MutableList<UserEntity>>(UserEntity::roles.name)
      .get<UserRole>(UserRoleAssignmentEntity::role.name)

    predicates.add(
      criteriaBuilder.and(
        userRoles.`in`(roles),
      ),
    )
  }

  predicates.add(
    criteriaBuilder.and(
      criteriaBuilder.isTrue(root.get("isActive")),
    ),
  )

  if (region != null) {
    val probationRegionID = root.get<ProbationRegionEntity>("probationRegion").get<UUID>("id")

    predicates.add(
      criteriaBuilder.and(
        criteriaBuilder.equal(probationRegionID, region),
      ),
    )
  }

  if (apArea != null) {
    val apAreaID = root.get<ApArea>("apArea").get<UUID>("id")

    predicates.add(
      criteriaBuilder.and(
        criteriaBuilder.equal(apAreaID, apArea),
      ),
    )
  }

  if (cruManagementArea != null) {
    val cruManagementAreaId = root.get<Cas1CruManagementArea>("cruManagementArea").get<UUID>("id")

    predicates.add(
      criteriaBuilder.and(
        criteriaBuilder.equal(cruManagementAreaId, cruManagementArea),
      ),
    )
  }

  if (nameOrEmail != null) {
    val pattern = "%${nameOrEmail.lowercase()}%"
    predicates.add(
      criteriaBuilder.and(
        criteriaBuilder.or(
          criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), pattern),
          criteriaBuilder.like(criteriaBuilder.lower(root.get("email")), pattern),
        ),
      ),
    )
  }

  query?.distinct(true)
  criteriaBuilder.and(*predicates.toTypedArray())
}
