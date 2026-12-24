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

package controllers

import cats.implicits.*
import com.google.inject.Inject
import controllers.actions.{DataRequiredAction, DataRetrievalAction, IdentifierAction, SubmissionLockAction}
import models.JourneyType.{IndWithNino, IndWithUtr, IndWithoutId, OrgWithUtr, OrgWithoutId}
import models.error.ApiError.AlreadyRegisteredError
import models.error.{ApiError, DataError}
import models.requests.DataRequest
import models.{JourneyType, NormalMode, SubscriptionId, UserAnswers}
import navigation.Navigator
import pages.NavigatorOnlyCheckYourAnswersErrors
import play.api.Logging
import play.api.i18n.{I18nSupport, Messages, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Result}
import repositories.SessionRepository
import services.*
import types.ResultT
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.{CheckYourAnswersHelper, UserAnswersHelper}
import viewmodels.Section
import views.html.CheckYourAnswersView

import scala.concurrent.{ExecutionContext, Future}

class CheckYourAnswersController @Inject() (
    override val messagesApi: MessagesApi,
    identify: IdentifierAction,
    getData: DataRetrievalAction,
    requireData: DataRequiredAction,
    navigator: Navigator,
    val controllerComponents: MessagesControllerComponents,
    helper: CheckYourAnswersHelper,
    submissionLock: SubmissionLockAction,
    registrationService: RegistrationService,
    subscriptionService: SubscriptionService,
    auditService: AuditService,
    enrolmentService: EnrolmentService,
    view: CheckYourAnswersView,
    emailService: EmailService,
    sessionRepository: SessionRepository
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with UserAnswersHelper
    with Logging {

  def onPageLoad(): Action[AnyContent] = (identify() andThen getData() andThen submissionLock andThen requireData) {
    implicit request =>
      val userAnswers = request.userAnswers

      val sectionsMaybe = for {
        journeyType <- userAnswers.journeyType
        sections    <- getSectionsMaybe(userAnswers, journeyType)
      } yield sections

      (sectionsMaybe, isMatchValidOrNotNeeded(userAnswers)) match {
        case (Some(sections), true)                   => Ok(view(sections))
        case (sectionsMaybe, matchIsValidOrNotNeeded) =>
          logger.warn(
            "[CheckYourAnswersController][onPageLoad] Error! Could not load page. " +
              s"< journeyType = ${userAnswers.journeyType} > " +
              s"< matchIsValidOrNotNeeded = $matchIsValidOrNotNeeded > " +
              s"< is sectionsMaybe empty = ${sectionsMaybe.isEmpty} >"
          )
          Redirect(controllers.routes.InformationMissingController.onPageLoad())
      }
  }

  def onSubmit(): Action[AnyContent] = (identify() andThen getData() andThen submissionLock andThen requireData)
    .async { implicit request =>
      if (isMatchValidOrNotNeeded(request.userAnswers)) {
        subscribeAndEnrol().value.map {
          case Right(result)                => result
          case Left(AlreadyRegisteredError) =>
            Redirect(navigator.nextPage(NavigatorOnlyCheckYourAnswersErrors, NormalMode, request.userAnswers))
          case Left(DataError)              =>
            logger.warn("[CheckYourAnswersController][onSubmit] Had missing data on submission")
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          case error                        =>
            logger.warn(s"[CheckYourAnswersController][onSubmit] Failed to subscribe: $error")
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
      } else {
        logger.warn("[CheckYourAnswersController][onSubmit] Error! Valid match was not found for this user")
        Future.successful(Redirect(controllers.routes.InformationMissingController.onPageLoad()))
      }
    }

  private def businessDetailsSectionMaybe(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.getBusinessDetailsSectionMaybe(userAnswers)

  private def orgWithoutIdDetailsMaybe(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.getOrgWithoutIdDetailsMaybe(userAnswers)

  private def firstContactDetailsSectionMaybe(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.getFirstContactDetailsSectionMaybe(userAnswers)

  private def secondContactDetailsSectionMaybe(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.getSecondContactDetailsSectionMaybe(userAnswers)

  private def indWithNinoRegistrationDetails(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.indWithNinoRegistrationDetailsMaybe(userAnswers)

  private def indWithNinoYourDetails(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.indWithNinoYourDetailsMaybe(userAnswers)

  private def indWithoutIdYourDetails(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.indWithoutIdYourDetailsMaybe(userAnswers)

  private def indContactDetails(userAnswers: UserAnswers)(implicit messages: Messages): Option[Section] =
    helper.indContactDetailsMaybe(userAnswers)

  private def isMatchValidOrNotNeeded(userAnswers: UserAnswers): Boolean =
    userAnswers.hasValidMatch || JourneyType.isWithoutIdJourney(userAnswers.journeyType)

  private def getSectionsMaybe(userAnswers: UserAnswers, journeyType: JourneyType)(implicit messages: Messages) =
    journeyType match {
      case OrgWithUtr   =>
        for {
          section1 <- businessDetailsSectionMaybe(userAnswers)
          section2 <- firstContactDetailsSectionMaybe(userAnswers)
          section3 <- secondContactDetailsSectionMaybe(userAnswers)
        } yield Seq(section1, section2, section3)
      case IndWithNino  =>
        for {
          section1 <- indWithNinoRegistrationDetails(userAnswers)
          section2 <- indWithNinoYourDetails(userAnswers)
          section3 <- indContactDetails(userAnswers)
        } yield Seq(section1, section2, section3)
      case IndWithUtr   =>
        for {
          section1 <- businessDetailsSectionMaybe(userAnswers)
          section2 <- indContactDetails(userAnswers)
        } yield Seq(section1, section2)
      case OrgWithoutId =>
        for {
          section1 <- orgWithoutIdDetailsMaybe(userAnswers)
          section2 <- firstContactDetailsSectionMaybe(userAnswers)
          section3 <- secondContactDetailsSectionMaybe(userAnswers)
        } yield Seq(section1, section2, section3)
      case IndWithoutId =>
        for {
          section1 <- indWithoutIdYourDetails(userAnswers)
          section2 <- indContactDetails(userAnswers)
        } yield Seq(section1, section2)
    }

  private def subscribeAndEnrol()(implicit request: DataRequest[AnyContent], ec: ExecutionContext) = {
    lazy val answers = request.userAnswers
    for {
      userAnswersWithSafeId <- registrationService.registerForWithoutIdJourneys(request.userAnswers)
      subscriptionId        <- subscriptionService.subscribe(userAnswersWithSafeId)
      _                     <- enrolmentCall(answers, subscriptionId)
      _                      = auditAndEmail(userAnswersWithSafeId, request.userAnswers.journeyType, request.affinityGroup, subscriptionId)
      result                <- ResultT.fromFuture {
                                 val updatedUserAnswers = userAnswersWithSafeId.copy(subscriptionId = Some(subscriptionId))
                                 sessionRepository.set(updatedUserAnswers).map { _ =>
                                   Right[ApiError, Result](
                                     Redirect(controllers.routes.RegistrationConfirmationController.onPageLoad())
                                   )
                                 }
                               }
    } yield result
  }

  private def enrolmentCall(userAnswers: UserAnswers, subscriptionId: SubscriptionId)(implicit
      hc: HeaderCarrier
  ): ResultT[Unit] =
    for {
      postcodeMaybe <- helper.getUserPostcode(userAnswers)
      isAbroad      <- helper.getUserIsAbroad(userAnswers)
      result        <- enrolmentService.enrol(subscriptionId, postcodeMaybe, isAbroad)
    } yield result

  private def auditAndEmail(
      userAnswers: UserAnswers,
      maybeJourneyType: Option[JourneyType],
      affinityGroup: AffinityGroup,
      subscriptionId: SubscriptionId
  )(implicit hc: HeaderCarrier): Unit =
    val maybeContactInfo    = getEmailContacts(maybeJourneyType, userAnswers)
    val maybeSubscriptionId = maybeJourneyType match {
      case Some(OrgWithUtr) | Some(OrgWithoutId) => Some(subscriptionId.value)
      case _                                     => None
    }
    fireAndForget("Audit", maybeJourneyType, "Journey type")(journeyType =>
      auditService.auditRegistration(userAnswers, journeyType, affinityGroup)
    )
    fireAndForget("Confirmation emails", maybeContactInfo, "Contact info")(contacts =>
      emailService.sendEmails(contacts, maybeSubscriptionId)
    )

  private def fireAndForget[A](name: String, param: Option[A], paramName: String)(call: A => ResultT[Unit]): Unit =
    param match {
      case Some(a) => Future.delegate(call(a).value).failed.foreach(e => logger.error(s"$name failed", e))
      case None    => logger.warn(s"Skipping $name: $paramName is missing")
    }

}
