/*
 * Copyright 2025 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package utils

import models.JourneyType.*
import models.RegistrationType.SoleTrader
import models.{JourneyType, RegistrationType, UserAnswers}
import pages.*
import pages.individual.{IndividualEmailPage, WhatIsYourNameIndividualPage}
import pages.individualWithoutId.IndWithoutNinoNamePage
import pages.organisation.*
import services.ContactEmailInfo

trait UserAnswersHelper {

  def isSoleTrader(userAnswers: UserAnswers): Boolean = {
    val registrationType: Option[RegistrationType] = userAnswers.get(RegistrationTypePage)

    registrationType.fold(false)(_ == SoleTrader)
  }

  def getJourneyTypeUtrOnly(userAnswers: UserAnswers): JourneyType =
    if (isSoleTrader(userAnswers)) {
      IndWithUtr
    } else {
      OrgWithUtr
    }

  def getEmailContacts(
      maybeJourneyType: Option[JourneyType],
      userAnswers: UserAnswers
  ): Option[List[ContactEmailInfo]] =
    maybeJourneyType.fold(None) {
      case OrgWithUtr | OrgWithoutId =>
        for {
          firstName  <- userAnswers.get(FirstContactNamePage)
          firstEmail <- userAnswers.get(FirstContactEmailPage)
        } yield {
          val firstContact = ContactEmailInfo(firstName, firstEmail)

          val secondContactOpt = for {
            hasSecond   <- userAnswers.get(OrganisationHaveSecondContactPage)
            if hasSecond
            secondName  <- userAnswers.get(OrganisationSecondContactNamePage)
            secondEmail <- userAnswers.get(OrganisationSecondContactEmailPage)
          } yield ContactEmailInfo(secondName, secondEmail)

          List(firstContact) ++ secondContactOpt
        }

      case journeyType @ (IndWithNino | IndWithUtr | IndWithoutId) =>
        val nameOpt = journeyType match {
          case IndWithoutId => userAnswers.get(IndWithoutNinoNamePage)
          case IndWithNino  => userAnswers.get(WhatIsYourNameIndividualPage)
          case _            => userAnswers.get(WhatIsYourNamePage)
        }

        for {
          name  <- nameOpt
          email <- userAnswers.get(IndividualEmailPage)
        } yield List(ContactEmailInfo(name.fullName, email))
    }
}
