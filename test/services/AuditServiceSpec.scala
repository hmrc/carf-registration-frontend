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

package services

import base.SpecBase
import models.*
import models.JourneyType.*
import models.RegistrationType.*
import models.audit.*
import models.countries.{Country, CountryUk, UnitedKingdom}
import models.error.ApiError.InternalServerError
import models.responses.AddressRegistrationResponse
import org.mockito.ArgumentMatchers.{any, argThat}
import org.mockito.Mockito.{reset, times, verify, when}
import pages.*
import pages.changeContactDetails.*
import pages.individual.*
import pages.individualWithoutId.*
import pages.orgWithoutId.*
import pages.organisation.*
import play.api.libs.json.{JsValue, Json}
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.auth.core.AffinityGroup.Organisation
import uk.gov.hmrc.play.audit.http.connector.AuditConnector
import uk.gov.hmrc.play.audit.http.connector.AuditResult.*
import uk.gov.hmrc.play.audit.model.ExtendedDataEvent

import java.time.LocalDate
import scala.concurrent.Future

class AuditServiceSpec extends SpecBase {

  private val mockAuditConnector = mock[AuditConnector]
  private val service            = new AuditService(mockAuditConnector)

  override def beforeEach(): Unit = {
    reset(mockAuditConnector)
    super.beforeEach()
  }

  private final val orgAffinityGroup = Organisation
  private final val indAffinityGroup = AffinityGroup.Individual

  private def auditEventMatcher(auditType: String, detail: JsValue): ExtendedDataEvent =
    argThat[ExtendedDataEvent](event =>
      event.auditSource == "carf-registration-frontend" &&
        event.auditType == auditType &&
        event.detail == detail
    )

  "AuditService" - {
    "registration audit event" - {
      "should return success for soleTraderWithUTRJourney" in {

        val regType     = SoleTrader
        val utr         = "testUtr"
        val name        = Name("firstname", "lastname")
        val userAnswers = emptyUserAnswers
          .withPage(UniqueTaxpayerReferenceInUserAnswers, UniqueTaxpayerReference(utr))
          .withPage(RegisteredAddressInUkPage, true)
          .withPage(WhatIsYourNamePage, name)
          .withPage(RegistrationTypePage, regType)
          .withPage(HaveUTRPage, true)
          .withPage(
            IsThisYourBusinessPage,
            IsThisYourBusinessPageDetails(
              businessDetails = BusinessDetails(
                "Test Business",
                AddressRegistrationResponse("Test Line 1", None, None, None, None, "GB", None),
                safeId = testSafeId
              ),
              Some(true)
            )
          )

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = indAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = Some(true),
          hasUtr = Some(true),
          hasNINO = None,
          soleTraderWithUTRJourney = Some(
            UtrJourneyAuditEvent(
              utr,
              name.firstName,
              name.lastName,
              true
            )
          ),
          organisationWithIdJourney = None,
          organisationWithoutIdJourney = None,
          withNinoJourney = None,
          individualWithoutIdJourney = None,
          individualContactDetails = None,
          organisationContactDetails = None
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, IndWithUtr, indAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return Internal server error when Disabled is returned by audit connector" in {

        val regType     = LimitedCompany
        val userAnswers = emptyUserAnswers
          .withPage(RegistrationTypePage, regType)

        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Disabled))

        val result = service.auditRegistration(userAnswers, IndWithUtr, indAffinityGroup).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return Internal server error when Failure is returned by audit connector" in {

        val regType     = LimitedCompany
        val userAnswers = emptyUserAnswers
          .withPage(RegistrationTypePage, regType)

        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Failure("uh oh")))

        val result = service.auditRegistration(userAnswers, IndWithUtr, indAffinityGroup).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return Internal server error when call to audit connector's future fails" in {

        val regType     = LimitedCompany
        val userAnswers = emptyUserAnswers
          .withPage(RegistrationTypePage, regType)

        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.failed(new Exception("whoops")))

        val result = service.auditRegistration(userAnswers, IndWithUtr, indAffinityGroup).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return success for organisationWithIdJourney (without match)" in {

        val regType     = LimitedCompany
        val utr         = "testUtr"
        val name        = "Arsenal FC"
        val userAnswers = emptyUserAnswers
          .withPage(UniqueTaxpayerReferenceInUserAnswers, UniqueTaxpayerReference(utr))
          .withPage(RegisteredAddressInUkPage, true)
          .withPage(WhatIsTheNameOfYourBusinessPage, name)
          .withPage(RegistrationTypePage, regType)
          .withPage(HaveUTRPage, true)
          .withPage(FirstContactNamePage, name)
          .withPage(FirstContactEmailPage, testEmail)
          .withPage(FirstContactPhonePage, false)
          .withPage(OrganisationHaveSecondContactPage, false)
          .withPage(
            IsThisYourBusinessPage,
            IsThisYourBusinessPageDetails(
              businessDetails = BusinessDetails(
                "Test Business",
                AddressRegistrationResponse("Test Line 1", None, None, None, None, "GB", None),
                safeId = testSafeId
              ),
              Some(true)
            )
          )

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = orgAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = Some(true),
          hasUtr = Some(true),
          hasNINO = None,
          soleTraderWithUTRJourney = None,
          organisationWithIdJourney = Some(OrganisationWithIdJourney(Some(utr), Some(name), true)),
          organisationWithoutIdJourney = None,
          withNinoJourney = None,
          individualWithoutIdJourney = None,
          individualContactDetails = None,
          organisationContactDetails = Some(
            OrganisationContactDetails(name, testEmail, false, None, false, None, None, None, None)
          )
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, OrgWithUtr, orgAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return success for organisationWithIdJourney (with match)" in {

        val regType     = LimitedCompany
        val name        = "Arsenal FC"
        val userAnswers = emptyUserAnswers
          .withPage(RegisteredAddressInUkPage, true)
          .withPage(RegistrationTypePage, regType)
          .withPage(HaveUTRPage, true)
          .withPage(FirstContactNamePage, name)
          .withPage(FirstContactEmailPage, testEmail)
          .withPage(FirstContactPhonePage, false)
          .withPage(OrganisationHaveSecondContactPage, false)
          .withPage(
            IsThisYourBusinessPage,
            IsThisYourBusinessPageDetails(
              businessDetails = BusinessDetails(
                "Test Business",
                AddressRegistrationResponse("Test Line 1", None, None, None, None, "GB", None),
                safeId = testSafeId
              ),
              Some(true)
            )
          )

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = orgAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = Some(true),
          hasUtr = Some(true),
          hasNINO = None,
          soleTraderWithUTRJourney = None,
          organisationWithIdJourney = Some(OrganisationWithIdJourney(None, None, true)),
          organisationWithoutIdJourney = None,
          withNinoJourney = None,
          individualWithoutIdJourney = None,
          individualContactDetails = None,
          organisationContactDetails = Some(
            OrganisationContactDetails(name, testEmail, false, None, false, None, None, None, None)
          )
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, OrgWithUtr, orgAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return success for organisationWithoutIdJourney" in {

        val regType                     = LimitedCompany
        val name                        = "Arsenal FC"
        val organisationBusinessAddress =
          OrganisationBusinessAddress("Test Line 1", None, "Town", None, None, UnitedKingdom)

        val userAnswers = emptyUserAnswers
          .withPage(RegistrationTypePage, regType)
          .withPage(RegisteredAddressInUkPage, true)
          .withPage(HaveUTRPage, false)
          .withPage(HaveTradingNamePage, true)
          .withPage(TradingNamePage, name)
          .withPage(OrgWithoutIdBusinessNamePage, name)
          .withPage(
            OrganisationBusinessAddressPage,
            organisationBusinessAddress
          )

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = orgAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = Some(true),
          hasUtr = Some(false),
          hasNINO = None,
          soleTraderWithUTRJourney = None,
          organisationWithIdJourney = None,
          organisationWithoutIdJourney = Some(
            OrganisationWithoutIdJourney(
              name,
              true,
              Some(name),
              organisationBusinessAddress.addressLine1,
              organisationBusinessAddress.addressLine2,
              organisationBusinessAddress.townOrCity,
              organisationBusinessAddress.region,
              organisationBusinessAddress.postcode,
              organisationBusinessAddress.country.description
            )
          ),
          withNinoJourney = None,
          individualWithoutIdJourney = None,
          individualContactDetails = None,
          organisationContactDetails = None
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, OrgWithoutId, orgAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return success for withNinoJourney" in {

        val regType = Individual
        val name    = Name("firstname", "lastname")
        val nino    = "nino"

        val userAnswers = emptyUserAnswers
          .withPage(HaveNiNumberPage, true)
          .withPage(NiNumberPage, nino)
          .withPage(WhatIsYourNameIndividualPage, name)
          .withPage(RegisterDateOfBirthPage, LocalDate.of(2026, 5, 19))
          .withPage(RegistrationTypePage, Individual)

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = indAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = None,
          hasUtr = None,
          hasNINO = Some(true),
          soleTraderWithUTRJourney = None,
          organisationWithIdJourney = None,
          organisationWithoutIdJourney = None,
          withNinoJourney = Some(
            WithNinoJourney(
              nino,
              name.firstName,
              name.lastName,
              "2026-05-19"
            )
          ),
          individualWithoutIdJourney = None,
          individualContactDetails = None,
          organisationContactDetails = None
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, IndWithNino, indAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return success for individualWithoutIdJourney (UK)" in {

        val regType   = Individual
        val name      = Name("Arteta", "lastname")
        val addressUk = AddressUk("Test Line 1", None, None, "town", "N7 7AJ", CountryUk("UK", "United Kingdom"))
        val uprn      = 123456789

        val userAnswers = emptyUserAnswers
          .withPage(RegistrationTypePage, Individual)
          .withPage(HaveNiNumberPage, false)
          .withPage(IndWithoutIdUkAddressInUserAnswers, addressUk)
          .withPage(IndWithoutNinoNamePage, name)
          .withPage(IndWithoutIdDateOfBirthPage, LocalDate.of(2026, 5, 19))
          .withPage(WhereDoYouLivePage, true)
          .withPage(AddressUPRNUserAnswers, uprn)
          .withPage(IndividualEmailPage, testEmail)
          .withPage(IndividualHavePhonePage, false)

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = indAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = Some(true),
          hasUtr = None,
          hasNINO = Some(false),
          soleTraderWithUTRJourney = None,
          organisationWithIdJourney = None,
          organisationWithoutIdJourney = None,
          withNinoJourney = None,
          individualWithoutIdJourney = Some(
            IndividualWithoutIdJourney(
              name.firstName,
              name.lastName,
              "2026-05-19",
              true,
              None,
              None,
              None,
              Some(uprn.toString),
              addressUk.addressLine1,
              addressUk.addressLine2,
              addressUk.addressLine3,
              addressUk.townOrCity,
              None,
              Some(addressUk.postCode),
              addressUk.countryUk.name
            )
          ),
          individualContactDetails = Some(IndividualContactDetails(testEmail, false, None)),
          organisationContactDetails = None
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, IndWithoutId, indAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return success for individualWithoutIdJourney (Non-UK)" in {

        val regType      = Individual
        val name         = Name("firstname", "lastname")
        val addressNonUk =
          IndWithoutIdAddressNonUk("Test Line 1", None, "Islington", Some("region"), None, Country("FR", "France"))
        val uprn         = 123456789

        val userAnswers = emptyUserAnswers
          .withPage(RegistrationTypePage, Individual)
          .withPage(HaveNiNumberPage, false)
          .withPage(IndWithoutIdAddressNonUkPage, addressNonUk)
          .withPage(IndWithoutNinoNamePage, name)
          .withPage(IndWithoutIdDateOfBirthPage, LocalDate.of(2026, 5, 19))
          .withPage(WhereDoYouLivePage, false)
          .withPage(AddressUPRNUserAnswers, uprn)

        val expectedExtendedAudit = RegistrationAuditEvent(
          affinityGroup = indAffinityGroup,
          registeredAs = Some(regType.humanReadable),
          registeredUkAddress = Some(false),
          hasUtr = None,
          hasNINO = Some(false),
          soleTraderWithUTRJourney = None,
          organisationWithIdJourney = None,
          organisationWithoutIdJourney = None,
          withNinoJourney = None,
          individualWithoutIdJourney = Some(
            IndividualWithoutIdJourney(
              name.firstName,
              name.lastName,
              "2026-05-19",
              false,
              None,
              None,
              None,
              Some(uprn.toString),
              addressNonUk.addressLine1,
              addressNonUk.addressLine2,
              None,
              addressNonUk.townOrCity,
              addressNonUk.region,
              addressNonUk.postcode,
              addressNonUk.country.description
            )
          ),
          individualContactDetails = None,
          organisationContactDetails = None
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditRegistration(userAnswers, IndWithoutId, indAffinityGroup).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("Registration", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }
    }

    "change contact details audit event" - {
      "should return success for individual" in {

        val userAnswers = emptyUserAnswers
          .withPage(ChangeDetailsIndividualEmailPage, testEmail)
          .withPage(ChangeDetailsIndividualHavePhonePage, true)
          .withPage(ChangeDetailsIndividualPhoneNumberPage, testPhone)
          .copy(displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(true)))

        val expectedExtendedAudit = ChangeContactDetailsAuditEvent(
          individualUpdatedInformation = Some(
            IndividualInformation(
              emailAddress = testEmail,
              contactByPhone = true,
              phoneNumber = Some(testPhone)
            )
          ),
          individualOriginalInformation = Some(
            IndividualInformation(
              emailAddress = testEmail,
              contactByPhone = true,
              phoneNumber = Some(testPhone)
            )
          ),
          organisationOriginalInformation = None,
          organisationUpdatedInformation = None
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("ChangeContactDetails", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditChangeContactDetails(userAnswers, true).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("ChangeContactDetails", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return success for organisation" in {

        val userAnswers = emptyUserAnswers
          .withPage(ChangeDetailsOrgFirstNamePage, testName)
          .withPage(ChangeDetailsOrgFirstEmailPage, testEmail)
          .withPage(ChangeDetailsOrgFirstHavePhonePage, true)
          .withPage(ChangeDetailsOrgFirstPhoneNumberPage, testPhone)
          .withPage(ChangeDetailsOrgHaveSecondContactPage, true)
          .withPage(ChangeDetailsOrgSecondNamePage, testName)
          .withPage(ChangeDetailsOrgSecondEmailPage, testEmail)
          .withPage(ChangeDetailsOrgSecondHavePhonePage, true)
          .withPage(ChangeDetailsOrgSecondPhoneNumberPage, testPhone)
          .copy(displaySubscriptionResponse = Some(testOrganisationDisplaySubscriptionResponseSecondContact))

        val expectedExtendedAudit = ChangeContactDetailsAuditEvent(
          individualUpdatedInformation = None,
          individualOriginalInformation = None,
          organisationOriginalInformation = Some(
            OrganisationInformation(
              contact1Name = "Bobby",
              contact1EmailAddress = testEmail,
              contact1ByPhone = true,
              contact1PhoneNumber = Some(testPhone),
              contact2 = true,
              contact2Name = Some("Bobby"),
              contact2EmailAddress = Some(testEmail),
              contact2ByPhone = Some(true),
              contact2PhoneNumber = Some(testPhone)
            )
          ),
          organisationUpdatedInformation = Some(
            OrganisationInformation(
              contact1Name = testName,
              contact1EmailAddress = testEmail,
              contact1ByPhone = true,
              contact1PhoneNumber = Some(testPhone),
              contact2 = true,
              contact2Name = Some(testName),
              contact2EmailAddress = Some(testEmail),
              contact2ByPhone = Some(true),
              contact2PhoneNumber = Some(testPhone)
            )
          )
        )

        when(
          mockAuditConnector.sendExtendedEvent(
            auditEventMatcher("ChangeContactDetails", Json.toJson(expectedExtendedAudit))
          )(any(), any())
        )
          .thenReturn(Future.successful(Success))

        val result = service.auditChangeContactDetails(userAnswers, false).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          auditEventMatcher("ChangeContactDetails", Json.toJson(expectedExtendedAudit))
        )(any(), any())
      }

      "should return Internal server error when Disabled is returned by audit connector" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Disabled))

        val result = service.auditChangeContactDetails(emptyUserAnswers, true).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return Internal server error when Failure is returned by audit connector" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Failure("uh oh")))

        val result = service.auditChangeContactDetails(emptyUserAnswers, true).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return Internal server error when call to audit connector's future fails" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.failed(new Exception("whoops")))

        val result = service.auditChangeContactDetails(emptyUserAnswers, true).value.futureValue

        result mustBe Left(InternalServerError)
      }
    }
  }
}
