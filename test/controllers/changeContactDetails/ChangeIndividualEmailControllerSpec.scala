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

package controllers.changeContactDetails

import base.SpecBase
import controllers.{changeContactDetails, routes}
import forms.individual.IndividualEmailFormProvider
import models.{NormalMode, ProvideMode, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.eq as eqTo
import org.mockito.Mockito.when
import pages.changeContactDetails.ChangeDetailsIndividualEmailPage
import play.api.data.Form
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.ChangeIndividualEmailView

import scala.concurrent.Future

class ChangeIndividualEmailControllerSpec extends SpecBase {

  def onwardRoute: Call                         = Call("GET", "/foo")
  val formProvider: IndividualEmailFormProvider = new IndividualEmailFormProvider()
  val form: Form[String]                        = formProvider()

  lazy val changeIndividualEmailRoute: String =
    changeContactDetails.routes.ChangeIndividualEmailController.onPageLoad(NormalMode).url

  lazy val changeIndividualEmailProvideRoute: String =
    changeContactDetails.routes.ChangeIndividualEmailController.onPageLoad(ProvideMode).url

  val validEmailAddress: String = "avalidemailaddress@email.com"

  "ChangeIndividualEmail Controller" - {

    "must return OK and the correct view for a GET in NormalMode" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()
      running(application) {
        val request = FakeRequest(GET, changeIndividualEmailRoute)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[ChangeIndividualEmailView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode)(request, messages(application)).toString
      }
    }

    "must return OK and the correct view for a GET in ProvideMode" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()
      running(application) {
        val request = FakeRequest(GET, changeIndividualEmailProvideRoute)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[ChangeIndividualEmailView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(form, ProvideMode)(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {
      val userAnswers =
        UserAnswers(userAnswersId).set(ChangeDetailsIndividualEmailPage, validEmailAddress).success.value
      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, changeIndividualEmailRoute)
        val view    = application.injector.instanceOf[ChangeIndividualEmailView]
        val result  = route(application, request).value

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(form.fill(validEmailAddress), NormalMode)(
          request,
          messages(application)
        ).toString
      }
    }

    "must redirect to the next page when valid data is submitted in NormalMode" in {
      val expectedUserAnswers = emptyUserAnswers.set(ChangeDetailsIndividualEmailPage, validEmailAddress).success.value

      when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)
      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute))
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, changeIndividualEmailRoute)
            .withFormUrlEncodedBody(("value", validEmailAddress))

        val result = route(application, request).value
        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "must redirect to the next page when valid data is submitted in ProvideMode" in {
      val expectedUserAnswers = emptyUserAnswers.set(ChangeDetailsIndividualEmailPage, validEmailAddress).success.value

      when(mockSessionRepository.set(eqTo(expectedUserAnswers))) thenReturn Future.successful(true)
      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute))
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, changeIndividualEmailProvideRoute)
            .withFormUrlEncodedBody(("value", validEmailAddress))

        val result = route(application, request).value
        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "must return a Bad Request and errors when empty email data is submitted" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()
      running(application) {
        val request   =
          FakeRequest(POST, changeIndividualEmailRoute)
            .withFormUrlEncodedBody(("value", ""))
        val boundForm = form.bind(Map("value" -> ""))
        val view      = application.injector.instanceOf[ChangeIndividualEmailView]
        val result    = route(application, request).value

        status(result)          mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode)(request, messages(application)).toString
      }
    }

    "must return BadRequest when and errors when invalid email data is submitted" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request   =
          FakeRequest(POST, changeIndividualEmailRoute)
            .withFormUrlEncodedBody(("value", "not-an-email"))
        val boundForm = form.bind(Map("value" -> "not-an-email"))
        val view      = application.injector.instanceOf[ChangeIndividualEmailView]
        val result    = route(application, request).value

        status(result)          mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode)(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {
      val application = applicationBuilder(userAnswers = None).build()
      running(application) {
        val request = FakeRequest(GET, changeIndividualEmailRoute)
        val result  = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {
      val application = applicationBuilder(userAnswers = None).build()
      running(application) {
        val request =
          FakeRequest(POST, changeIndividualEmailRoute)
            .withFormUrlEncodedBody(("value", "answer"))
        val result  = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }
  }
}
