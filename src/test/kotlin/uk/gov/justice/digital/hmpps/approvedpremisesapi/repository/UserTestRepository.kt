package uk.gov.justice.digital.hmpps.approvedpremisesapi.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualificationAssignmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRoleAssignmentEntity
import java.util.UUID

@Repository
interface UserTestRepository : JpaRepository<UserEntity, UUID> {
  fun findByDeliusUsername(deliusUsername: String): UserEntity?
}

@Repository
interface UserRoleAssignmentTestRepository : JpaRepository<UserRoleAssignmentEntity, UUID>

@Repository
interface UserQualificationAssignmentTestRepository : JpaRepository<UserQualificationAssignmentEntity, UUID>
