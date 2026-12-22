package uk.gov.justice.digital.hmpps.approvedpremisesapi.transformer

import org.springframework.stereotype.Component
import uk.gov.justice.digital.hmpps.approvedpremisesapi.api.model.ReferralRejectionReason
import uk.gov.justice.digital.hmpps.approvedpremisesapi.cas3.jpa.entity.ReferralRejectionReasonEntity

@Component
class ReferralRejectionReasonTransformer {
  fun transformJpaToApi(jpa: ReferralRejectionReasonEntity) = ReferralRejectionReason(
    id = jpa.id,
    name = jpa.name,
    isActive = jpa.isActive,
  )
}
