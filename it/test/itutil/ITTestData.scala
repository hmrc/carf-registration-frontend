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

import models.countries.Country
import models.requests.*
import models.responses.{AddressRegistrationResponse, RegisterIndividualWithIdResponse, RegisterOrganisationWithIdResponse, RegisterWithoutIdResponse}
import models.{IndWithoutIdAddressNonUk, OrganisationBusinessAddress, SendEmailRequest}
import play.api.libs.json.{JsValue, Json}

trait ITTestData {

  val testSafeId: String    = "XE0000123456789"
  val userAnswersId: String = "some-id"
  val testCarfId: String    = "CARF123456"

  val sessionId              = "sessionId-eb3158c2-0aff-4ce8-8d1b-f2208ace52fe"
  val AUTHORIZE_HEADER_VALUE =
    "Bearer BXQ3/Treo4kQCZvVcCqKPhhpBYpRtQQKWTypn1WBfRHWUopu5V/IFWF5phY/fymAP1FMqQR27MmCJxb50Hi5GD6G3VMjMtSLu7TAAIuqDia6jByIpXJpqOgLQuadi7j0XkyDVkl0Zp/zbKtHiNrxpa0nVHm3+GUC4H2h4Ki8OjP9KwIkeIPK/mMlBESjue4V"

  val validSubscriptionResponseJson: String = s"""{"success":{"carfReference":"$testCarfId"}}"""

  val testDisplaySubscriptionResponseJson: String =
    """
      |{
      |  "success": {
      |    "processingDate": "2024-01-25T09:26:17Z",
      |    "carfSubscriptionDetails": {
      |      "carfReference": "CARF0000000001",
      |      "tradingName": "CARF LTD",
      |      "gbUser": true,
      |      "primaryContact": {
      |        "individual": {
      |          "firstName": "Joe",
      |          "lastName": "Smith"
      |        },
      |        "email": "GroupRep@FATCACRS.com",
      |        "phone": "01232473743",
      |        "mobile": "07232473743"
      |      },
      |      "secondaryContact": {
      |        "individual": {
      |          "firstName": "Joe",
      |          "middleName": "Martyn",
      |          "lastName": "Smith"
      |        },
      |        "email": "GroupRep@FATCACRS.com",
      |        "phone": "01232473744",
      |        "mobile": "07232473744"
      |      }
      |    }
      |  }
      |}""".stripMargin

  val createEnrolmentUrl = "/tax-enrolments/service/HMRC-CARF-ORG/enrolment"

  val enrolmentRequestValidAsJson: JsValue = Json.parse(
    s"""
       |{
       |  "identifiers": [ { "key": "CARFID", "value": "$testCarfId" } ],
       |  "verifiers": [
       |          {
       |              "key": "PostCode",
       |              "value": "N15 2FY"
       |          },
       |          {
       |              "key": "IsAbroad",
       |              "value": "N"
       |          }
       |   ]
       |}
       |""".stripMargin
  )

  val enrolmentRequestNoPostcodeValidAsJson: JsValue = Json.parse(
    s"""
       |{
       |  "identifiers": [ { "key": "CARFID", "value": "$testCarfId" } ],
       |  "verifiers": [
       |          {
       |              "key": "IsAbroad",
       |              "value": "N"
       |          }
       |   ]
       |}
       |""".stripMargin
  )

  val enrolmentRequestValidAbroadAsJson: JsValue = Json.parse(
    s"""
       |{
       |  "identifiers": [ { "key": "CARFID", "value": "$testCarfId" } ],
       |  "verifiers": [
       |          {
       |              "key": "PostCode",
       |              "value": "N15 2FY"
       |          },
       |          {
       |              "key": "IsAbroad",
       |              "value": "Y"
       |          }
       |   ]
       |}
       |""".stripMargin
  )

  val testBusinessAddress = OrganisationBusinessAddress(
    addressLine1 = "123 Test Street",
    addressLine2 = Some("Test Area"),
    region = None,
    townOrCity = "Test City",
    postcode = Some("N15 2FY"),
    country = Country("US", "US of A")
  )

  val addressResponse: AddressRegistrationResponse = AddressRegistrationResponse(
    addressLine1 = "2 High Street",
    addressLine2 = Some("Birmingham"),
    addressLine3 = Some("Townington"),
    addressLine4 = Some("Kingdom of UK"),
    postalCode = Some("B23 2AZ"),
    countryCode = "GB",
    countryName = None
  )

  val validIndWithNinoRequestBody: RegisterIndividualWithNinoRequest = RegisterIndividualWithNinoRequest(
    requiresNameMatch = true,
    IDNumber = "testIDNumber",
    IDType = "testIDType",
    dateOfBirth = "testDob",
    firstName = "testFirstName",
    lastName = "testLastName"
  )

  val validIndWithUtrRequestBody: RegisterIndividualWithUtrRequest = RegisterIndividualWithUtrRequest(
    requiresNameMatch = true,
    IDNumber = "testIDNumber",
    IDType = "testIDType",
    firstName = "testFirstName",
    lastName = "testLastName"
  )

  val validIndividualResponse: RegisterIndividualWithIdResponse = RegisterIndividualWithIdResponse(
    safeId = "testSafeId",
    firstName = "testFirstName",
    lastName = "testLastName",
    middleName = Some("TestMiddleName"),
    address = addressResponse
  )

  val validOrganisationNonAutoMatchRequestBody: RegOrgWithIdNonAutoMatchRequest = RegOrgWithIdNonAutoMatchRequest(
    requiresNameMatch = true,
    IDNumber = "testIDNumber",
    IDType = "testIDType",
    organisationName = "Monsters Inc",
    organisationType = "0001"
  )

  val validOrganisationCTAutoMatchRequestBody: RegOrgWithIdCTAutoMatchRequest = RegOrgWithIdCTAutoMatchRequest(
    requiresNameMatch = false,
    IDNumber = "testIDNumber",
    IDType = "0002"
  )

  val validOrganisationResponse: RegisterOrganisationWithIdResponse = RegisterOrganisationWithIdResponse(
    safeId = "testSafeId",
    code = Some("0001"),
    organisationName = "Monsters Inc",
    address = addressResponse
  )

  val testAddressRequest = AddressDetails(
    addressLine1 = "123 Test Street",
    addressLine2 = Some("Flat 1"),
    addressLine3 = None,
    townOrCity = "London",
    postalCode = Some("SW1A 1AA"),
    countryCode = "GB"
  )

  val validIndWithoutIdRequest: RegisterIndividualWithoutIdRequest =
    RegisterIndividualWithoutIdRequest(
      firstName = "John",
      lastName = "Doe",
      dateOfBirth = "1990-01-01",
      address = testAddressRequest,
      contactDetails = ContactDetails(
        emailAddress = "john.doe@example.com",
        phoneNumber = Some("07123456789")
      )
    )

  val validOrgWithoutIdRequest: RegisterOrganisationWithoutIdRequest =
    RegisterOrganisationWithoutIdRequest(
      organisationName = "Apples and pears ltd",
      address = testAddressRequest,
      contactDetails = ContactDetails(
        emailAddress = "john.doe@example.com",
        phoneNumber = Some("07123456789")
      )
    )

  val validWithoutIdResponse: RegisterWithoutIdResponse = RegisterWithoutIdResponse(safeId = "SAFE123456")

  val testAddressRegistrationResponse = AddressRegistrationResponse(
    addressLine1 = "2 Newarre Road",
    addressLine2 = None,
    addressLine3 = None,
    addressLine4 = None,
    postalCode = Some("N15 2FY"),
    countryCode = "GB",
    countryName = None
  )

  val testIndWithoutAddressNonUk = IndWithoutIdAddressNonUk(
    addressLine1 = "1 Testington Road",
    addressLine2 = None,
    townOrCity = "Testville",
    region = None,
    postcode = Some("N15 2FY"),
    country = Country("US", "United States")
  )


  val testRecipient = "testRecipient@example.com"
  val testTemplateId = "test-template"
  val templateParams: Map[String, String] = Map("carfId" -> "AB123456")
  
  val emailRequest = SendEmailRequest(
    to = List(testRecipient),
    templateId = testTemplateId,
    parameters = templateParams,
    force = true
  )

  val emailRequestJson: JsValue = Json.toJson(emailRequest)
}
