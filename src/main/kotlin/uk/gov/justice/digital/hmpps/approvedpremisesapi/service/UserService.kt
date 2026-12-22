package uk.gov.justice.digital.hmpps.approvedpremisesapi.service

import org.slf4j.LoggerFactory
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ApprovedPremisesUserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ServiceName
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.SortDirection
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.UserSortField
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CruManagementAreaEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.entity.Cas1CruManagementAreaRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas1.service.Cas1ApAreaMappingService
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ProbationDeliveryUnitEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ProbationDeliveryUnitRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ApDeliusContextApiClient
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.ClientResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.deliuscontext.StaffDetail
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.controller.PaginationMetadata
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ProbationAreaProbationRegionMappingRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.ProbationRegionEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserPermission
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualificationAssignmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserQualificationAssignmentRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRole
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRoleAssignmentEntity
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.entity.UserRoleAssignmentRepository
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.problem.InternalServerErrorProblem
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.AuthorisableActionResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.results.CasSimpleResult
import uk.gov.justice.digital.hmpps.approvedpremisesapi.common.service.buildUserSpecification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.getMetadata
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.getPageable
import java.time.OffsetDateTime
import java.util.UUID
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.UserQualification as APIUserQualification
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.UserQualification as ApiUserQualification

@Service
class UserService(
  private val requestContextService: RequestContextService,
  private val httpAuthService: HttpAuthService,
  private val offenderService: OffenderService,
  private val userRepository: UserRepository,
  private val userRoleAssignmentRepository: UserRoleAssignmentRepository,
  private val userQualificationAssignmentRepository: UserQualificationAssignmentRepository,
  private val probationAreaProbationRegionMappingRepository: ProbationAreaProbationRegionMappingRepository,
  private val cas1ApAreaMappingService: Cas1ApAreaMappingService,
  private val probationDeliveryUnitRepository: ProbationDeliveryUnitRepository,
  private val apDeliusContextApiClient: ApDeliusContextApiClient,
  private val cas1CruManagementAreaRepository: Cas1CruManagementAreaRepository,
  private val environmentService: EnvironmentService,
) {
  private val log = LoggerFactory.getLogger(this::class.java)

  fun findByIdOrNull(id: UUID) = userRepository.findByIdOrNull(id)

  fun getUsersByPartialName(name: String): List<UserEntity> = userRepository.findByNameContainingIgnoreCase(name)
  fun getDeliusUserNameForRequest() = httpAuthService.getDeliusPrincipalOrThrow().name

  fun getUserForRequest(): UserEntity {
    val username = getDeliusUserNameForRequest()
    val user = when (val result = getExistingUserOrCreate(username)) {
      GetUserResponse.StaffRecordNotFound -> throw InternalServerErrorProblem("Could not find staff record for user $username")
      is GetUserResponse.StaffProbationRegionNotSupported -> throw InternalServerErrorProblem("Probation region '${result.unsupportedRegionId}' not supported for user '$username'")
      is GetUserResponse.Success -> result.user
    }
    ensureCas3UserHasCas3ReferrerRole(user)

    return user
  }

  fun getUserForProfile(username: String): GetUserResponse {
    val userResponse = getExistingUserOrCreate(username)
    if (userResponse is GetUserResponse.Success) {
      ensureCas3UserHasCas3ReferrerRole(userResponse.user)
    }
    return userResponse
  }

  fun getDeliusUserNameForRequestOrNull(): String? = httpAuthService.getDeliusPrincipalOrNull()?.name

  fun getUserForRequestOrNull(): UserEntity? {
    val username = getDeliusUserNameForRequestOrNull() ?: return null

    return userRepository.findByDeliusUsername(username.uppercase())
  }

  fun getUserForRequestVersionInfo(): UserVersionInfo? {
    return httpAuthService.getDeliusPrincipalOrNull()?.let { deliusPrincipal ->
      val roleAssignments = userRepository.findRoleAssignmentByUsername(deliusPrincipal.name.uppercase())
      if (roleAssignments.isEmpty()) {
        return null
      }

      val userId = roleAssignments.first().userId
      val roles = roleAssignments
        .filter { it.roleName != null }
        .map { UserRole.valueOf(it.roleName!!) }

      return UserVersionInfo(
        userId = userId,
        version = UserEntity.getVersionHashCode(roles, environmentService),
      )
    }
  }

  data class UserVersionInfo(
    val userId: UUID,
    val version: Int,
  )

  fun getUsers(
    qualifications: List<UserQualification>?,
    roles: List<UserRole>?,
    sortBy: UserSortField?,
    sortDirection: SortDirection?,
    page: Int?,
    region: UUID?,
    apArea: UUID?,
    cruManagementAreaId: UUID?,
    nameOrEmail: String?,
  ): Pair<List<UserEntity>, PaginationMetadata?> {
    val pageable = getPageable(sortBy?.value ?: "name", sortDirection, page)

    val userSpecification = buildUserSpecification(
      qualifications,
      roles,
      region,
      apArea,
      cruManagementAreaId,
      nameOrEmail,
    )

    return if (pageable == null) {
      val users = userRepository.findAll(userSpecification, Sort.by(Sort.Direction.ASC, "name"))
      val metadata = null
      Pair(users, metadata)
    } else {
      val response = userRepository.findAll(userSpecification, pageable)
      val users = response.content
      val metadata = getMetadata(response, page)
      Pair(users, metadata)
    }
  }

  private fun ensureCas3UserHasCas3ReferrerRole(user: UserEntity) {
    val serviceForRequest = requestContextService.getServiceForRequest()
    if ((serviceForRequest == ServiceName.temporaryAccommodation) &&
      (!user.hasAnyRole(*UserRole.getAllRolesForService(ServiceName.temporaryAccommodation).toTypedArray()))
    ) {
      user.roles += userRoleAssignmentRepository.save(
        UserRoleAssignmentEntity(
          id = UUID.randomUUID(),
          user = user,
          role = UserRole.CAS3_REFERRER,
        ),
      )
    }
  }

  fun getAllocatableUsersForAllocationType(
    crn: String,
    qualifications: List<UserQualification>,
    permission: UserPermission,
  ): List<UserEntity> {
    val userQualifications = mutableListOf<UserQualification>()
    userQualifications.addAll(qualifications)

    if (offenderService.isLao(crn)) {
      userQualifications.add(UserQualification.LAO)
    }

    val requiredRole = UserRole.getAllRolesForPermission(permission)

    var users = userRepository.findActiveUsersWithAtLeastOneRole(requiredRole)

    userQualifications.forEach { qualification ->
      users = users.filter { it.hasQualification(qualification) }
    }

    return users
  }

  fun deleteUser(id: UUID) {
    val user = userRepository.findByIdOrNull(id) ?: return
    user.isActive = false
    userRepository.save(user)
  }
  fun updateUser(
    id: UUID,
    roles: List<ApprovedPremisesUserRole>,
    qualifications: List<APIUserQualification>,
    cruManagementAreaOverrideId: UUID?,
  ): CasResult<UserEntity> {
    val user = userRepository.findByIdOrNull(id) ?: return CasResult.NotFound(
      entityType = "User",
      id = id.toString(),
    )

    user.isActive = true

    val cruManagementAreaOverride = cruManagementAreaOverrideId?.let {
      cas1CruManagementAreaRepository.findByIdOrNull(cruManagementAreaOverrideId)
        ?: return CasResult.NotFound(entityType = "Cas1CruManagementArea", id = cruManagementAreaOverrideId.toString())
    }
    updateCruManagementOverride(user, cruManagementAreaOverride)

    userRepository.save(user)

    updateUserRolesAndQualificationsForUser(
      user = user,
      roles = roles,
      qualifications = qualifications,
    )

    return CasResult.Success(user)
  }

  fun updateCruManagementOverride(
    user: UserEntity,
    override: Cas1CruManagementAreaEntity?,
  ) {
    if (override != null) {
      user.cruManagementArea = override
      user.cruManagementAreaOverride = override
    } else {
      user.cruManagementArea = user.apArea!!.defaultCruManagementArea
      user.cruManagementAreaOverride = null
    }

    userRepository.save(user)
  }

  private fun updateUserRolesAndQualificationsForUser(
    user: UserEntity,
    roles: List<ApprovedPremisesUserRole>,
    qualifications: List<APIUserQualification>,
  ) {
    clearQualifications(user)
    clearRolesForService(user, ServiceName.approvedPremises)

    roles.forEach {
      this.addRoleToUser(user, UserRole.valueOf(it))
    }

    qualifications.forEach {
      this.addQualificationToUser(user, transformQualifications(it))
    }
  }

  fun updateUserFromDelius(
    id: UUID,
    forService: ServiceName? = null,
  ): CasResult<GetUserResponse> {
    val user = userRepository.findByIdOrNull(id) ?: return CasResult.NotFound(entityType = "User", id = id.toString())
    return CasResult.Success(updateUserFromDelius(user, forService))
  }

  fun updateUserFromDelius(
    user: UserEntity,
    forService: ServiceName? = null,
  ) = when (val clientResult = apDeliusContextApiClient.getStaffDetail(user.deliusUsername)) {
    is ClientResult.Failure.StatusCode -> {
      if (clientResult.status == HttpStatus.NOT_FOUND) {
        GetUserResponse.StaffRecordNotFound
      } else {
        clientResult.throwException()
      }
    }

    is ClientResult.Failure -> clientResult.throwException()
    is ClientResult.Success -> {
      val staffDetail = clientResult.body
      GetUserResponse.Success(updateUserEntity(user, staffDetail, forService, user.deliusUsername))
    }
  }

  @SuppressWarnings("TooGenericExceptionThrown")
  fun updateUserPduById(id: UUID): AuthorisableActionResult<UserEntity> {
    val user = userRepository.findByIdOrNull(id) ?: return AuthorisableActionResult.NotFound()

    val deliusUser =
      when (val staffUserDetailsResponse = apDeliusContextApiClient.getStaffDetail(user.deliusUsername)) {
        is ClientResult.Success -> staffUserDetailsResponse.body
        is ClientResult.Failure -> staffUserDetailsResponse.throwException()
      }

    when (val pduResult = findDeliusUserLastPdu(deliusUser)) {
      is CasSimpleResult.Failure -> {
        throw Exception(pduResult.message)
      }

      is CasSimpleResult.Success -> {
        if (user.probationDeliveryUnit?.id != pduResult.value.id) {
          user.probationDeliveryUnit = pduResult.value
          userRepository.save(user)
        }
      }
    }

    return AuthorisableActionResult.Success(user)
  }

  fun updateUserEntity(
    user: UserEntity,
    staffDetail: StaffDetail,
    forService: ServiceName?,
    username: String,
  ): UserEntity {
    user.name = staffDetail.name.deliusName()
    user.email = staffDetail.email
    user.telephoneNumber = staffDetail.telephoneNumber
    user.deliusStaffCode = staffDetail.code
    user.teamCodes = staffDetail.teamCodes()

    staffDetail.probationArea.let { probationArea ->
      findProbationRegionFromArea(probationArea.code)?.let { probationRegion ->
        if (user.probationRegion.id != probationRegion.id) {
          log.info("Updating user probation region with probation area code ${probationArea.code} to ${probationRegion.name} for the user $username.")
        }
        user.probationRegion = probationRegion
      }
    }

    val pduResult = findDeliusUserLastPdu(staffDetail)
    if (pduResult is CasSimpleResult.Success) {
      user.probationDeliveryUnit = pduResult.value
    }

    if (forService == null || forService == ServiceName.approvedPremises) {
      val apArea = cas1ApAreaMappingService.determineApArea(user.probationRegion, staffDetail.teamCodes(), username)
      user.apArea = apArea
      if (user.cruManagementAreaOverride == null) {
        user.cruManagementArea = apArea.defaultCruManagementArea
      }
    }

    return userRepository.save(user)
  }

  @SuppressWarnings("TooGenericExceptionThrown")
  fun getExistingUserOrCreate(username: String): GetUserResponse {
    val normalisedUsername = username.uppercase()

    val existingUser = userRepository.findByDeliusUsername(normalisedUsername)
    if (existingUser != null) return GetUserResponse.Success(existingUser)

    val staffUserDetailsResponse = apDeliusContextApiClient.getStaffDetail(normalisedUsername)

    val staffUserDetails = when (staffUserDetailsResponse) {
      is ClientResult.Success -> staffUserDetailsResponse.body
      is ClientResult.Failure.StatusCode -> {
        if (staffUserDetailsResponse.status == HttpStatus.NOT_FOUND) {
          return GetUserResponse.StaffRecordNotFound
        } else {
          staffUserDetailsResponse.throwException()
        }
      }

      is ClientResult.Failure -> staffUserDetailsResponse.throwException()
    }

    val staffProbationRegion = findProbationRegionFromArea(staffUserDetails.probationArea.code)

    if (staffProbationRegion == null) {
      return GetUserResponse.StaffProbationRegionNotSupported(staffUserDetails.probationArea.code)
    }

    val pduResult = findDeliusUserLastPdu(staffUserDetails)

    val apArea = cas1ApAreaMappingService.determineApArea(staffProbationRegion, staffUserDetails, normalisedUsername)

    val savedUser = userRepository.save(
      UserEntity(
        id = UUID.randomUUID(),
        name = staffUserDetails.name.deliusName(),
        deliusUsername = normalisedUsername,
        deliusStaffCode = staffUserDetails.code,
        email = staffUserDetails.email,
        telephoneNumber = staffUserDetails.telephoneNumber,
        applications = mutableListOf(),
        roles = mutableListOf(),
        qualifications = mutableListOf(),
        probationRegion = staffProbationRegion,
        probationDeliveryUnit = when (pduResult) {
          is CasSimpleResult.Failure -> null
          is CasSimpleResult.Success -> pduResult.value
        },
        isActive = true,
        apArea = apArea,
        cruManagementArea = apArea.defaultCruManagementArea,
        cruManagementAreaOverride = null,
        teamCodes = staffUserDetails.teamCodes(),
        createdAt = OffsetDateTime.now(),
        updatedAt = null,
      ),
    )
    return GetUserResponse.Success(savedUser, createdOnGet = true)
  }

  private fun findProbationRegionFromArea(code: String): ProbationRegionEntity? = probationAreaProbationRegionMappingRepository
    .findByProbationAreaDeliusCode(code)?.probationRegion

  private fun findDeliusUserLastPdu(staffDetail: StaffDetail): CasSimpleResult<ProbationDeliveryUnitEntity> {
    val activeTeamsNewestFirst = staffDetail.activeTeamsNewestFirst()
    activeTeamsNewestFirst.forEach { team ->
      val pdu =
        team.borough?.let { probationDeliveryUnitRepository.findByDeliusCode(it.code) }

      if (pdu != null) {
        return CasSimpleResult.Success(pdu)
      }
    }

    val teamsToLog = activeTeamsNewestFirst.joinToString(",") {
      " ${it.name} (${it.code}) with borough ${it.borough?.description} (${it.borough?.code})"
    }

    return CasSimpleResult.Failure(
      "PDU could not be determined for user ${staffDetail.username}. " +
        "Considered ${activeTeamsNewestFirst.size} teams$teamsToLog",
    )
  }

  fun addRoleToUser(user: UserEntity, role: UserRole) {
    if (user.hasRole(role)) return

    user.roles.add(
      userRoleAssignmentRepository.save(
        UserRoleAssignmentEntity(
          id = UUID.randomUUID(),
          user = user,
          role = role,
        ),
      ),
    )
  }

  fun removeRoleFromUser(user: UserEntity, role: UserRole) {
    user.roles.filter { it.role == role }.forEach { roleAssignment ->
      user.roles.remove(roleAssignment)
      userRoleAssignmentRepository.delete(roleAssignment)
    }
  }

  fun addQualificationToUser(user: UserEntity, qualification: UserQualification) {
    if (user.hasQualification(qualification)) return

    user.qualifications.add(
      userQualificationAssignmentRepository.save(
        UserQualificationAssignmentEntity(
          id = UUID.randomUUID(),
          user = user,
          qualification = qualification,
        ),
      ),
    )
  }

  fun clearRolesForService(user: UserEntity, service: ServiceName) {
    val rolesToClear = UserRole.getAllRolesForService(service)
    user.roles.filter { rolesToClear.contains(it.role) }.forEach {
      userRoleAssignmentRepository.delete(it)
      user.roles.remove(it)
    }
  }

  fun clearQualifications(user: UserEntity) {
    userQualificationAssignmentRepository.deleteAllById(user.qualifications.map(UserQualificationAssignmentEntity::id))
    user.qualifications.clear()
  }

  sealed interface GetUserResponse {
    data object StaffRecordNotFound : GetUserResponse

    /**
     * Note that this response type is only returned when creating a User.
     * We should consider introducing an UpdateUserResponse type that doesn't include this error
     * (or, actually returning this error on updates if a probation region can't be resolved)
     */
    data class StaffProbationRegionNotSupported(val unsupportedRegionId: String) : GetUserResponse
    data class Success(val user: UserEntity, val createdOnGet: Boolean = false) : GetUserResponse
  }

  private fun transformQualifications(qualification: ApiUserQualification): UserQualification = when (qualification) {
    ApiUserQualification.emergency -> UserQualification.EMERGENCY
    ApiUserQualification.esap -> UserQualification.ESAP
    ApiUserQualification.lao -> UserQualification.LAO
    ApiUserQualification.pipe -> UserQualification.PIPE
    ApiUserQualification.mentalHealthSpecialist -> UserQualification.MENTAL_HEALTH_SPECIALIST
    ApiUserQualification.recoveryFocused -> UserQualification.RECOVERY_FOCUSED
  }
}
