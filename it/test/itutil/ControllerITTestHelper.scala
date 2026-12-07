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

package itutil

import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.stubbing.StubMapping
import itutil.ApplicationWithWiremock
import models.{RichJsObject, UserAnswers}
import org.scalatest.TryValues.convertTryToSuccessOrFailure
import play.api.i18n.{Messages, MessagesApi}
import play.api.libs.json.*
import play.api.libs.ws.{writeableOf_JsValue, DefaultWSCookie, WSClient, WSResponse}
import play.api.test.FakeRequest
import queries.{Gettable, Settable}

import scala.concurrent.Future
import scala.util.{Failure, Success}

trait ControllerITTestHelper extends ApplicationWithWiremock {

  given messagesApi: MessagesApi = app.injector.instanceOf[MessagesApi]

  given messages: Messages = messagesApi.preferred(FakeRequest())

  def createClientRequestGet(client: WSClient, url: String): Future[WSResponse] =
    client
      .url(url)
      .withFollowRedirects(false)
      .addCookies(DefaultWSCookie("mdtp", authAndSessionCookie))
      .get()

  def createClientRequestPost(client: WSClient, url: String, json: JsValue): Future[WSResponse] =
    client
      .url(url)
      .addCookies(DefaultWSCookie("mdtp", authAndSessionCookie))
      .withHttpHeaders("X-Session-ID" -> "XKSDIL000000022", "Csrf-Token" -> "nocheck")
      .withFollowRedirects(false)
      .post(json)

  def isAuthorisedAndEnrolled: StubMapping =
    stubFor(
      post(urlPathEqualTo("/auth/authorise"))
        .willReturn(
          ok(
            s"""
               |{
               |  "internalId": "some-id",
               |  "email": "test@test.com",
               |  "allEnrolments": [],
               |  "affinityGroup" : "Organisation",
               |  "loginTimes": {
               |     "currentLogin": "2018-03-27T09:00:00.000Z",
               |     "previousLogin": "2018-03-01T12:00:00.000Z"
               |  }
               |}
             """.stripMargin
          )
        )
    )

  implicit class UserAnswersExtension(userAnswers: UserAnswers) {

    def withPage[T](page: Settable[T] & Gettable[T], value: T)(implicit
        writes: Writes[T],
        rds: Reads[T]
    ): UserAnswers = {
      val updatedData = userAnswers.data.setObject(page.path, Json.toJson(value)) match {
        case JsSuccess(jsValue, _) =>
          Success(jsValue)
        case JsError(errors)       =>
          Failure(JsResultException(errors))
      }
      userAnswers.copy(data = updatedData.success.value)
    }

    def withoutPage[T](page: Settable[T])(implicit writes: Writes[T]): UserAnswers =
      userAnswers.remove(page).success.value

  }

  //  def testUnauthorisedUser(url: String, optJson: Option[JsValue] = None): Unit = {
//    "the user is unauthenticated" - {
//      "redirect to gg-signin" in {
//        build.unauthorisedPrecondition
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status                         mustBe 303
//            res.header(HeaderNames.LOCATION).get must include("/bas-gateway/sign-in")
//          }
//        }
//      }
//    }
//
//    "the user is authorised and has a subscription with no dereg date" - {
//      "redirect to sdil home" in {
//        build.authorisedWithSdilSubscriptionNoDeRegDatePrecondition
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status                         mustBe 303
//            res.header(HeaderNames.LOCATION).get must include("/soft-drinks-industry-levy")
//          }
//        }
//      }
//    }
//
//    "the user is authorised but has an invalid role" - {
//      "redirect to sdil home" in {
//        build.authorisedWithInvalidRolePrecondition
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status                         mustBe 303
//            res.header(HeaderNames.LOCATION).get must include("/soft-drinks-industry-levy")
//          }
//        }
//      }
//    }
//
//    "the user is authorised but has an invalid rosm" - {
//      "redirect to index page" in {
//        build.authorisedWithSdilSubscriptionNoRosm
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status                         mustBe 303
//            res.header(HeaderNames.LOCATION).get must include("/soft-drinks-industry-levy")
//          }
//        }
//      }
//    }
//
//    "the user is authorised but has an invalid affinity group" - {
//      "redirect to sdil home" in {
//        build.authorisedWithInvalidAffinityPrecondition
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status                         mustBe 303
//            res.header(HeaderNames.LOCATION).get must include("/soft-drinks-industry-levy")
//          }
//        }
//      }
//    }
//
//    "the user is authorised but has no identifer" - {
//      "render the error page" in {
//        build.authorisedButInternalIdPrecondition
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status mustBe 500
//            val page = Jsoup.parse(res.body)
//            page.title() mustBe "Sorry, there is a problem with the service - Soft Drinks Industry Levy - GOV.UK"
//          }
//        }
//      }
//    }
//  }
//
//  def testAuthenticatedUserButNoUserAnswers(url: String, optJson: Option[JsValue] = None): Unit =
//    "the user is authenticated but has no user answers" - {
//      "redirect to registration controller" in {
//        build.commonPrecondition
//
//        remove(identifier)
//
//        WsTestClient.withClient { client =>
//          val result1 = optJson match {
//            case Some(json) => createClientRequestPOST(client, url, json)
//            case _          => createClientRequestGet(client, url)
//          }
//
//          whenReady(result1) { res =>
//            res.status                         mustBe 303
//            res.header(HeaderNames.LOCATION).get must include("/start")
//          }
//        }
//      }
//    }
}
