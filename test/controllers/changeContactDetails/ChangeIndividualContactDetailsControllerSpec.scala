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
import config.FrontendAppConfig
import models.error.ApiError.InternalServerError
import models.{ChangeMode, UserAnswers}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import pages.changeContactDetails.{ChangeDetailsIndividualEmailPage, ChangeDetailsIndividualHavePhonePage, ChangeDetailsIndividualPhoneNumberPage}
import play.api.Application
import play.api.inject.bind
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.{AuditService, EmailService, SubscriptionService}
import types.ResultT
import uk.gov.hmrc.govukfrontend.views.Aliases.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{Key, SummaryListRow}
import utils.ChangeIndividualDetailsHelper
import viewmodels.govuk.summarylist.*
import views.html.ChangeIndividualContactDetailsView

import scala.concurrent.Future

class ChangeIndividualContactDetailsControllerSpec extends SpecBase {

  lazy val pageRoute: String =
    controllers.changeContactDetails.routes.ChangeIndividualContactDetailsController.onPageLoad().url

  val testRow: SummaryListRow =
    SummaryListRowViewModel(
      key = Key(Text("TEST Key")),
      value = ValueViewModel(Text("TEST Value")),
      actions = Seq(
        ActionItemViewModel(
          Text("TEST Action"),
          controllers.orgWithoutId.routes.HaveTradingNameController.onPageLoad(ChangeMode).url
        )
          .withVisuallyHiddenText("TEST HIDDEN TEXT")
      )
    )

  val userAnswersWithEmail: UserAnswers = emptyUserAnswers
    .withPage(ChangeDetailsIndividualEmailPage, testEmail)
    .copy(displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(hasPhone = true)))

  val userAnswersWithoutPhone: UserAnswers = emptyUserAnswers
    .copy(displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(hasPhone = true)))
    .withPage(ChangeDetailsIndividualEmailPage, testEmail)
    .withPage(ChangeDetailsIndividualHavePhonePage, true)

  val userAnswersWithOnlyDisplaySubscription: UserAnswers = emptyUserAnswers
    .copy(displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(hasPhone = true)))

  val userAnswersWithoutDisplaySubscription: UserAnswers = emptyUserAnswers
    .withPage(ChangeDetailsIndividualEmailPage, testEmail)
    .withPage(ChangeDetailsIndividualHavePhonePage, true)
    .withPage(ChangeDetailsIndividualPhoneNumberPage, testPhone)

  val fullUserAnswers: UserAnswers = emptyUserAnswers
    .copy(displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(hasPhone = true)))
    .withPage(ChangeDetailsIndividualEmailPage, testEmail)
    .withPage(ChangeDetailsIndividualHavePhonePage, true)
    .withPage(ChangeDetailsIndividualPhoneNumberPage, testPhone)

  "Change Individual Contact Details Controller" - {
    "onPageLoad" - {
      "must return ok with the view when all information is present" in new Setup(
        fullUserAnswers
      ) {
        when(mockAppConfig.carfManagementFrontendHomePageUrl).thenReturn("managementUrl")
        when(mockAppConfig.feedbackUrl(any())).thenReturn("feedbackUrl")

        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(any())(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        private val view           = application.injector.instanceOf[ChangeIndividualContactDetailsView]
        val result: Future[Result] = route(application, request).value

        status(result)          mustBe OK
        contentAsString(result) mustBe view(Seq(testRow), false, "managementUrl")(
          request,
          messages(application)
        ).toString
        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when summary list cannot be constructed" in new Setup(
        userAnswersWithOnlyDisplaySubscription
      ) {

        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(any())(any())).thenReturn(None)

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )
        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when email is missing from user answers" in new Setup(
        userAnswersWithOnlyDisplaySubscription
      ) {
        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(any())(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )
        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when have phone is missing from user answers" in new Setup(
        userAnswersWithEmail
      ) {

        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(any())(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )
        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when phone is missing from user answers" in new Setup(
        userAnswersWithoutPhone
      ) {

        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(any())(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )
        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to Journey Recovery page when displaySubscriptionResponse is missing from user answers so hasChanged is None" in new Setup(
        userAnswersWithoutDisplaySubscription
      ) {

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(controllers.routes.JourneyRecoveryController.onPageLoad().url)

      }
    }

    "onSubmit" - {
      "must audit, email and redirect to success page if update subscription is successful" in new Setup(
        emptyUserAnswers
      ) {
        when(mockSubscriptionService.updateSubscription(any[UserAnswers], any[String])(any(), any()))
          .thenReturn(ResultT.fromValue(testSubscriptionId))
        when(mockAuditService.auditChangeContactDetails(any(), any())(any())).thenReturn(ResultT.fromValue(()))
        when(mockEmailService.sendContactDetailsUpdatedEmails(any(), eqTo(false))(any())).thenReturn(Future((): Unit))

        val request                = FakeRequest(POST, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.changeContactDetails.routes.ChangeDetailsUpdatedController
          .onPageLoad()
          .url

        verify(mockSubscriptionService, times(1)).updateSubscription(any[UserAnswers], any[String])(any(), any())
        verify(mockAuditService, times(1)).auditChangeContactDetails(any(), any())(any())
        verify(mockEmailService, times(1)).sendContactDetailsUpdatedEmails(any(), eqTo(false))(any())
      }
      "when the email service call returns an error the request should still be successful" in new Setup(
        emptyUserAnswers
      ) {
        when(mockSubscriptionService.updateSubscription(any[UserAnswers], any[String])(any(), any()))
          .thenReturn(ResultT.fromValue(testSubscriptionId))
        when(mockAuditService.auditChangeContactDetails(any(), any())(any())).thenReturn(ResultT.fromValue(()))
        when(mockEmailService.sendContactDetailsUpdatedEmails(any(), eqTo(false))(any()))
          .thenReturn(Future.failed(InternalError("bang")))

        val request                = FakeRequest(POST, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.changeContactDetails.routes.ChangeDetailsUpdatedController
          .onPageLoad()
          .url

        verify(mockSubscriptionService, times(1)).updateSubscription(any[UserAnswers], any[String])(any(), any())
        verify(mockAuditService, times(1)).auditChangeContactDetails(any(), any())(any())
        verify(mockEmailService, times(1)).sendContactDetailsUpdatedEmails(any(), eqTo(false))(any())
      }
      "when the audit service call returns an error the request should still be successful" in new Setup(
        emptyUserAnswers
      ) {
        when(mockSubscriptionService.updateSubscription(any[UserAnswers], any[String])(any(), any()))
          .thenReturn(ResultT.fromValue(testSubscriptionId))
        when(mockAuditService.auditChangeContactDetails(any(), any())(any()))
          .thenReturn(ResultT.fromError(InternalServerError))
        when(mockEmailService.sendContactDetailsUpdatedEmails(any(), eqTo(false))(any())).thenReturn(Future((): Unit))

        val request                = FakeRequest(POST, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.changeContactDetails.routes.ChangeDetailsUpdatedController
          .onPageLoad()
          .url

        verify(mockSubscriptionService, times(1)).updateSubscription(any[UserAnswers], any[String])(any(), any())
        verify(mockAuditService, times(1)).auditChangeContactDetails(any(), any())(any())
        verify(mockEmailService, times(1)).sendContactDetailsUpdatedEmails(any(), eqTo(false))(any())
      }
      "must redirect to journey recovery if update subscription is unsuccessful" in new Setup(emptyUserAnswers) {
        when(mockSubscriptionService.updateSubscription(any[UserAnswers], any[String])(any(), any()))
          .thenReturn(ResultT.fromError(InternalServerError))

        val request                = FakeRequest(POST, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
      "must redirect to journey recovery if no existing data is found" in {
        val application = applicationBuilder(userAnswers = None).build()
        running(application) {
          val request = FakeRequest(POST, pageRoute)

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }
  }

  class Setup(userAnswers: UserAnswers) {
    final val mockSubscriptionService = mock[SubscriptionService]
    final val mockChangeDetailsHelper = mock[ChangeIndividualDetailsHelper]
    final val mockAuditService        = mock[AuditService]
    final val mockEmailService        = mock[EmailService]
    final val mockAppConfig           = mock[FrontendAppConfig]

    val application: Application =
      applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(
          bind[SubscriptionService].toInstance(mockSubscriptionService),
          bind[ChangeIndividualDetailsHelper].toInstance(mockChangeDetailsHelper),
          bind[AuditService].toInstance(mockAuditService),
          bind[EmailService].toInstance(mockEmailService),
          bind[FrontendAppConfig].toInstance(mockAppConfig)
        )
        .build()
  }

}
