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
import models.responses.DisplaySubscriptionDetails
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
        val carfId         = userAnswers.subscriptionId.get.value
        val isOrganisation =
          userAnswers.journeyType.contains(OrgWithoutId) | userAnswers.journeyType.contains(OrgWithUtr)

        Future
          .traverse(contacts) { contact =>
            val base = Map(
              "contactName"    -> contact.name,
              "carfId"         -> carfId,
              "isOrganisation" -> isOrganisation.toString
            )

            val params =
              withUserBusinessName(userAnswers, base)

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

  private def getContacts(userAnswers: UserAnswers): Option[List[ContactEmailInfo]] = {
    val firstContactEmailInfo = for {
      primaryContact <- userAnswers.displaySubscriptionResponse.map(_.success.carfSubscriptionDetails.primaryContact)
      firstName      <- primaryContact.contactName
      firstEmail      = primaryContact.email
    } yield ContactEmailInfo(firstName, firstEmail)

    val secondContactEmailInfo = for {
      secondaryContact <-
        userAnswers.displaySubscriptionResponse.flatMap(_.success.carfSubscriptionDetails.secondaryContact)
      secondaryName    <- secondaryContact.contactName
      secondaryEmail    = secondaryContact.email
    } yield ContactEmailInfo(secondaryName, secondaryEmail)

    Some(List(firstContactEmailInfo, secondContactEmailInfo).flatten).filter(_.nonEmpty)
  }

  private def userBusinessName(userAnswers: UserAnswers): Option[String] =
    userAnswers.displaySubscriptionResponse.flatMap(
      _.success.carfSubscriptionDetails.primaryContact.individual
        .map(_.fullName)
        .orElse(
          userAnswers.displaySubscriptionResponse
            .flatMap(_.success.carfSubscriptionDetails.tradingName.map(_.trim).filter(_.nonEmpty))
        )
    )

  private def withUserBusinessName(
      userAnswers: UserAnswers,
      params: Map[String, String]
  ): Map[String, String] =
    userBusinessName(userAnswers) match {
      case Some(name) => params + ("userBusinessName" -> name)
      case None       =>
        logger.info(s"[EmailService][withUserBusinessName] User business name not known, using fallback content")
        params
    }

}
