package uk.gov.justice.digital.hmpps.approvedpremisesapi.unit.util

import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserQualificationAssignmentEntityFactory
import uk.gov.justice.digital.hmpps.approvedpremisesapi.factory.UserRoleAssignmentEntityFactory

fun UserEntity.addRoleForUnitTest(role: UserRole) = apply {
  this.roles += UserRoleAssignmentEntityFactory()
    .withRole(role)
    .withUser(this)
    .produce()
}

fun UserEntity.addQualificationForUnitTest(qualification: UserQualification) = apply {
  this.qualifications += UserQualificationAssignmentEntityFactory()
    .withQualification(qualification)
    .withUser(this)
    .produce()
}
