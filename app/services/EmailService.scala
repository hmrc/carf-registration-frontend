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
import pages.changeContactDetails.{ChangeDetailsIndividualEmailPage, ChangeDetailsOrgFirstEmailPage}
import pages.organisation.OrganisationSecondContactEmailPage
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

  def sendRegistrationSuccessEmails(
      contacts: List[ContactEmailInfo],
      subscriptionId: Option[String],
      haveEmailsSentAlready: Boolean
  )(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
    if (haveEmailsSentAlready) {
      logger.info("[EmailService][sendRegistrationSuccessEmails] Emails already sent — skipping email sending")
      Future.successful(())
    } else if (contacts.isEmpty) {
      logger.warn(
        "[EmailService][sendRegistrationSuccessEmails] No contacts to send registration confirmation emails to"
      )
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
              s"[EmailService][sendRegistrationSuccessEmails] Failed to send $failureCount out of ${statuses.length} registration confirmation email(s)"
            )
          }

          logger.info(
            s"[EmailService][sendRegistrationSuccessEmails] Successfully sent $successCount out of ${statuses.length} registration confirmation email(s)"
          )
        }
    }

  def sendContactDetailsUpdatedEmails(userAnswers: UserAnswers, isIndividual: Boolean)(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
    getContacts(userAnswers, isIndividual) match {
      case Some(contacts) =>
        userAnswers.displaySubscriptionResponse match {
          case Some(displaySubscriptionResponse) =>
            val isOrganisation =
              userAnswers.journeyType.contains(OrgWithoutId) | userAnswers.journeyType.contains(OrgWithUtr)

            Future
              .traverse(contacts) { contact =>
                val base = Map(
                  "contactName"    -> contact.name,
                  "carfId"         -> displaySubscriptionResponse.success.carfSubscriptionDetails.carfReference,
                  "isOrganisation" -> isOrganisation.toString
                )

                val params = withUserBusinessName(userAnswers, base)

                emailConnector.sendEmail(contact.email, contactDetailsUpdatedEmailTemplateId, params)
              }
              .map { statuses =>
                val successCount = statuses.count(_ == EmailSent)
                val failureCount = statuses.length - successCount

                if (failureCount > 0) {
                  logger.warn(
                    s"[EmailService][sendRegistrationSuccessEmails] Failed to send $failureCount out of ${statuses.length} contact details updated confirmation email(s)"
                  )
                }

                logger.info(
                  s"[EmailService][sendRegistrationSuccessEmails] Successfully sent $successCount out of ${statuses.length} contact details updated confirmation email(s)"
                )
              }
          case None                              =>
            logger.warn("[EmailService][sendContactDetailsUpdatedEmails] Could not retrieve display subscription response")
            Future.successful((): Unit)
        }
      case None           =>
        Future.successful(
          logger.warn(
            s"[EmailService][sendContactDetailsUpdatedEmails] Failed to send emails for contact details update confirmation"
          )
        )
    }

  private def getContacts(userAnswers: UserAnswers, isIndividual: Boolean): Option[List[ContactEmailInfo]] = {
    val primaryContactEmailInfo = for {
      primaryContact              <- userAnswers.displaySubscriptionResponse.map(_.success.carfSubscriptionDetails.primaryContact)
      primaryContactName          <- primaryContact.contactName
      primaryContactUpToDateEmail <- if (isIndividual) userAnswers.get(ChangeDetailsIndividualEmailPage)
                                     else userAnswers.get(ChangeDetailsOrgFirstEmailPage)
    } yield ContactEmailInfo(primaryContactName, primaryContactUpToDateEmail)

    val secondaryContactEmailInfo = for {
      secondaryContact           <-
        userAnswers.displaySubscriptionResponse.flatMap(_.success.carfSubscriptionDetails.secondaryContact)
      secondContactName          <- secondaryContact.contactName
      secondContactUpToDateEmail <- if (isIndividual) None else userAnswers.get(OrganisationSecondContactEmailPage)
    } yield ContactEmailInfo(secondContactName, secondContactUpToDateEmail)

    Some(List(primaryContactEmailInfo, secondaryContactEmailInfo).flatten).filter(_.nonEmpty)
  }

  private def userBusinessName(userAnswers: UserAnswers): Option[String] = {
    val details = userAnswers.displaySubscriptionResponse.map(_.success.carfSubscriptionDetails)
    details
      .flatMap(_.primaryContact.individual.map(_.fullName))
      .orElse(details.flatMap(_.tradingName.map(_.trim).filter(_.nonEmpty)))
  }

  private def withUserBusinessName(
      userAnswers: UserAnswers,
      params: Map[String, String]
  ): Map[String, String] =
    userBusinessName(userAnswers) match {
      case Some(name) => params + ("userBusinessName" -> name)
      case None       =>
        logger.warn(s"[EmailService][withUserBusinessName] User business name not known, using fallback content")
        params
    }

}
