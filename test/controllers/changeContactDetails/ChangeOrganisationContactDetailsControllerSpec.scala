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

package controllers.changeContactDetails

import config.FrontendAppConfig
import models.error.ApiError.InternalServerError
import models.{ChangeMode, UserAnswers}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{never, times, verify, when}
import play.api.Application
import play.api.inject.bind
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.{AuditService, EmailService, SubscriptionService}
import testUtils.ChangeDetailsTestData
import types.ResultT
import uk.gov.hmrc.govukfrontend.views.Aliases.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{Key, SummaryListRow}
import utils.ChangeOrganisationDetailsHelper
import viewmodels.govuk.summarylist.*
import views.html.ChangeOrganisationContactDetailsView

import scala.concurrent.Future

class ChangeOrganisationContactDetailsControllerSpec extends ChangeDetailsTestData {

  lazy val pageRoute: String =
    controllers.changeContactDetails.routes.ChangeOrganisationContactDetailsController.onPageLoad().url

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

  "Change Organisation Contact Details Controller" - {
    "onPageLoad" - {
      "must return ok with the view when all information is present" in new Setup(fullUserAnswers) {
        when(mockAppConfig.carfManagementFrontendHomePageUrl).thenReturn("managementUrl")
        when(mockAppConfig.feedbackUrl(any())).thenReturn("feedbackUrl")

        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any()))
          .thenReturn(Some(Seq(testRow)))

        when(mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        private val view           = application.injector.instanceOf[ChangeOrganisationContactDetailsView]
        val result: Future[Result] = route(application, request).value

        status(result)          mustBe OK
        contentAsString(result) mustBe view(Seq(testRow), Seq(testRow), true, "managementUrl")(
          request,
          messages(application)
        ).toString

        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any())
        verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any())
      }

      "must return ok with the view when all information is present when have phone is false" in new Setup(
        userAnswersNoPhone
      ) {
        when(mockAppConfig.carfManagementFrontendHomePageUrl).thenReturn("managementUrl")
        when(mockAppConfig.feedbackUrl(any())).thenReturn("feedbackUrl")

        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersNoPhone))(any()))
          .thenReturn(Some(Seq(testRow)))

        when(mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(eqTo(userAnswersNoPhone))(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        private val view           = application.injector.instanceOf[ChangeOrganisationContactDetailsView]
        val result: Future[Result] = route(application, request).value

        status(result)          mustBe OK
        contentAsString(result) mustBe view(Seq(testRow), Seq(testRow), true, "managementUrl")(
          request,
          messages(application)
        ).toString

        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(userAnswersNoPhone))(any())
        verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(eqTo(userAnswersNoPhone))(any())
      }

      "must redirect to some details are missing page when summary list cannot be constructed" in new Setup(
        userAnswersNameMissing
      ) {
        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersNameMissing))(any()))
          .thenReturn(None)

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )

        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(userAnswersNameMissing))(
          any()
        )
        verify(mockChangeDetailsHelper, never()).getSecondContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when name is missing from user answers" in new Setup(
        userAnswersNameMissing
      ) {
        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersNameMissing))(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )

        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(userAnswersNameMissing))(
          any()
        )
        verify(mockChangeDetailsHelper, never()).getSecondContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when have phone is missing from user answers" in new Setup(
        userAnswersWithoutHavePhone
      ) {
        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersWithoutHavePhone))(any()))
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )

        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(userAnswersWithoutHavePhone))(
          any()
        )
        verify(mockChangeDetailsHelper, never()).getSecondContactDetailsSectionMaybe(any())(any())
      }

      "must redirect to some details are missing page when second contact is missing from user answers" in
        new Setup(fullFirstContactUserAnswersWithSecondContactMissing) {

          when(
            mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(
              eqTo(fullFirstContactUserAnswersWithSecondContactMissing)
            )(any())
          )
            .thenReturn(Some(Seq(testRow)))

          when(
            mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(
              eqTo(fullFirstContactUserAnswersWithSecondContactMissing)
            )(any())
          )
            .thenReturn(Some(Seq(testRow)))

          val request                = FakeRequest(GET, pageRoute)
          val result: Future[Result] = route(application, request).value

          status(result)           mustBe SEE_OTHER
          redirectLocation(result) mustBe Some(
            controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
          )

          verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(
            eqTo(fullFirstContactUserAnswersWithSecondContactMissing)
          )(any())
          verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(
            eqTo(fullFirstContactUserAnswersWithSecondContactMissing)
          )(any())
        }

      "must redirect to some details are missing page when second summary list cannot be constructed" in new Setup(
        fullUserAnswers
      ) {
        when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any()))
          .thenReturn(Some(Seq(testRow)))

        when(mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any()))
          .thenReturn(None)

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )
        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any())
        verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(eqTo(fullUserAnswers))(any())
      }

      "must redirect to some details are missing page when second have phone is missing from user answers" in new Setup(
        userAnswersSecondContactWithoutHavePhone
      ) {
        when(
          mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersSecondContactWithoutHavePhone))(
            any()
          )
        )
          .thenReturn(Some(Seq(testRow)))

        when(
          mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(eqTo(userAnswersSecondContactWithoutHavePhone))(
            any()
          )
        )
          .thenReturn(Some(Seq(testRow)))

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(
          controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
        )

        verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(
          eqTo(userAnswersSecondContactWithoutHavePhone)
        )(any())
        verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(
          eqTo(userAnswersSecondContactWithoutHavePhone)
        )(any())
      }

      "must redirect to some details are missing page when second name is missing from user answers" in
        new Setup(userAnswersSecondContactNameMissing) {
          when(
            mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersSecondContactNameMissing))(any())
          )
            .thenReturn(Some(Seq(testRow)))

          when(
            mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(eqTo(userAnswersSecondContactNameMissing))(
              any()
            )
          )
            .thenReturn(Some(Seq(testRow)))

          val request                = FakeRequest(GET, pageRoute)
          val result: Future[Result] = route(application, request).value

          status(result)           mustBe SEE_OTHER
          redirectLocation(result) mustBe Some(
            controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
          )

          verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(
            eqTo(userAnswersSecondContactNameMissing)
          )(any())
          verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(
            eqTo(userAnswersSecondContactNameMissing)
          )(any())
        }

      "must redirect to some details are missing page when second phone is missing from user answers" in
        new Setup(userAnswersSecondPhoneMissing) {
          when(mockChangeDetailsHelper.getFirstContactDetailsSectionMaybe(eqTo(userAnswersSecondPhoneMissing))(any()))
            .thenReturn(Some(Seq(testRow)))

          when(mockChangeDetailsHelper.getSecondContactDetailsSectionMaybe(eqTo(userAnswersSecondPhoneMissing))(any()))
            .thenReturn(Some(Seq(testRow)))

          val request                = FakeRequest(GET, pageRoute)
          val result: Future[Result] = route(application, request).value

          status(result)           mustBe SEE_OTHER
          redirectLocation(result) mustBe Some(
            controllers.changeContactDetails.routes.ContactDetailsMissingController.onPageLoad().url
          )

          verify(mockChangeDetailsHelper, times(1)).getFirstContactDetailsSectionMaybe(
            eqTo(userAnswersSecondPhoneMissing)
          )(any())
          verify(mockChangeDetailsHelper, times(1)).getSecondContactDetailsSectionMaybe(
            eqTo(userAnswersSecondPhoneMissing)
          )(any())
        }

      "must redirect to Journey Recovery page when displaySubscriptionResponse is missing from user answers so hasChanged is None" in new Setup(
        userAnswersWithoutDisplay
      ) {

        val request                = FakeRequest(GET, pageRoute)
        val result: Future[Result] = route(application, request).value

        status(result)           mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(controllers.routes.JourneyRecoveryController.onPageLoad().url)

      }
    }

    "onSubmit" - {
      "must send audit, send emails and redirect to success page if update subscription is successful" in new Setup(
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
        verify(mockSubscriptionService, times(1)).updateSubscription(any[UserAnswers], any[String])(any(), any())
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
    final val mockChangeDetailsHelper = mock[ChangeOrganisationDetailsHelper]
    final val mockAppConfig           = mock[FrontendAppConfig]
    final val mockAuditService        = mock[AuditService]
    final val mockEmailService        = mock[EmailService]

    val application: Application =
      applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(
          bind[SubscriptionService].toInstance(mockSubscriptionService),
          bind[ChangeOrganisationDetailsHelper].toInstance(mockChangeDetailsHelper),
          bind[FrontendAppConfig].toInstance(mockAppConfig),
          bind[EmailService].toInstance(mockEmailService),
          bind[AuditService].toInstance(mockAuditService)
        )
        .build()
  }
}
