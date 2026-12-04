package uk.gov.justice.digital.hmpps.approvedpremisesapi.factory

import io.github.bluegroundltd.kfactory.Factory
import io.github.bluegroundltd.kfactory.Yielded
import uk.gov.justice.digital.hmpps.approvedpremisesapi.client.Prisoner
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomNumberChars
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomOf
import uk.gov.justice.digital.hmpps.approvedpremisesapi.util.randomStringUpperCase

class PrisonerFactory : Factory<Prisoner> {
  private var prisonId: Yielded<String?> = { randomStringUpperCase(3) }
  private var prisonName: Yielded<String?> = { "HMP ${randomStringUpperCase(8)}" }
  private var status: Yielded<String?> = { "ACTIVE IN" }
  private var inOutStatus: Yielded<String?> = { "IN" }
  private var bookingId: Yielded<String?> = { randomNumberChars(7) }
  private var csra: Yielded<String?> = { randomOf(listOf("High", "Standard", "No rating")) }
  private var smoker: Yielded<String?> = { randomOf(listOf("Y", "N", "V")) }

  fun withPrisonId(prisonId: String?) = apply {
    this.prisonId = { prisonId }
  }

  fun withPrisonName(prisonName: String?) = apply {
    this.prisonName = { prisonName }
  }

  fun withStatus(status: String?) = apply {
    this.status = { status }
  }

  fun withInOutStatus(inOutStatus: String?) = apply {
    this.inOutStatus = { inOutStatus }
  }

  fun withBookingId(bookingId: String?) = apply {
    this.bookingId = { bookingId }
  }

  fun withCsra(csra: String?) = apply {
    this.csra = { csra }
  }

  fun withSmoker(smoker: String?) = apply {
    this.smoker = { smoker }
  }

  override fun produce(): Prisoner = Prisoner(
    prisonId = this.prisonId(),
    prisonName = this.prisonName(),
    status = this.status(),
    inOutStatus = this.inOutStatus(),
    bookingId = this.bookingId(),
    csra = this.csra(),
    smoker = this.smoker(),
  )
}
