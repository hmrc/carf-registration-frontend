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

package controllers

import base.SpecBase
import models.JourneyType.{IndWithNino, IndWithUtr, IndWithoutId, OrgWithUtr, OrgWithoutId}
import models.error.ApiError.{AlreadyRegisteredError, InternalServerError}
import models.error.DataError
import models.{ChangeMode, IsThisYourBusinessPageDetails, Name, SafeId, SubscriptionId, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers
import org.mockito.ArgumentMatchers.{any, argThat, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import pages.IsThisYourBusinessPage
import pages.individual.{IndividualEmailPage, WhatIsYourNameIndividualPage}
import pages.organisation.{FirstContactEmailPage, FirstContactNamePage, OrganisationHaveSecondContactPage}
import play.api.Application
import play.api.inject.bind
import play.api.mvc.{Call, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.*
import types.ResultT
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.govukfrontend.views.Aliases.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{Key, SummaryListRow}
import utils.CheckYourAnswersHelper
import viewmodels.Section
import viewmodels.govuk.summarylist.*
import views.html.CheckYourAnswersView

import java.time.Clock
import scala.concurrent.Future

class CheckYourAnswersControllerSpec extends SpecBase {

  def stWithUtrUserAnswers(hasValidMatch: Boolean = true): UserAnswers =
    emptyUserAnswers.copy(
      journeyType = Some(IndWithUtr),
      safeId = Some(SafeId("CARF1334")),
      hasValidMatch = hasValidMatch
    )

  def stWithoutIdUserAnswers(hasValidMatch: Boolean = true): UserAnswers =
    emptyUserAnswers.copy(
      journeyType = Some(IndWithoutId),
      safeId = Some(SafeId("CARF1334")),
      hasValidMatch = hasValidMatch
    )

  def orgWithUtrUserAnswers(hasValidMatch: Boolean = true): UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(OrgWithUtr), safeId = Some(SafeId("CARF1334")), hasValidMatch = hasValidMatch)
      .withPage(IsThisYourBusinessPage, testIsThisYourBusinessPageDetails)
      .withPage(FirstContactNamePage, testName)
      .withPage(FirstContactEmailPage, testEmail)
      .withPage(OrganisationHaveSecondContactPage, false)

  val orgWithoutIdUserAnswers: UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(OrgWithoutId), safeId = Some(SafeId("CARF1334")))
      .withPage(FirstContactNamePage, testName)
      .withPage(FirstContactEmailPage, testEmail)
      .withPage(OrganisationHaveSecondContactPage, false)

  def indWithNinoUserAnswers(hasValidMatch: Boolean = true): UserAnswers =
    emptyUserAnswers
      .copy(
        journeyType = Some(IndWithNino),
        safeId = Some(SafeId("CARF1334")),
        hasValidMatch = hasValidMatch
      )
      .withPage(WhatIsYourNameIndividualPage, Name(testName, testName))
      .withPage(IndividualEmailPage, testEmail)

  lazy val cyaRoute: String = routes.CheckYourAnswersController.onPageLoad().url
  def onwardRoute           = Call("GET", "/foo")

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

  val testSection: Section = Section("TEST SECTION NAME", Seq(testRow))

  "Check Your Answers Controller" - {
    "onPageLoad" - {
      "when journey is org with utr" - {
        "must return OK and the correct view for a GET when all answers have been answered as expected" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                    = FakeRequest(GET, cyaRoute)
          val view: CheckYourAnswersView = application.injector.instanceOf[CheckYourAnswersView]
          val result: Future[Result]     = route(application, request).value

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(Seq(testSection, testSection, testSection))(
            request,
            messages(application)
          ).toString
        }

        "must redirect to the some information is missing page when match flag is set to false but user tries to access this page" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers(false)
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url

          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers(false)))(any())
          verify(mockCYAHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers(false)))(any())
          verify(mockCYAHelper, times(1)).getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers(false)))(any())
        }

        "must redirect to information missing page for a GET when business details are missing" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())).thenReturn(None)
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
        }

        "must redirect to information missing page for a GET when any required first contact details are missing" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())).thenReturn(None)
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
        }

        "must redirect to information missing page for a GET when any required second contact details are missing" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())).thenReturn(None)

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).getSecondContactDetailsSectionMaybe(eqTo(orgWithUtrUserAnswers()))(any())
        }
      }

      "when journey is individual with NINO" - {
        "must return OK and the correct view for a GET when all answers have been answered as expected" in new Setup(
          AffinityGroup.Individual,
          indWithNinoUserAnswers()
        ) {
          when(mockCYAHelper.indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                    = FakeRequest(GET, cyaRoute)
          val view: CheckYourAnswersView = application.injector.instanceOf[CheckYourAnswersView]
          val result: Future[Result]     = route(application, request).value

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(Seq(testSection, testSection, testSection))(
            request,
            messages(application)
          ).toString
        }

        "must redirect to the some information is missing page when match flag is set to false but user tries to access this page" in new Setup(
          AffinityGroup.Individual,
          indWithNinoUserAnswers(false)
        ) {
          when(mockCYAHelper.indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(indWithNinoUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url

          verify(mockCYAHelper, times(1)).indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers(false)))(
            any()
          )
          verify(mockCYAHelper, times(1)).indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers(false)))(any())
          verify(mockCYAHelper, times(1)).indContactDetailsMaybe(eqTo(indWithNinoUserAnswers(false)))(any())
        }

        "must redirect to information missing page for a GET when 'registration details' data is missing" in new Setup(
          AffinityGroup.Individual,
          indWithNinoUserAnswers()
        ) {
          when(mockCYAHelper.indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(None)
          when(mockCYAHelper.indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                    = FakeRequest(GET, cyaRoute)
          val view: CheckYourAnswersView = application.injector.instanceOf[CheckYourAnswersView]
          val result: Future[Result]     = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
        }

        "must redirect to information missing page for a GET when 'your details' data is missing" in new Setup(
          AffinityGroup.Individual,
          indWithNinoUserAnswers()
        ) {
          when(mockCYAHelper.indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())).thenReturn(None)
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
        }

        "must redirect to information missing page for a GET when any required first contact details are missing" in new Setup(
          AffinityGroup.Individual,
          indWithNinoUserAnswers()
        ) {
          when(mockCYAHelper.indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())).thenReturn(None)

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).indWithNinoRegistrationDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).indWithNinoYourDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).indContactDetailsMaybe(eqTo(indWithNinoUserAnswers()))(any())
        }
      }

      "when journey is sole trader with utr" - {
        "must return OK and the correct view for a GET when all answers have been answered as expected" in new Setup(
          AffinityGroup.Individual,
          stWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithUtrUserAnswers()))(any())).thenReturn(Some(testSection))

          val request                    = FakeRequest(GET, cyaRoute)
          val view: CheckYourAnswersView = application.injector.instanceOf[CheckYourAnswersView]
          val result: Future[Result]     = route(application, request).value

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(Seq(testSection, testSection))(
            request,
            messages(application)
          ).toString
        }

        "must redirect to the some information is missing page when match flag is set to false but user tries to access this page" in new Setup(
          AffinityGroup.Individual,
          stWithUtrUserAnswers(false)
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithUtrUserAnswers(false)))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url

          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers(false)))(any())
          verify(mockCYAHelper, times(1)).indContactDetailsMaybe(eqTo(stWithUtrUserAnswers(false)))(any())
        }

        "must redirect to information missing page for a GET when 'business details' data is missing" in new Setup(
          AffinityGroup.Individual,
          stWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers()))(any())).thenReturn(None)
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithUtrUserAnswers()))(any())).thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).indContactDetailsMaybe(eqTo(stWithUtrUserAnswers()))(any())
        }

        "must redirect to information missing page for a GET when any required first contact details are missing" in new Setup(
          AffinityGroup.Individual,
          stWithUtrUserAnswers()
        ) {
          when(mockCYAHelper.getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithUtrUserAnswers()))(any())).thenReturn(None)

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getBusinessDetailsSectionMaybe(eqTo(stWithUtrUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).indContactDetailsMaybe(eqTo(stWithUtrUserAnswers()))(any())
        }
      }

      "when journey is sole trader without id" - {
        "must return OK and the correct view for a GET when all answers have been answered as expected" in new Setup(
          AffinityGroup.Individual,
          stWithoutIdUserAnswers()
        ) {
          when(mockCYAHelper.indWithoutIdYourDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                    = FakeRequest(GET, cyaRoute)
          val view: CheckYourAnswersView = application.injector.instanceOf[CheckYourAnswersView]
          val result: Future[Result]     = route(application, request).value

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(Seq(testSection, testSection))(
            request,
            messages(application)
          ).toString
        }

        "must redirect to information missing page for a GET when 'business details' data is missing" in new Setup(
          AffinityGroup.Individual,
          stWithoutIdUserAnswers()
        ) {
          when(mockCYAHelper.indWithoutIdYourDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any())).thenReturn(None)
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).indWithoutIdYourDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any())
          verify(mockCYAHelper, times(0)).indContactDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any())
        }

        "must redirect to information missing page for a GET when any required first contact details are missing" in new Setup(
          AffinityGroup.Individual,
          stWithoutIdUserAnswers()
        ) {
          when(mockCYAHelper.indWithoutIdYourDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.indContactDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any())).thenReturn(None)

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).indWithoutIdYourDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any())
          verify(mockCYAHelper, times(1)).indContactDetailsMaybe(eqTo(stWithoutIdUserAnswers()))(any())
        }
      }

      "when journey is org without id" - {
        "must return OK and the correct view for a GET when all answers have been answered as expected" in new Setup(
          AffinityGroup.Organisation,
          orgWithoutIdUserAnswers
        ) {
          when(mockCYAHelper.getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))

          val request                    = FakeRequest(GET, cyaRoute)
          val view: CheckYourAnswersView = application.injector.instanceOf[CheckYourAnswersView]
          val result: Future[Result]     = route(application, request).value

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(Seq(testSection, testSection, testSection))(
            request,
            messages(application)
          ).toString
        }

        "must redirect to information missing page for a GET when business details are missing" in new Setup(
          AffinityGroup.Organisation,
          orgWithoutIdUserAnswers
        ) {
          when(mockCYAHelper.getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any())).thenReturn(None)
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any())
          verify(mockCYAHelper, times(0)).getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())
          verify(mockCYAHelper, times(0)).getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())
        }

        "must redirect to information missing page for a GET when any required first contact details are missing" in new Setup(
          AffinityGroup.Organisation,
          orgWithoutIdUserAnswers
        ) {
          when(mockCYAHelper.getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())).thenReturn(None)
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any())
          verify(mockCYAHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())
          verify(mockCYAHelper, times(0)).getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())
        }

        "must redirect to information missing page for a GET when any required second contact details are missing" in new Setup(
          AffinityGroup.Organisation,
          orgWithoutIdUserAnswers
        ) {
          when(mockCYAHelper.getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any()))
            .thenReturn(Some(testSection))
          when(mockCYAHelper.getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())).thenReturn(None)

          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
          verify(mockCYAHelper, times(1)).getOrgWithoutIdDetailsMaybe(eqTo(orgWithoutIdUserAnswers))(any())
          verify(mockCYAHelper, times(1)).getFirstContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())
          verify(mockCYAHelper, times(1)).getSecondContactDetailsSectionMaybe(eqTo(orgWithoutIdUserAnswers))(any())
        }
      }

      "when journey type is missing from user answers" - {
        "should redirect to some information is missing" in new Setup(
          AffinityGroup.Individual,
          emptyUserAnswers
        ) {
          val request                = FakeRequest(GET, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)               mustEqual SEE_OTHER
          redirectLocation(result).get mustEqual routes.InformationMissingController.onPageLoad().url
        }
      }
    }

    "onSubmit" - {
      "when the service call is successful" - {
        "must email, audit and redirect to the confirmation page for org with answers" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          val subscriptionId = SubscriptionId("XCARF1234567890")

          when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers()))
          when(mockSessionRepository.set(argThat(ua => ua.subscriptionId.contains(subscriptionId))))
            .thenReturn(Future.successful(true))
          when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers()))(any(), any()))
            .thenReturn(ResultT.fromValue(subscriptionId))
          when(mockCYAHelper.getUserPostcode(eqTo(orgWithUtrUserAnswers())))
            .thenReturn(ResultT.fromValue(testBusinessDetails.address.postalCode))
          when(mockCYAHelper.getUserIsAbroad(eqTo(orgWithUtrUserAnswers())))
            .thenReturn(ResultT.fromValue(false))
          when(mockEmailService.sendEmails(any(), any())(any())).thenReturn(ResultT.fromValue(()))
          when(
            mockEnrolmentService.enrol(
              ArgumentMatchers.eq(subscriptionId),
              ArgumentMatchers.eq(testBusinessDetails.address.postalCode),
              ArgumentMatchers.eq(false)
            )(any(), any())
          ).thenReturn(ResultT.fromValue(()))

          when(
            mockAuditService.auditRegistration(
              eqTo(orgWithUtrUserAnswers()),
              eqTo(OrgWithUtr),
              eqTo(AffinityGroup.Organisation)
            )(any())
          ).thenReturn(ResultT.fromValue(()))

          val request                = FakeRequest(POST, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.RegistrationConfirmationController
            .onPageLoad()
            .url

          verify(mockCYAHelper).getUserPostcode(ArgumentMatchers.eq(orgWithUtrUserAnswers()))
          verify(mockEmailService, times(1)).sendEmails(any(), any())(any())
          verify(mockAuditService, times(1)).auditRegistration(any(), any(), any())(any())
        }
      }

      "when the service call is NOT successful" - {
        "must redirect to the journey recovery page and not send emails or audits" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers()))

          when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers()))(any(), any()))
            .thenReturn(ResultT.fromError(InternalServerError))

          val request                = FakeRequest(POST, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url

          verify(mockEmailService, times(0)).sendEmails(any(), any())(any())
          verify(mockAuditService, times(0)).auditRegistration(any(), any(), any())(any())
        }

        "must redirect to the individual already registered page and not send emails or audits when user is already registered" in new Setup(
          AffinityGroup.Individual,
          indWithNinoUserAnswers()
        ) {
          when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(indWithNinoUserAnswers()))(any()))
            .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers()))
          when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers()))(any(), any()))
            .thenReturn(ResultT.fromError(AlreadyRegisteredError))

          val request                = FakeRequest(POST, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual onwardRoute.url

          verify(mockEmailService, times(0)).sendEmails(any(), any())(any())
          verify(mockAuditService, times(0)).auditRegistration(any(), any(), any())(any())
        }

        "must redirect to journey recovery page when registerForWithoutIdJourneys returns left" in new Setup(
          AffinityGroup.Individual,
          stWithoutIdUserAnswers()
        ) {

          when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(stWithoutIdUserAnswers()))(any()))
            .thenReturn(ResultT.fromError(InternalServerError))

          val request                = FakeRequest(POST, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
        }

        "must redirect to journey recovery page when getUserPostcode returns a data error" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers()
        ) {
          val subscriptionId = SubscriptionId("XCARF1234567890")

          when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(orgWithUtrUserAnswers()))(any()))
            .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers()))
          when(mockSessionRepository.set(argThat(ua => ua.subscriptionId.contains(subscriptionId))))
            .thenReturn(Future.successful(true))
          when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers()))(any(), any()))
            .thenReturn(ResultT.fromValue(subscriptionId))
          when(mockCYAHelper.getUserPostcode(eqTo(orgWithUtrUserAnswers())))
            .thenReturn(ResultT.fromError(DataError))
          when(
            mockEnrolmentService.enrol(
              ArgumentMatchers.eq(subscriptionId),
              ArgumentMatchers.eq(testBusinessDetails.address.postalCode),
              ArgumentMatchers.eq(false)
            )(any(), any())
          )
            .thenReturn(ResultT.fromValue(()))

          val request                = FakeRequest(POST, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url

          verify(mockCYAHelper).getUserPostcode(ArgumentMatchers.eq(orgWithUtrUserAnswers()))
        }
      }

      "when the user does not have a valid match but is on a with id journey" - {
        "redirect them to the some information is missing page and don't make any api calls" in new Setup(
          AffinityGroup.Organisation,
          orgWithUtrUserAnswers(false)
        ) {
          val subscriptionId = SubscriptionId("XCARF1234567890")

          when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(orgWithUtrUserAnswers(false)))(any()))
            .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers(false)))
          when(mockSessionRepository.set(argThat(ua => ua.subscriptionId.contains(subscriptionId))))
            .thenReturn(Future.successful(true))
          when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers(false)))(any(), any()))
            .thenReturn(ResultT.fromValue(subscriptionId))
          when(mockCYAHelper.getUserPostcode(eqTo(orgWithUtrUserAnswers(false))))
            .thenReturn(ResultT.fromValue(testBusinessDetails.address.postalCode))
          when(mockCYAHelper.getUserIsAbroad(eqTo(orgWithUtrUserAnswers(false))))
            .thenReturn(ResultT.fromValue(false))
          when(
            mockEnrolmentService.enrol(
              ArgumentMatchers.eq(subscriptionId),
              ArgumentMatchers.eq(testBusinessDetails.address.postalCode),
              ArgumentMatchers.eq(false)
            )(any(), any())
          )
            .thenReturn(ResultT.fromValue(()))

          val request                = FakeRequest(POST, cyaRoute)
          val result: Future[Result] = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url

          verify(mockRegistrationService, times(0)).registerForWithoutIdJourneys(any())(any())
          verify(mockSessionRepository, times(0)).set(any())
          verify(mockSubscriptionService, times(0)).subscribe(any())(any(), any())
          verify(mockCYAHelper, times(0)).getUserPostcode(any())
          verify(mockCYAHelper, times(0)).getUserIsAbroad(any())
          verify(mockEnrolmentService, times(0)).enrol(any(), any(), any())(any(), any())
        }
      }

      "when the audit service call returns an error the request should still be successful" in new Setup(
        AffinityGroup.Organisation,
        orgWithUtrUserAnswers()
      ) {
        val subscriptionId = SubscriptionId("XCARF1234567890")

        when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(orgWithUtrUserAnswers()))(any()))
          .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers()))
        when(mockSessionRepository.set(argThat(ua => ua.subscriptionId.contains(subscriptionId))))
          .thenReturn(Future.successful(true))
        when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers()))(any(), any()))
          .thenReturn(ResultT.fromValue(subscriptionId))
        when(mockCYAHelper.getUserPostcode(eqTo(orgWithUtrUserAnswers())))
          .thenReturn(ResultT.fromValue(testBusinessDetails.address.postalCode))
        when(mockCYAHelper.getUserIsAbroad(eqTo(orgWithUtrUserAnswers())))
          .thenReturn(ResultT.fromValue(false))
        when(mockEmailService.sendEmails(any(), any())(any())).thenReturn(ResultT.fromValue(()))
        when(
          mockEnrolmentService.enrol(
            ArgumentMatchers.eq(subscriptionId),
            ArgumentMatchers.eq(testBusinessDetails.address.postalCode),
            ArgumentMatchers.eq(false)
          )(any(), any())
        ).thenReturn(ResultT.fromValue(()))

        when(
          mockAuditService
            .auditRegistration(eqTo(orgWithUtrUserAnswers()), eqTo(OrgWithUtr), eqTo(AffinityGroup.Organisation))(any())
        ).thenReturn(ResultT.fromError(InternalServerError))

        val request                = FakeRequest(POST, cyaRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.RegistrationConfirmationController
          .onPageLoad()
          .url

        verify(mockCYAHelper).getUserPostcode(ArgumentMatchers.eq(orgWithUtrUserAnswers()))
        verify(mockEmailService, times(1)).sendEmails(any(), any())(any())
        verify(mockAuditService, times(1)).auditRegistration(any(), any(), any())(any())
      }

      "when the email service call returns an error the request should still be successful" in new Setup(
        AffinityGroup.Organisation,
        orgWithUtrUserAnswers()
      ) {
        val subscriptionId = SubscriptionId("XCARF1234567890")

        when(mockRegistrationService.registerForWithoutIdJourneys(eqTo(orgWithUtrUserAnswers()))(any()))
          .thenReturn(ResultT.fromValue(orgWithUtrUserAnswers()))
        when(mockSessionRepository.set(argThat(ua => ua.subscriptionId.contains(subscriptionId))))
          .thenReturn(Future.successful(true))
        when(mockSubscriptionService.subscribe(eqTo(orgWithUtrUserAnswers()))(any(), any()))
          .thenReturn(ResultT.fromValue(subscriptionId))
        when(mockCYAHelper.getUserPostcode(eqTo(orgWithUtrUserAnswers())))
          .thenReturn(ResultT.fromValue(testBusinessDetails.address.postalCode))
        when(mockCYAHelper.getUserIsAbroad(eqTo(orgWithUtrUserAnswers())))
          .thenReturn(ResultT.fromValue(false))
        when(mockEmailService.sendEmails(any(), any())(any())).thenReturn(ResultT.fromError(InternalServerError))
        when(
          mockEnrolmentService.enrol(
            ArgumentMatchers.eq(subscriptionId),
            ArgumentMatchers.eq(testBusinessDetails.address.postalCode),
            ArgumentMatchers.eq(false)
          )(any(), any())
        ).thenReturn(ResultT.fromValue(()))

        when(
          mockAuditService
            .auditRegistration(eqTo(orgWithUtrUserAnswers()), eqTo(OrgWithUtr), eqTo(AffinityGroup.Organisation))(any())
        ).thenReturn(ResultT.fromValue(()))

        val request                = FakeRequest(POST, cyaRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.RegistrationConfirmationController
          .onPageLoad()
          .url

        verify(mockCYAHelper).getUserPostcode(ArgumentMatchers.eq(orgWithUtrUserAnswers()))
        verify(mockEmailService, times(1)).sendEmails(any(), any())(any())
        verify(mockAuditService, times(1)).auditRegistration(any(), any(), any())(any())
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {
      val application = applicationBuilder(userAnswers = None).build()
      running(application) {
        val request = FakeRequest(GET, cyaRoute)
        val result  = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {
      val application = applicationBuilder(userAnswers = None).build()
      running(application) {
        val request = FakeRequest(POST, cyaRoute)

        val result = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

  }

  class Setup(affinityGroup: AffinityGroup, userAnswers: UserAnswers) {
    final val mockSubscriptionService = mock[SubscriptionService]
    final val mockCYAHelper           = mock[CheckYourAnswersHelper]
    final val mockEmailService        = mock[EmailService]
    final val mockRegistrationService = mock[RegistrationService]
    final val mockEnrolmentService    = mock[EnrolmentService]
    final val mockAuditService        = mock[AuditService]

    val application: Application =
      applicationBuilder(affinityGroup = affinityGroup, userAnswers = Some(userAnswers))
        .overrides(
          bind[EnrolmentService].toInstance(mockEnrolmentService),
          bind[SubscriptionService].toInstance(mockSubscriptionService),
          bind[RegistrationService].toInstance(mockRegistrationService),
          bind[AuditService].toInstance(mockAuditService),
          bind[EmailService].toInstance(mockEmailService),
          bind[CheckYourAnswersHelper].toInstance(mockCYAHelper),
          bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
          bind[Clock].toInstance(clock)
        )
        .build()
  }
}
