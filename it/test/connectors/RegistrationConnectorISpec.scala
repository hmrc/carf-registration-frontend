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

package connectors

import com.github.tomakehurst.wiremock.client.WireMock.{aResponse, post, stubFor, urlPathMatching}
import itutil.ApplicationWithWiremock
import models.error.ApiError
import models.responses.{RegisterIndividualWithIdResponse, RegisterOrganisationWithIdResponse, RegisterWithoutIdResponse}
import play.api.http.Status.{INTERNAL_SERVER_ERROR, NOT_FOUND, OK}
import play.api.libs.json.Json

class RegistrationConnectorISpec extends ApplicationWithWiremock {

  val connector: RegistrationConnector = app.injector.instanceOf[RegistrationConnector]

  "individualWithNino" - {
    "must successfully retrieve a name and address" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/nino"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(
                Json.toJson(validIndividualResponse).toString
              ) // TODO use string json instead as using a model doesn't test the json serialiser
          )
      )
      val result = connector.individualWithNino(validIndWithNinoRequestBody).value.futureValue
      result shouldBe Right(
        validIndividualResponse
      ) // TODO use string json instead as using a model doesn't test the json deserialiser
    }

    "must return a Json validation error if unexpected response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/nino"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson("invalid response").toString)
          )
      )
      val result = connector.individualWithNino(validIndWithNinoRequestBody).value.futureValue
      result shouldBe Left(ApiError.JsonValidationError)
    }

    "must return a not found error if 404 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/nino"))
          .willReturn(
            aResponse()
              .withStatus(NOT_FOUND)
              .withBody(Json.toJson("test_body").toString)
          )
      )
      val result = connector.individualWithNino(validIndWithNinoRequestBody).value.futureValue
      result shouldBe Left(ApiError.NotFoundError)
    }

    "must return an internal server error if 500 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/nino"))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody(Json.toJson("test_body").toString)
          )
      )
      val result = connector.individualWithNino(validIndWithNinoRequestBody).value.futureValue
      result shouldBe Left(ApiError.InternalServerError)
    }
  }

  "individualWithUtr" - {
    "must successfully retrieve a Sole Trader's first and last name and address" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/utr"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson(validIndividualResponse).toString)
          )
      )
      val result = connector.individualWithUtr(validIndWithUtrRequestBody).value.futureValue
      result shouldBe Right(validIndividualResponse)
    }

    "must return a Json validation error if unexpected response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/utr"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson("invalid response").toString)
          )
      )
      val result = connector.individualWithUtr(validIndWithUtrRequestBody).value.futureValue
      result shouldBe Left(ApiError.JsonValidationError)
    }

    "must return a not found error if 404 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/utr"))
          .willReturn(
            aResponse()
              .withStatus(NOT_FOUND)
              .withBody(Json.toJson("test_body").toString)
          )
      )
      val result = connector.individualWithUtr(validIndWithUtrRequestBody).value.futureValue
      result shouldBe Left(ApiError.NotFoundError)
    }

    "must return an internal server error if 500 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual/utr"))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody(Json.toJson("test_body").toString)
          )
      )
      val result = connector.individualWithUtr(validIndWithUtrRequestBody).value.futureValue
      result shouldBe Left(ApiError.InternalServerError)
    }
  }

  "organisationWithUtrNonAutoMatch" - {
    "must successfully retrieve a name and address" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/user-entered"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson(validOrganisationResponse).toString)
          )
      )

      val result = connector.organisationWithUtrNonAutoMatch(validOrganisationNonAutoMatchRequestBody).value.futureValue

      result shouldBe Right(validOrganisationResponse)
    }

    "must return a Json validation error if unexpected response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/user-entered"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson("invalid response").toString)
          )
      )

      val result = connector.organisationWithUtrNonAutoMatch(validOrganisationNonAutoMatchRequestBody).value.futureValue

      result shouldBe Left(ApiError.JsonValidationError)
    }

    "must return a not found error if 404 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/user-entered"))
          .willReturn(
            aResponse()
              .withStatus(NOT_FOUND)
              .withBody(Json.toJson("test_body").toString)
          )
      )

      val result = connector.organisationWithUtrNonAutoMatch(validOrganisationNonAutoMatchRequestBody).value.futureValue

      result shouldBe Left(ApiError.NotFoundError)
    }

    "must return an internal server error if 500 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/user-entered"))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody(Json.toJson("test_body").toString)
          )
      )

      val result = connector.organisationWithUtrNonAutoMatch(validOrganisationNonAutoMatchRequestBody).value.futureValue

      result shouldBe Left(ApiError.InternalServerError)
    }
  }

  "organisationWithUtrCtAutoMatch" - {
    "must successfully retrieve a name and address" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/ct-auto-match"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson(validOrganisationResponse).toString)
          )
      )

      val result = connector.organisationWithUtrCTAutoMatch(validOrganisationCTAutoMatchRequestBody).value.futureValue

      result shouldBe Right(validOrganisationResponse)
    }

    "must return a Json validation error if unexpected response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/ct-auto-match"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson("invalid response").toString)
          )
      )

      val result = connector.organisationWithUtrCTAutoMatch(validOrganisationCTAutoMatchRequestBody).value.futureValue

      result shouldBe Left(ApiError.JsonValidationError)
    }

    "must return a not found error if 404 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/ct-auto-match"))
          .willReturn(
            aResponse()
              .withStatus(NOT_FOUND)
              .withBody(Json.toJson("test_body").toString)
          )
      )

      val result = connector.organisationWithUtrCTAutoMatch(validOrganisationCTAutoMatchRequestBody).value.futureValue

      result shouldBe Left(ApiError.NotFoundError)
    }

    "must return an internal server error if 500 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation/utr/ct-auto-match"))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody(Json.toJson("test_body").toString)
          )
      )

      val result = connector.organisationWithUtrCTAutoMatch(validOrganisationCTAutoMatchRequestBody).value.futureValue

      result shouldBe Left(ApiError.InternalServerError)
    }
  }

  "individualWithoutId" - {
    "must successfully retrieve the minimal response (safeId)" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual-without-id"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson(validWithoutIdResponse).toString)
          )
      )

      val result = connector.registerIndividualWithoutId(validIndWithoutIdRequest).value.futureValue
      result shouldBe Right(validWithoutIdResponse)
    }

    "must return a Json validation error if unexpected response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual-without-id"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson("invalid response").toString)
          )
      )

      val result = connector.registerIndividualWithoutId(validIndWithoutIdRequest).value.futureValue
      result shouldBe Left(ApiError.JsonValidationError)
    }

    "must return an internal server error if 500 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/individual-without-id"))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody(Json.toJson("test_body").toString)
          )
      )

      val result = connector.registerIndividualWithoutId(validIndWithoutIdRequest).value.futureValue
      result shouldBe Left(ApiError.InternalServerError)
    }
  }

  "organisationWithoutId" - {
    "must successfully retrieve the minimal response (safeId)" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation-without-id"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson(validWithoutIdResponse).toString)
          )
      )

      val result = connector.registerOrganisationWithoutId(validOrgWithoutIdRequest).value.futureValue
      result shouldBe Right(validWithoutIdResponse)
    }

    "must return a Json validation error if unexpected response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation-without-id"))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(Json.toJson("invalid response").toString)
          )
      )

      val result = connector.registerOrganisationWithoutId(validOrgWithoutIdRequest).value.futureValue
      result shouldBe Left(ApiError.JsonValidationError)
    }

    "must return an internal server error if 500 status response is returned from backend" in {
      stubFor(
        post(urlPathMatching("/carf-account/organisation-without-id"))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody(Json.toJson("test_body").toString)
          )
      )

      val result = connector.registerOrganisationWithoutId(validOrgWithoutIdRequest).value.futureValue
      result shouldBe Left(ApiError.InternalServerError)
    }
  }

}
