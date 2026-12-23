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
import config.Constants.contactDetailsUpdatedEmailTemplateId
import connectors.{EmailConnector, EmailNotSent, EmailSent}
import models.JourneyType.*
import org.mockito.Mockito.{never, reset, times, verify, when}
import org.mockito.ArgumentMatchers.{any, eq as meq}
import pages.changeContactDetails.*
import pages.organisation.OrganisationSecondContactEmailPage
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class EmailServiceSpec extends SpecBase {

  private val mockEmailConnector = mock[EmailConnector]
  private val service            = new EmailService(mockEmailConnector)

  override implicit val hc: HeaderCarrier = HeaderCarrier()

  override def beforeEach(): Unit = {
    reset(mockEmailConnector)
    super.beforeEach()
  }

  "EmailService" - {
    "sendRegistrationSuccessEmails" - {
      "must successfully send email for a single contact with CARF reference" in {
        val contact        = ContactEmailInfo("John Doe", "john@example.com")
        val subscriptionId = "sub123"
        val contacts       = List(contact)

        val expectedParams = Map(
          "name"          -> contact.name,
          "carfReference" -> subscriptionId
        )

        when(
          mockEmailConnector.sendEmail(
            meq(contact.email),
            meq("carf_registration_successful"),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        ).thenReturn(Future.successful(EmailSent))

        val result =
          service.sendRegistrationSuccessEmails(contacts, Some(subscriptionId), haveEmailsSentAlready = false)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact.email),
            meq("carf_registration_successful"),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must successfully send email for a single contact without CARF reference" in {
        val contact  = ContactEmailInfo("John Doe", "john@example.com")
        val contacts = List(contact)

        val expectedParams = Map(
          "name" -> contact.name
        )

        when(
          mockEmailConnector.sendEmail(
            meq(contact.email),
            meq("carf_registration_successful"),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        ).thenReturn(Future.successful(EmailSent))

        val result =
          service.sendRegistrationSuccessEmails(contacts, None, haveEmailsSentAlready = false)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact.email),
            meq("carf_registration_successful"),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must send emails for multiple contacts with CARF reference" in {
        val contact1       = ContactEmailInfo("John Doe", "john@example.com")
        val contact2       = ContactEmailInfo("Jane Smith", "jane@example.com")
        val subscriptionId = "sub123"
        val contacts       = List(contact1, contact2)

        val params1 = Map(
          "name"          -> contact1.name,
          "carfReference" -> subscriptionId
        )
        val params2 = Map(
          "name"          -> contact2.name,
          "carfReference" -> subscriptionId
        )

        when(
          mockEmailConnector.sendEmail(meq(contact1.email), meq("carf_registration_successful"), meq(params1))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailSent))

        when(
          mockEmailConnector.sendEmail(meq(contact2.email), meq("carf_registration_successful"), meq(params2))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailSent))

        val result =
          service.sendRegistrationSuccessEmails(contacts, Some(subscriptionId), haveEmailsSentAlready = false)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact1.email),
            meq("carf_registration_successful"),
            meq(params1)
          )(any[HeaderCarrier](), any[ExecutionContext]())

          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact2.email),
            meq("carf_registration_successful"),
            meq(params2)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must send emails for multiple contacts without CARF reference" in {
        val contact1 = ContactEmailInfo("John Doe", "john@example.com")
        val contact2 = ContactEmailInfo("Jane Smith", "jane@example.com")
        val contacts = List(contact1, contact2)

        val params1 = Map("name" -> contact1.name)
        val params2 = Map("name" -> contact2.name)

        when(
          mockEmailConnector.sendEmail(meq(contact1.email), meq("carf_registration_successful"), meq(params1))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailSent))

        when(
          mockEmailConnector.sendEmail(meq(contact2.email), meq("carf_registration_successful"), meq(params2))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailSent))

        val result =
          service.sendRegistrationSuccessEmails(contacts, None, haveEmailsSentAlready = false)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact1.email),
            meq("carf_registration_successful"),
            meq(params1)
          )(any[HeaderCarrier](), any[ExecutionContext]())

          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact2.email),
            meq("carf_registration_successful"),
            meq(params2)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must handle empty contact list without sending emails" in {
        val result = service.sendRegistrationSuccessEmails(Nil, Some("sub123"), haveEmailsSentAlready = false)

        whenReady(result) { _ =>
          verify(mockEmailConnector, never()).sendEmail(
            any[String](),
            any[String](),
            any[Map[String, String]]()
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must skip sending emails if haveEmailsSentAlready is true" in {
        val contact  = ContactEmailInfo("John Doe", "john@example.com")
        val contacts = List(contact)

        val result = service.sendRegistrationSuccessEmails(contacts, Some("sub123"), haveEmailsSentAlready = true)

        whenReady(result) { _ =>
          verify(mockEmailConnector, never()).sendEmail(
            any[String](),
            any[String](),
            any[Map[String, String]]()
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must handle email connector failures gracefully" in {
        val contact1       = ContactEmailInfo("John Doe", "john@example.com")
        val contact2       = ContactEmailInfo("Jane Smith", "jane@example.com")
        val subscriptionId = "sub123"
        val contacts       = List(contact1, contact2)

        val params1 = Map(
          "name"          -> contact1.name,
          "carfReference" -> subscriptionId
        )
        val params2 = Map(
          "name"          -> contact2.name,
          "carfReference" -> subscriptionId
        )

        when(
          mockEmailConnector.sendEmail(meq(contact1.email), meq("carf_registration_successful"), meq(params1))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailSent))

        when(
          mockEmailConnector.sendEmail(meq(contact2.email), meq("carf_registration_successful"), meq(params2))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailNotSent))

        val result =
          service.sendRegistrationSuccessEmails(contacts, Some(subscriptionId), haveEmailsSentAlready = false)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact1.email),
            meq("carf_registration_successful"),
            meq(params1)
          )(any[HeaderCarrier](), any[ExecutionContext]())

          verify(mockEmailConnector, times(1)).sendEmail(
            meq(contact2.email),
            meq("carf_registration_successful"),
            meq(params2)
          )(any[HeaderCarrier](), any[ExecutionContext]())

        }
      }
    }

    "sendContactDetailsUpdatedEmails" - {
      "Organisation" - {
        "must successfully send email for a single contact" in {
          val userAnswers = emptyUserAnswers
            .copy(
              journeyType = Some(OrgWithUtr),
              displaySubscriptionResponse = Some(testOrganisationDisplaySubscriptionResponse)
            )
            .withPage(ChangeDetailsOrgFirstEmailPage, testEmail)

          val expectedParams = Map(
            "contactName"      -> "Bobby",
            "carfId"           -> testSubscriptionId.value,
            "isOrganisation"   -> "true",
            "userBusinessName" -> "testTradingName"
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = true)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }
        }

        "must successfully send email for a single contact when a business name cannot be found" in {
          val userAnswers = emptyUserAnswers
            .copy(
              journeyType = Some(OrgWithUtr),
              displaySubscriptionResponse = Some(testDisplaySubscriptionResponseWithoutBusinessName)
            )
            .withPage(ChangeDetailsOrgFirstEmailPage, testEmail)

          val expectedParams = Map(
            "contactName"    -> "Bobby",
            "carfId"         -> testSubscriptionId.value,
            "isOrganisation" -> "true"
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = true)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }
        }

        "must successfully send email for multiple contacts" in {
          val userAnswers = emptyUserAnswers
            .copy(
              journeyType = Some(OrgWithoutId),
              displaySubscriptionResponse =
                Some(testOrganisationDisplaySubscriptionResponseSecondContactDifferentDetails)
            )
            .withPage(ChangeDetailsOrgFirstEmailPage, testEmail)
            .withPage(OrganisationSecondContactEmailPage, testEmailAlt)

          val expectedParams1 = Map(
            "contactName"      -> "Bobby",
            "carfId"           -> testSubscriptionId.value,
            "isOrganisation"   -> "true",
            "userBusinessName" -> "testTradingName"
          )

          val expectedParams2 = Map(
            "contactName"      -> "Robby",
            "carfId"           -> testSubscriptionId.value,
            "isOrganisation"   -> "true",
            "userBusinessName" -> "testTradingName"
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          when(
            mockEmailConnector.sendEmail(
              meq(testEmailAlt),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = true)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmailAlt),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

      }

      "Individual" - {
        "must successfully send email for IndWithNino journey" in {
          val userAnswers = emptyUserAnswers
            .copy(
              journeyType = Some(IndWithNino),
              displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(false))
            )
            .withPage(ChangeDetailsIndividualEmailPage, testEmail)

          val expectedParams = Map(
            "contactName"      -> "Timmy Timothy",
            "carfId"           -> testSubscriptionId.value,
            "isOrganisation"   -> "false",
            "userBusinessName" -> "Timmy Timothy"
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = false)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }
        }

        "must successfully send email for IndWithUtr journey" in {
          val userAnswers = emptyUserAnswers
            .copy(
              journeyType = Some(IndWithUtr),
              displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(false))
            )
            .withPage(ChangeDetailsIndividualEmailPage, testEmail)

          val expectedParams = Map(
            "contactName"      -> "Timmy Timothy",
            "carfId"           -> testSubscriptionId.value,
            "isOrganisation"   -> "false",
            "userBusinessName" -> "Timmy Timothy"
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = false)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }
        }

        "must successfully send email for IndWithoutId journey" in {
          val userAnswers = emptyUserAnswers
            .copy(
              journeyType = Some(IndWithoutId),
              displaySubscriptionResponse = Some(testIndividualDisplaySubscriptionResponse(false))
            )
            .withPage(ChangeDetailsIndividualEmailPage, testEmail)

          val expectedParams = Map(
            "contactName"      -> "Timmy Timothy",
            "carfId"           -> testSubscriptionId.value,
            "isOrganisation"   -> "false",
            "userBusinessName" -> "Timmy Timothy"
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = false)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(contactDetailsUpdatedEmailTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }
        }

      }

      "must handle empty contact list without sending emails" in {
        val result = service.sendContactDetailsUpdatedEmails(emptyUserAnswers, isOrganisation = true)

        whenReady(result) { _ =>
          verify(mockEmailConnector, never()).sendEmail(
            any[String](),
            any[String](),
            any[Map[String, String]]()
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

      "must handle email connector failures gracefully" in {
        val userAnswers = emptyUserAnswers
          .copy(
            journeyType = Some(OrgWithoutId),
            displaySubscriptionResponse = Some(testOrganisationDisplaySubscriptionResponseSecondContactDifferentDetails)
          )
          .withPage(ChangeDetailsOrgFirstEmailPage, testEmail)
          .withPage(OrganisationSecondContactEmailPage, testEmailAlt)

        val params1 = Map(
          "contactName"      -> "Bobby",
          "carfId"           -> testSubscriptionId.value,
          "isOrganisation"   -> "true",
          "userBusinessName" -> "testTradingName"
        )
        val params2 = Map(
          "contactName"      -> "Robby",
          "carfId"           -> testSubscriptionId.value,
          "isOrganisation"   -> "true",
          "userBusinessName" -> "testTradingName"
        )

        when(
          mockEmailConnector.sendEmail(meq(testEmail), meq(contactDetailsUpdatedEmailTemplateId), meq(params1))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailSent))

        when(
          mockEmailConnector.sendEmail(meq(testEmailAlt), meq(contactDetailsUpdatedEmailTemplateId), meq(params2))(
            any[HeaderCarrier](),
            any[ExecutionContext]()
          )
        ).thenReturn(Future.successful(EmailNotSent))

        val result = service.sendContactDetailsUpdatedEmails(userAnswers, isOrganisation = true)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(testEmail),
            meq(contactDetailsUpdatedEmailTemplateId),
            meq(params1)
          )(any[HeaderCarrier](), any[ExecutionContext]())

          verify(mockEmailConnector, times(1)).sendEmail(
            meq(testEmailAlt),
            meq(contactDetailsUpdatedEmailTemplateId),
            meq(params2)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }
    }
  }
}
