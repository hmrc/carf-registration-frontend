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

package controllers

import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.stubbing.StubMapping
import itutil.ControllerITTestHelper
import models.JourneyType.{IndWithNino, IndWithUtr, IndWithoutId, OrgWithUtr, OrgWithoutId}
import models.RegistrationType.LimitedCompany
import models.{BusinessDetails, IndWithoutIdAddressNonUk, IsThisYourBusinessPageDetails, Name, SafeId, UserAnswers}
import org.jsoup.Jsoup
import org.scalatest.matchers.must.Matchers.mustBe
import pages.individual.{IndividualEmailPage, IndividualHavePhonePage, WhatIsYourNameIndividualPage}
import pages.individualWithoutId.{IndWithoutIdAddressNonUkPage, IndWithoutIdDateOfBirthPage, IndWithoutNinoNamePage, WhereDoYouLivePage}
import pages.orgWithoutId.{OrgWithoutIdBusinessNamePage, OrganisationBusinessAddressPage}
import pages.organisation.*
import pages.{IsThisYourBusinessPage, RegistrationTypePage}
import play.api.http.HeaderNames
import play.api.http.Status.*
import play.api.libs.json.{JsNull, JsValue, Json}
import play.api.test.WsTestClient

import java.time.LocalDate

class CheckYourAnswersControllerISpec extends ControllerITTestHelper {

  val route = "/register/check-answers"

  val testUserAnswersWithBusinessDetails: UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(OrgWithUtr), hasValidMatch = true, safeId = Some(SafeId(testSafeId)))
      .withPage(
        IsThisYourBusinessPage,
        IsThisYourBusinessPageDetails(
          businessDetails =
            BusinessDetails(name = "TEST NAME", address = testAddressRegistrationResponse, safeId = testSafeId),
          pageAnswer = Some(true)
        )
      )
      .withPage(FirstContactNamePage, "test name")
      .withPage(FirstContactEmailPage, "test email")
      .withPage(FirstContactPhonePage, false)
      .withPage(OrganisationHaveSecondContactPage, false)

  val testUserAnswersForIndWithNino: UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(IndWithNino), hasValidMatch = true, safeId = Some(SafeId(testSafeId)))
      .withPage(WhatIsYourNameIndividualPage, Name(firstName = "Moises", lastName = "Acheampong"))
      .withPage(IndividualEmailPage, "test email")
      .withPage(IndividualHavePhonePage, false)

  val testUserAnswersForIndWithUtr: UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(IndWithUtr), hasValidMatch = true, safeId = Some(SafeId(testSafeId)))
      .withPage(
        IsThisYourBusinessPage,
        IsThisYourBusinessPageDetails(
          businessDetails =
            BusinessDetails(name = "TEST NAME", address = testAddressRegistrationResponse, safeId = testSafeId),
          pageAnswer = Some(true)
        )
      )
      .withPage(WhatIsYourNamePage, Name(firstName = "Moises", lastName = "Acheampong"))
      .withPage(WhatIsTheNameOfYourBusinessPage, "test business name")
      .withPage(IndividualEmailPage, "test email")
      .withPage(IndividualHavePhonePage, false)

  val testUserAnswersForIndWithoutId: UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(IndWithoutId))
      .withPage(IndWithoutNinoNamePage, Name(firstName = "Timmy", lastName = "Palmer"))
      .withPage(IndWithoutIdDateOfBirthPage, LocalDate.of(1990, 1, 1))
      .withPage(WhereDoYouLivePage, false)
      .withPage(IndWithoutIdAddressNonUkPage, testIndWithoutAddressNonUk)
      .withPage(IndividualEmailPage, "test email")
      .withPage(IndividualHavePhonePage, false)

  val testUserAnswersForOrgWithoutId: UserAnswers =
    emptyUserAnswers
      .copy(journeyType = Some(OrgWithoutId))
      .withPage(OrgWithoutIdBusinessNamePage, "test business name")
      .withPage(OrganisationBusinessAddressPage, testBusinessAddress)
      .withPage(RegistrationTypePage, LimitedCompany)
      .withPage(FirstContactNamePage, "test name")
      .withPage(FirstContactEmailPage, "test email")
      .withPage(FirstContactPhonePage, false)
      .withPage(OrganisationHaveSecondContactPage, false)

  def stubSubscriptionCall: StubMapping =
    stubFor(
      post(urlPathMatching("/carf-account/subscription/subscribe"))
        .willReturn(
          aResponse()
            .withStatus(OK)
            .withBody(validSubscriptionResponseJson)
        )
    )

  def stubSubscriptionFailureCall: StubMapping =
    stubFor(
      post(urlPathMatching("/carf-account/subscription/subscribe"))
        .willReturn(
          aResponse()
            .withStatus(INTERNAL_SERVER_ERROR)
        )
    )

  def stubEnrolmentCall(expectedBody: JsValue): StubMapping =
    stubFor(
      put(urlPathMatching(createEnrolmentUrl))
        .withRequestBody(equalToJson(expectedBody.toString))
        .willReturn(
          aResponse()
            .withStatus(NO_CONTENT)
        )
    )

  def stubEmailRequest(status: Int): Unit = stubFor(
    post(urlPathEqualTo("/hmrc/email")).willReturn(aResponse().withStatus(status))
  )

  def stubEnrolmentCallAbroad: StubMapping =
    stubFor(
      put(urlPathMatching(createEnrolmentUrl))
        .withRequestBody(equalToJson(enrolmentRequestValidAbroadAsJson.toString))
        .willReturn(
          aResponse()
            .withStatus(NO_CONTENT)
        )
    )

  def stubRegistrationCall(urlEnd: String): StubMapping =
    stubFor(
      post(urlPathMatching(s"/carf-account/$urlEnd"))
        .willReturn(
          aResponse()
            .withStatus(OK)
            .withBody(Json.toJson(validOrganisationResponse).toString)
        )
    )

  "GET " + routes.CheckYourAnswersController.onPageLoad().url - {
    "when there are no userAnswers for the user" - {
      "should redirect to the journey recovery page" in {
        isAuthorisedAndEnrolled

        WsTestClient.withClient { client =>
          val result = createClientRequestGet(client, baseUrl + route)

          whenReady(result) { res =>
            res.status                       mustBe 303
            res.header(HeaderNames.LOCATION) mustBe Some(routes.JourneyRecoveryController.onPageLoad().url)
          }
        }
      }
    }

    "when the userAnswers contains no data" - {
      "should redirect to the some information is missing page" in {
        isAuthorisedAndEnrolled
        setAnswers(emptyUserAnswers)

        WsTestClient.withClient { client =>
          val result = createClientRequestGet(client, baseUrl + route)

          whenReady(result) { res =>
            res.status                       mustBe 303
            res.header(HeaderNames.LOCATION) mustBe Some(routes.InformationMissingController.onPageLoad().url)
          }
        }
      }
    }

    "when userAnswers contains all relevant data" - {
      "should render the page" in {
        isAuthorisedAndEnrolled
        setAnswers(testUserAnswersWithBusinessDetails)

        WsTestClient.withClient { client =>
          val result = createClientRequestGet(client, baseUrl + route)

          whenReady(result) { res =>
            res.status mustBe OK
            val page = Jsoup.parse(res.body)
            page.title.contains(messages("checkYourAnswers.title"))                                    mustBe true
            page.body.toString.contains(messages("checkYourAnswers.summaryListTitle.businessDetails")) mustBe true
          }
        }
      }
    }
  }

  "POST " + routes.CheckYourAnswersController.onPageLoad().url - {

    "when there are no userAnswers for the user" - {
      "should redirect to the journey recovery page" in {
        isAuthorisedAndEnrolled

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe 303
            res.header(HeaderNames.LOCATION) mustBe Some(routes.JourneyRecoveryController.onPageLoad().url)
          }
        }
      }
    }

    "when user answers are empty for the user" - {
      "should redirect to the some information missing page" in {
        isAuthorisedAndEnrolled
        setAnswers(emptyUserAnswers)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe 303
            res.header(HeaderNames.LOCATION) mustBe Some(routes.InformationMissingController.onPageLoad().url)
          }
        }
      }
    }

    "when a With ID user is missing the hasValidMatch flag from user answers" - {
      "should redirect the user to the Information Missing Page" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCall(enrolmentRequestNoPostcodeValidAsJson)
        setAnswers(testUserAnswersForIndWithNino.copy(hasValidMatch = false))

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.InformationMissingController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(0, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(0, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
        }
      }

    }

    "when userAnswers contains all relevant data" - {
      "should subscribe and enrol the user when they are a ct auto match user" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCall(enrolmentRequestValidAsJson)
        setAnswers(testUserAnswersWithBusinessDetails)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.RegistrationConfirmationController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(1, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
          verify(1, postRequestedFor(urlEqualTo("/hmrc/email")))
        }
      }

      "should subscribe and enrol the user when they are an individual with nino user" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCall(enrolmentRequestNoPostcodeValidAsJson)
        setAnswers(testUserAnswersForIndWithNino)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.RegistrationConfirmationController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(1, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
        }
      }

      "should subscribe and enrol the user when they are an individual with utr user" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCall(enrolmentRequestValidAsJson)
        setAnswers(testUserAnswersForIndWithUtr)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.RegistrationConfirmationController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(1, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
        }
      }

      "should register, subscribe and enrol the user when they are an org without id user" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCallAbroad
        stubRegistrationCall("organisation-without-id")
        setAnswers(testUserAnswersForOrgWithoutId)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.RegistrationConfirmationController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/organisation-without-id")))
          verify(1, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
        }
      }

      "should register, subscribe and enrol the user when they are an individual without id user" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCallAbroad
        stubRegistrationCall("individual-without-id")
        setAnswers(testUserAnswersForIndWithoutId)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.RegistrationConfirmationController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/individual-without-id")))
          verify(1, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
        }
      }

      "should subscribe, enrol and redirect the user even when emails fail" in {
        isAuthorisedAndEnrolled
        stubSubscriptionCall
        stubEnrolmentCall(enrolmentRequestNoPostcodeValidAsJson)
        setAnswers(testUserAnswersForIndWithNino)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe SEE_OTHER
            res.header(HeaderNames.LOCATION) mustBe Some(routes.RegistrationConfirmationController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(1, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
          verify(1, postRequestedFor(urlEqualTo("/hmrc/email")))
        }
      }

      "should not, enrol or redirect the user even when create subscription fail" in {
        isAuthorisedAndEnrolled
        stubSubscriptionFailureCall
        stubEnrolmentCall(enrolmentRequestNoPostcodeValidAsJson)
        setAnswers(testUserAnswersForIndWithNino)
        stubEmailRequest(ACCEPTED)

        WsTestClient.withClient { client =>
          val result = createClientRequestPost(client, baseUrl + route, JsNull)

          whenReady(result) { res =>
            res.status                       mustBe 303
            res.header(HeaderNames.LOCATION) mustBe Some(routes.JourneyRecoveryController.onPageLoad().url)
          }

          verify(1, postRequestedFor(urlEqualTo("/auth/authorise")))
          verify(1, postRequestedFor(urlEqualTo("/carf-account/subscription/subscribe")))
          verify(0, putRequestedFor(urlEqualTo("/tax-enrolments/service/HMRC-CARF-ORG/enrolment")))
          verify(0, postRequestedFor(urlEqualTo("/hmrc/email")))
        }
      }
    }
  }
}
