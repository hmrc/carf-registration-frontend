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

import config.FrontendAppConfig
import controllers.actions.*
import models.UserAnswers
import pages.*
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.UserAnswersHelper
import views.html.RegistrationConfirmationView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RegistrationConfirmationController @Inject() (
    override val messagesApi: MessagesApi,
    sessionRepository: SessionRepository,
    identify: IdentifierAction,
    getData: DataRetrievalAction,
    requireData: DataRequiredAction,
    appConfig: FrontendAppConfig,
    val controllerComponents: MessagesControllerComponents,
    view: RegistrationConfirmationView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with UserAnswersHelper
    with Logging {

  def onPageLoad(): Action[AnyContent] =
    (identify(redirect = false) andThen getData() andThen requireData).async { implicit request =>

      val resultOpt = for {
        subscriptionId <- request.userAnswers.subscriptionId
        contacts       <- getEmailContacts(request.userAnswers.journeyType, request.userAnswers)
      } yield for {
        updatedAnswers <- Future.fromTry(request.userAnswers.set(SubmissionSucceededPage, true))
        _              <- sessionRepository.set(updatedAnswers)
      } yield Ok(
        view(
          subscriptionId = subscriptionId.value,
          emailAddresses = contacts.map(_.email),
          addProviderUrl = handlePasscodeRouting(request.userAnswers)
        )
      )

      resultOpt match {
        case Some(result) => result
        case None         =>
          Future.successful(Redirect(routes.JourneyRecoveryController.onPageLoad().url))
      }
    }

  private def handlePasscodeRouting(userAnswers: UserAnswers) =
    if (appConfig.passcodeCheckEnabled)
      s"${appConfig.managementRoutingUrl}/passcode/${userAnswers.get(PasscodePage).getOrElse("")}"
    else
      appConfig.managementRoutingUrl
}
