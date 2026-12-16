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

package controllers.organisation

import base.SpecBase
import controllers.routes
import forms.organisation.HaveUTRFormProvider
import models.RegistrationType.{LimitedCompany, SoleTrader}
import models.{ChangeMode, NormalMode, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.eq as eqTo
import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import pages.RegistrationTypePage
import pages.orgWithoutId.OrgWithoutIdBusinessNamePage
import pages.organisation.HaveUTRPage
import play.api.data.Form
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.organisation.HaveUTRView

import scala.concurrent.Future

class HaveUTRControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val formProvider: HaveUTRFormProvider = new HaveUTRFormProvider()
  val form: Form[Boolean]               = formProvider()

  lazy val haveUTRRoute: String       = controllers.organisation.routes.HaveUTRController.onPageLoad(NormalMode).url
  lazy val haveUTRChangeRoute: String = controllers.organisation.routes.HaveUTRController.onPageLoad(ChangeMode).url

  "HaveUTR Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, haveUTRRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[HaveUTRView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode)(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {

      val userAnswers = UserAnswers(userAnswersId).set(HaveUTRPage, true).success.value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, haveUTRRoute)

        val view = application.injector.instanceOf[HaveUTRView]

        val result = route(application, request).value

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(form.fill(true), NormalMode)(request, messages(application)).toString
      }
    }

    "must redirect to the next page when valid data is submitted" in {
      val expectedUserAnswers = emptyUserAnswers.set(HaveUTRPage, true).success.value

      when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute))
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, haveUTRRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "when in change mode" - {
      "must redirect to enter your utr page change mode when answer is true" in {
        val expectedUserAnswers = emptyUserAnswers.set(HaveUTRPage, true).success.value

        when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

        val expectedUrl =
          controllers.organisation.routes.YourUniqueTaxpayerReferenceController.onPageLoad(ChangeMode).url

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val request = FakeRequest(POST, haveUTRChangeRoute).withFormUrlEncodedBody(("value", "true"))

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual expectedUrl
        }
      }

      "must redirect to have ni number page change mode" - {
        for { (existingAnswer, sameOrDifferent) <- List((true, "different"), (false, "the same")) }
          s"when existing answer is $existingAnswer, user is sole trader and new answer is $sameOrDifferent" in {
            val ua = emptyUserAnswers
              .withPage(RegistrationTypePage, SoleTrader)
              .withPage(HaveUTRPage, existingAnswer)

            val expectedUserAnswers = ua.set(HaveUTRPage, false).success.value

            when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

            val expectedUrl = controllers.individual.routes.HaveNiNumberController.onPageLoad(ChangeMode).url

            val application = applicationBuilder(userAnswers = Some(ua)).build()

            running(application) {
              val request = FakeRequest(POST, haveUTRChangeRoute).withFormUrlEncodedBody(("value", "false"))

              val result = route(application, request).value

              status(result)                 mustEqual SEE_OTHER
              redirectLocation(result).value mustEqual expectedUrl
            }
          }
      }

      "must redirect to org without id business name page normal mode" - {
        "when answer is false, user is NOT sole trader and the answer is different than before" in {
          val ua = emptyUserAnswers
            .withPage(RegistrationTypePage, LimitedCompany)
            .withPage(HaveUTRPage, true)

          val expectedUserAnswers = ua.set(HaveUTRPage, false).success.value

          when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

          val expectedUrl =
            controllers.orgWithoutId.routes.OrgWithoutIdBusinessNameController.onPageLoad(NormalMode).url

          val application = applicationBuilder(userAnswers = Some(ua)).build()

          running(application) {
            val request = FakeRequest(POST, haveUTRChangeRoute).withFormUrlEncodedBody(("value", "false"))

            val result = route(application, request).value

            status(result)                 mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual expectedUrl
          }
        }
      }

      "must redirect to have ni number page change mode" - {
        "when answer is false, user is sole trader and the answer is the same as before" in {
          val ua = emptyUserAnswers
            .withPage(RegistrationTypePage, SoleTrader)
            .withPage(HaveUTRPage, false)

          val expectedUserAnswers = ua.set(HaveUTRPage, false).success.value

          when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

          val expectedUrl = controllers.individual.routes.HaveNiNumberController.onPageLoad(ChangeMode).url

          val application = applicationBuilder(userAnswers = Some(ua)).build()

          running(application) {
            val request = FakeRequest(POST, haveUTRChangeRoute).withFormUrlEncodedBody(("value", "false"))

            val result = route(application, request).value

            status(result)                 mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual expectedUrl
          }
        }
      }

      "must redirect to check your answers page" - {
        "when answer is false, user is NOT sole trader and the answer is the same as before and org without id business name has been answered" in {
          val ua = emptyUserAnswers
            .withPage(RegistrationTypePage, LimitedCompany)
            .withPage(HaveUTRPage, false)
            .withPage(OrgWithoutIdBusinessNamePage, "Timmy Ltd")

          val expectedUserAnswers = ua.set(HaveUTRPage, false).success.value

          when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

          val expectedUrl = controllers.routes.CheckYourAnswersController.onPageLoad().url

          val application = applicationBuilder(userAnswers = Some(ua)).build()

          running(application) {
            val request = FakeRequest(POST, haveUTRChangeRoute).withFormUrlEncodedBody(("value", "false"))

            val result = route(application, request).value

            status(result)                 mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual expectedUrl
          }
        }
      }

      "must redirect to org without id business name page normal mode" - {
        "when answer is false, user is NOT sole trader and the answer is the same as before and org without id business name has NOT been answered" in {
          val ua = emptyUserAnswers
            .withPage(RegistrationTypePage, LimitedCompany)
            .withPage(HaveUTRPage, false)

          val expectedUserAnswers = ua.set(HaveUTRPage, false).success.value

          when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)

          val expectedUrl =
            controllers.orgWithoutId.routes.OrgWithoutIdBusinessNameController.onPageLoad(NormalMode).url

          val application = applicationBuilder(userAnswers = Some(ua)).build()

          running(application) {
            val request = FakeRequest(POST, haveUTRChangeRoute).withFormUrlEncodedBody(("value", "false"))

            val result = route(application, request).value

            status(result)                 mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual expectedUrl
          }
        }
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request =
          FakeRequest(POST, haveUTRRoute)
            .withFormUrlEncodedBody(("value", ""))

        val boundForm = form.bind(Map("value" -> ""))

        val view = application.injector.instanceOf[HaveUTRView]

        val result = route(application, request).value

        status(result)          mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode)(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, haveUTRRoute)

        val result = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, haveUTRRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }
  }
}
