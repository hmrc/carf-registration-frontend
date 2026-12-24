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

package itutil

import com.github.tomakehurst.wiremock.client.WireMock.{reset, resetAllScenarios}
import models.UserAnswers
import org.mongodb.scala.SingleObservableFuture
import org.mongodb.scala.bson.BsonDocument
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach}
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.ws.WSClient
import play.api.mvc.{CookieHeaderEncoding, Session, SessionCookieBaker}
import play.api.test.Helpers.{await, defaultAwaitTimeout}
import repositories.SessionRepository
import uk.gov.hmrc.crypto.PlainText
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.filters.crypto.SessionCookieCrypto

import java.time.{Clock, Instant, ZoneId}
import scala.concurrent.duration.{DurationInt, FiniteDuration}

trait ApplicationWithWiremock
    extends AnyFreeSpec
    with SessionDatabaseOperations
    with Matchers
    with ScalaFutures
    with GuiceOneServerPerSuite
    with BeforeAndAfterAll
    with BeforeAndAfterEach
    with IntegrationPatience
    with ITTestData:

  lazy val wireMock = new WireMock

  val extraConfig: Map[String, Any] =
    Map[String, Any](
      "microservice.services.auth.host"                         -> WireMockConstants.stubHost,
      "microservice.services.auth.port"                         -> WireMockConstants.stubPort,
      "microservice.services.carf-account.host"                 -> WireMockConstants.stubHost,
      "microservice.services.carf-account.port"                 -> WireMockConstants.stubPort,
      "microservice.services.tax-enrolments.host"               -> WireMockConstants.stubHost,
      "microservice.services.tax-enrolments.port"               -> WireMockConstants.stubPort,
      "microservice.services.tax-enrolments.url"                -> WireMockConstants.stubEnrolmentsUri,
      "microservice.services.address-lookup.host"               -> WireMockConstants.stubHost,
      "microservice.services.address-lookup.port"               -> WireMockConstants.stubPort,
      "microservice.services.email.protocol"                    -> "http",
      "microservice.services.email.host"                        -> wireMock.stubHost,
      "microservice.services.email.port"                        -> wireMock.port(),
      "microservice.services.email.url"                         -> s"${wireMock.url}/hmrc/email",
      "microservice.services.email.force"                       -> true,
      "play.http.router"                                        -> "testOnlyDoNotUseInAppConf.Routes",
      "json.encryption.key"                                     -> "fqpLDZ4sumDsekHkeEBlCA==",
      "json.encryption.previousKeys"                            -> "[]",
      "play.filters.csrf.header.bypassHeaders.Csrf-Token"       -> "nocheck",
      "play.filters.csrf.header.bypassHeaders.X-Requested-With" -> "*"
    )

  override lazy val app: Application = new GuiceApplicationBuilder()
    .configure(extraConfig)
    .build()

  lazy val wsClient: WSClient              = app.injector.instanceOf[WSClient]
  val sessionRepository: SessionRepository = app.injector.instanceOf[SessionRepository]

  override protected def beforeAll(): Unit =
    wireMock.start()
    super.beforeAll()

  override def beforeEach(): Unit = {
    await(sessionRepository.collection.deleteMany(BsonDocument()).toFuture())
    resetAllScenarios()
    reset()
    wireMock.resetAll()
    super.beforeEach()
  }

  override def afterAll(): Unit =
    wireMock.stop()
    super.afterAll()

  private val UtcZoneId          = "UTC"
  implicit val fixedClock: Clock = Clock.fixed(Instant.parse("2020-05-20T12:34:56.789012Z"), ZoneId.of(UtcZoneId))

  def emptyUserAnswers: UserAnswers = UserAnswers(id = userAnswersId, lastUpdated = Instant.now(fixedClock))

  implicit val duration: FiniteDuration = 5.seconds

  val baseUrl: String = s"http://localhost:$port/register-for-cryptoasset-reporting"

  implicit val hc: HeaderCarrier = HeaderCarrier()

  val sessionBaker: SessionCookieBaker           = app.injector.instanceOf[SessionCookieBaker]
  val cookieHeaderEncoding: CookieHeaderEncoding = app.injector.instanceOf[CookieHeaderEncoding]
  val sessionCookieCrypto: SessionCookieCrypto   = app.injector.instanceOf[SessionCookieCrypto]

  val authData: Map[String, String]       = Map("authToken" -> AUTHORIZE_HEADER_VALUE)
  val sessionAndAuth: Map[String, String] = Map("authToken" -> AUTHORIZE_HEADER_VALUE, "sessionId" -> sessionId)

  def createSessionCookieAsString(sessionData: Map[String, String]): String = {
    val sessionCookie               = sessionBaker.encodeAsCookie(Session(sessionData))
    val encryptedSessionCookieValue =
      sessionCookieCrypto.crypto.encrypt(PlainText(sessionCookie.value)).value
    val encryptedSessionCookie      =
      sessionCookie.copy(value = encryptedSessionCookieValue)
    cookieHeaderEncoding.encodeCookieHeader(Seq(encryptedSessionCookie))
  }

  val authCookie: String           = createSessionCookieAsString(authData).substring(5)
  val authAndSessionCookie: String = createSessionCookieAsString(sessionAndAuth).substring(5)
