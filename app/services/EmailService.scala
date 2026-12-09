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

import config.Constants.*
import connectors.{EmailConnector, EmailSent}
import models.JourneyType.*
import models.UserAnswers
import pages.changeContactDetails.*
import play.api.Logging
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class EmailService @Inject() (
    emailConnector: EmailConnector
)(implicit ec: ExecutionContext)
    extends Logging {

  private val templateId = registrationSuccessfulEmailTemplateId

  def sendEmails(contacts: List[ContactEmailInfo], subscriptionId: Option[String], haveEmailsSentAlready: Boolean)(
      implicit hc: HeaderCarrier
  ): Future[Unit] =
    if (haveEmailsSentAlready) {
      logger.info("[EmailService][sendEmails] Emails already sent — skipping email sending")
      Future.successful(())
    } else if (contacts.isEmpty) {
      logger.warn("[EmailService][sendEmails] No contacts to send registration confirmation emails to")
      Future.successful(())
    } else {
      Future
        .traverse(contacts) { contact =>
          val baseParameters = Map("name" -> contact.name)
          val parameters     =
            baseParameters ++ subscriptionId.map(ref => "carfReference" -> ref)
          emailConnector.sendEmail(contact.email, templateId, parameters)
        }
        .map { statuses =>
          val successCount = statuses.count(_ == EmailSent)
          val failureCount = statuses.length - successCount

          if (failureCount > 0) {
            logger.warn(
              s"[EmailService][sendEmails] Failed to send $failureCount out of ${statuses.length} registration confirmation email(s)"
            )
          }

          logger.info(
            s"[EmailService][sendEmails] Successfully sent $successCount out of ${statuses.length} registration confirmation email(s)"
          )
        }
    }

  def sendContactDetailsUpdatedEmails(userAnswers: UserAnswers)(implicit hc: HeaderCarrier): Future[Unit] =
    getContacts(userAnswers) match {
      case Some(contacts) =>
        val carfId           = userAnswers.subscriptionId.get.value
        val isOrganisation   =
          userAnswers.journeyType.contains(OrgWithoutId) | userAnswers.journeyType.contains(OrgWithUtr)
        val userBusinessName =
          userAnswers.displaySubscriptionResponse.flatMap(_.success.carfSubscriptionDetails.tradingName).getOrElse("")

        Future
          .traverse(contacts) { contact =>
            val params = Map(
              "contactName"      -> contact.name,
              "carfId"           -> carfId,
              "isOrganisation"   -> isOrganisation.toString,
              "userBusinessName" -> userBusinessName
            )
            emailConnector.sendEmail(contact.email, contactDetailsUpdatedEmailTemplateId, params)
          }
          .map { statuses =>
            val successCount = statuses.count(_ == EmailSent)
            val failureCount = statuses.length - successCount

            if (failureCount > 0) {
              logger.warn(
                s"[EmailService][sendEmails] Failed to send $failureCount out of ${statuses.length} contact details updated confirmation email(s)"
              )
            }

            logger.info(
              s"[EmailService][sendEmails] Successfully sent $successCount out of ${statuses.length} contact details updated confirmation email(s)"
            )
          }
      case None           =>
        Future.successful(
          logger.warn(
            s"[EmailService][sendContactDetailsUpdatedEmails] Failed to send emails for contact details update confirmation"
          )
        )
    }

  private def getContacts(userAnswers: UserAnswers): Option[List[ContactEmailInfo]] =
    userAnswers.journeyType match {
      case Some(value) =>
        value match {
          case OrgWithUtr | OrgWithoutId               =>
            for {
              firstName  <- userAnswers.get(ChangeDetailsOrgFirstNamePage)
              firstEmail <- userAnswers.get(ChangeDetailsOrgFirstEmailPage)
            } yield {
              val firstContact = ContactEmailInfo(firstName, firstEmail)

              val secondContactOpt = for {
                hasSecond   <- userAnswers.get(ChangeDetailsOrgHaveSecondContactPage)
                if hasSecond
                secondName  <- userAnswers.get(ChangeDetailsOrgSecondNamePage)
                secondEmail <- userAnswers.get(ChangeDetailsOrgSecondEmailPage)
              } yield ContactEmailInfo(secondName, secondEmail)

              List(firstContact) ++ secondContactOpt
            }
          case IndWithNino | IndWithUtr | IndWithoutId =>
            for {
              name  <- userAnswers.displaySubscriptionResponse.flatMap(
                         _.success.carfSubscriptionDetails.primaryContact.individual
                       )
              email <- userAnswers.get(ChangeDetailsIndividualEmailPage)
            } yield List(ContactEmailInfo(name.fullName, email))
        }
      case None        => None
    }
}
