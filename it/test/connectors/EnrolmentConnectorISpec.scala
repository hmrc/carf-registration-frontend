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

package connectors

import com.github.tomakehurst.wiremock.client.WireMock.*
import itutil.ApplicationWithWiremock
import models.error.ApiError
import models.requests.{EnrolmentRequest, Identifier, Verifier}
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.matchers.should.Matchers
import play.api.http.Status.{BAD_REQUEST, INTERNAL_SERVER_ERROR, NO_CONTENT}
import play.api.libs.json.{JsValue, Json}
import uk.gov.hmrc.http.HeaderCarrier

class EnrolmentConnectorISpec extends ApplicationWithWiremock {
  
  val connector: EnrolmentConnector = app.injector.instanceOf[EnrolmentConnector]
  
  val enrolmentRequestValid = EnrolmentRequest(
    Seq(Identifier("CARFID", testCarfId)),
    Seq(
      Verifier("PostCode", "N15 2FY"),
      Verifier("IsAbroad", "N")
    )
  )
  
  "createEnrolment" - {
    "must successfully receive NO Content response (And make a call once)" in {

      stubFor(
        put(urlPathMatching(createEnrolmentUrl))
          .withRequestBody(equalToJson(enrolmentRequestValidAsJson.toString))
          .willReturn(
            aResponse()
              .withStatus(NO_CONTENT)
          )
      )

      val result = connector.createEnrolment(enrolmentRequestValid).value.futureValue

      assert(result.isRight)

      verify(
        1,
        putRequestedFor(urlPathMatching(createEnrolmentUrl))
          .withRequestBody(equalToJson(enrolmentRequestValidAsJson.toString))
      )

    }

    "must return Left when a Bad Request response status is received (And make a call once)" in {
      stubFor(
        put(urlPathMatching(createEnrolmentUrl))
          .willReturn(
            aResponse()
              .withStatus(BAD_REQUEST)
              .withBody("Provided service name is not in services-to-activate or No group ID in active auth session")
          )
      )

      val result = connector.createEnrolment(enrolmentRequestValid).value.futureValue

      result shouldBe Left(ApiError.BadRequestError)

      verify(
        1,
        putRequestedFor(urlPathMatching(createEnrolmentUrl))
          .withRequestBody(equalToJson(enrolmentRequestValidAsJson.toString))
      )
    }

    "must return Left when a Internal Server Error response status is received (And make three total calls)" in {
      stubFor(
        put(urlPathMatching(createEnrolmentUrl))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody("Unexpected response")
          )
      )

      val result = connector.createEnrolment(enrolmentRequestValid).value.futureValue

      result shouldBe Left(ApiError.InternalServerError)

      verify(
        3,
        putRequestedFor(urlPathMatching(createEnrolmentUrl))
          .withRequestBody(equalToJson(enrolmentRequestValidAsJson.toString))
      )
    }
  }
}
