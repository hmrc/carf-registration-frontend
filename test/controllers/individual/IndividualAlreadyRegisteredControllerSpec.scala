/*
 * Copyright 2026 HM Revenue & Customs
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

package controllers.individual

import base.SpecBase
import models.JourneyType.IndWithUtr
import org.mockito.ArgumentMatchers.eq as eqTo
import org.mockito.Mockito.when
import pages.SubmissionSucceededPage
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.individual.IndividualAlreadyRegisteredView

import scala.concurrent.Future

class IndividualAlreadyRegisteredControllerSpec extends SpecBase {

  val testSignOutNoSurveyUrl: String =
    "http://localhost:9553/bas-gateway/sign-out-without-state?continue=http://localhost:17000/register-for-cryptoasset-reporting"
  val testAeoiEmailAddress: String   = "aeoi.enquiries@hmrc.gov.uk"

  "IndividualAlreadyRegistered Controller" - {

    "must return OK and the correct view for a GET" in {
      val userAnswers         = emptyUserAnswers.copy(journeyType = Some(IndWithUtr))
      val expectedUserAnswers = userAnswers.set(SubmissionSucceededPage, true).success.value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers)).build()
      when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)
      running(application) {
        val request =
          FakeRequest(GET, controllers.individual.routes.IndividualAlreadyRegisteredController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[IndividualAlreadyRegisteredView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(testSignOutNoSurveyUrl, testAeoiEmailAddress)(
          request,
          messages(application)
        ).toString
      }
    }
  }
}
