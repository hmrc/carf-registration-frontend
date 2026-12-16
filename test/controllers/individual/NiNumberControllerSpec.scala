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

package controllers.individual

import base.SpecBase
import controllers.routes
import forms.individual.NiNumberFormProvider
import models.JourneyType.IndWithNino
import models.{ChangeMode, NormalMode, SafeId, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.{argThat, eq as eqTo}
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.individual.NiNumberPage
import play.api.data.Form
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.individual.NiNumberView

import scala.concurrent.Future

class NiNumberControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val formProvider       = new NiNumberFormProvider()
  val form: Form[String] = formProvider()

  val niNumberRoute: String       = controllers.individual.routes.NiNumberController.onPageLoad(NormalMode).url
  val changeNiNumberRoute: String = controllers.individual.routes.NiNumberController.onPageLoad(ChangeMode).url

  "NiNumber Controller" - {

    "Normal Mode" - {
      "must return OK and the correct view for a GET" in {

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val request = FakeRequest(GET, niNumberRoute)

          val result = route(application, request).value

          val view = application.injector.instanceOf[NiNumberView]

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(form, NormalMode)(request, messages(application)).toString
        }
      }

      "must populate the view correctly on a GET when the question has previously been answered" in {

        val userAnswers = UserAnswers(userAnswersId).set(NiNumberPage, "BA123456A").success.value

        val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

        running(application) {
          val request = FakeRequest(GET, niNumberRoute)

          val view = application.injector.instanceOf[NiNumberView]

          val result = route(application, request).value

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(form.fill("BA123456A"), NormalMode)(
            request,
            messages(application)
          ).toString
        }
      }

      "must redirect to the next page and set journey type when valid data is submitted" in {

        val expectedAnswers =
          emptyUserAnswers.copy(journeyType = Some(IndWithNino)).set(NiNumberPage, "BA123456A").success.value

        when(mockSessionRepository.set(eqTo(expectedAnswers))) thenReturn Future.successful(true)

        val application =
          applicationBuilder(userAnswers = Some(emptyUserAnswers))
            .overrides(
              bind[Navigator].toInstance(new FakeNavigator(onwardRoute))
            )
            .build()

        running(application) {
          val request =
            FakeRequest(POST, niNumberRoute)
              .withFormUrlEncodedBody(("value", "BA123456A"))

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual onwardRoute.url
          verify(mockSessionRepository).set(eqTo(expectedAnswers))
        }
      }

      "must return a Bad Request and errors when invalid data is submitted" in {

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val request =
            FakeRequest(POST, niNumberRoute)
              .withFormUrlEncodedBody(("value", ""))

          val boundForm = form.bind(Map("value" -> ""))

          val view = application.injector.instanceOf[NiNumberView]

          val result = route(application, request).value

          status(result)          mustEqual BAD_REQUEST
          contentAsString(result) mustEqual view(boundForm, NormalMode)(request, messages(application)).toString
        }
      }

      "must redirect to Journey Recovery for a GET if no existing data is found" in {

        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, niNumberRoute)

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery for a POST if no existing data is found" in {

        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request =
            FakeRequest(POST, niNumberRoute)
              .withFormUrlEncodedBody(("value", "BA123456A"))

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }

    "Change Mode" - {
      "must redirect to the next page and clear match flag if changed" in {

        when(
          mockSessionRepository.set(
            argThat(ua => ua.journeyType.contains(IndWithNino) && !ua.hasValidMatch && ua.safeId.isEmpty)
          )
        ) thenReturn Future.successful(true)

        val application =
          applicationBuilder(userAnswers =
            Some(
              emptyUserAnswers
                .copy(hasValidMatch = true, safeId = Some(SafeId("XCARF000000001")))
                .withPage(NiNumberPage, "BA123456A")
            )
          )
            .overrides(
              bind[Navigator].toInstance(new FakeNavigator(onwardRoute))
            )
            .build()

        running(application) {
          val request = FakeRequest(POST, changeNiNumberRoute).withFormUrlEncodedBody(("value", "BA123456B"))

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual onwardRoute.url

          verify(mockSessionRepository).set(
            argThat(ua =>
              ua.journeyType.contains(IndWithNino) &&
                !ua.hasValidMatch && ua.safeId.isEmpty
            )
          )
        }
      }

      "must redirect to the next page and not clear match flag if not changed" in {

        when(
          mockSessionRepository.set(
            argThat(ua => ua.journeyType.contains(IndWithNino) && ua.hasValidMatch && ua.safeId.isDefined)
          )
        ) thenReturn Future.successful(true)

        val application =
          applicationBuilder(userAnswers =
            Some(
              emptyUserAnswers
                .copy(
                  hasValidMatch = true,
                  safeId = Some(SafeId("XCARF000000001"))
                )
                .withPage(NiNumberPage, "BA123456A")
            )
          )
            .overrides(
              bind[Navigator].toInstance(new FakeNavigator(onwardRoute))
            )
            .build()

        running(application) {
          val request = FakeRequest(POST, changeNiNumberRoute).withFormUrlEncodedBody(("value", "BA123456A"))

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual onwardRoute.url

          verify(mockSessionRepository).set(
            argThat(ua =>
              ua.journeyType.contains(IndWithNino) &&
                ua.hasValidMatch && ua.safeId.isDefined
            )
          )
        }
      }
    }
  }
}
