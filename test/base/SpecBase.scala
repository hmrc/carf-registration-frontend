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

package base

import config.Constants.ukTimeZoneStringId
import controllers.actions.*
import generators.Generators
import models.*
import models.countries.{Country, CountryUk}
import models.requests.{AddressDetails, ContactDetails}
import models.responses.*
import org.mockito.Mockito.reset
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatest.{BeforeAndAfterEach, EitherValues, OptionValues, TryValues}
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.mockito.MockitoSugar.mock
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.Application
import play.api.i18n.{Messages, MessagesApi}
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.*
import play.api.mvc.PlayBodyParsers
import play.api.test.FakeRequest
import queries.{Gettable, Settable}
import repositories.SessionRepository
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier

import java.time.{Clock, Instant, LocalDate, ZoneId}
import scala.concurrent.ExecutionContext
import scala.util.{Failure, Success}

trait SpecBase
    extends AnyFreeSpec
    with GuiceOneAppPerSuite
    with Matchers
    with TryValues
    with OptionValues
    with ScalaFutures
    with EitherValues
    with IntegrationPatience
    with BeforeAndAfterEach
    with MockitoSugar
    with Generators {

  val userAnswersId: String              = "id"
  val testUtr: UniqueTaxpayerReference   = UniqueTaxpayerReference("1234567890")
  val testUtrString: String              = testUtr.uniqueTaxPayerReference
  val testInternalId: String             = "12345"
  val testSubscriptionId: SubscriptionId = SubscriptionId("CARF0000000001")
  val testSafeId: String                 = "XE0000123456789"
  val testUPRN: Int                      = 123456789

  private val UtcZoneId          = "UTC"
  implicit val fixedClock: Clock = Clock.fixed(Instant.parse("2020-05-20T12:34:56.789012Z"), ZoneId.of(UtcZoneId))

  def emptyUserAnswers: UserAnswers = UserAnswers(id = userAnswersId, lastUpdated = Instant.now(fixedClock))

  def messages(app: Application): Messages = app.injector.instanceOf[MessagesApi].preferred(FakeRequest())

  def injectedParsers: PlayBodyParsers = app.injector.instanceOf[PlayBodyParsers]

  final val mockSessionRepository: SessionRepository       = mock[SessionRepository]
  final val mockDataRetrievalAction: DataRetrievalAction   = mock[DataRetrievalAction]
  final val mockCtUtrRetrievalAction: CtUtrRetrievalAction = mock[CtUtrRetrievalAction]

  override def beforeEach(): Unit = {
    reset(mockSessionRepository, mockDataRetrievalAction, mockCtUtrRetrievalAction)
    super.beforeEach()
  }
  protected def applicationBuilder(
      userAnswers: Option[UserAnswers] = None,
      affinityGroup: AffinityGroup = AffinityGroup.Individual,
      requestUtr: Option[String] = None
  ): GuiceApplicationBuilder =
    new GuiceApplicationBuilder()
      .overrides(
        bind[DataRequiredAction].to[DataRequiredActionImpl],
        bind[IdentifierAction].toInstance(new FakeIdentifierAction(injectedParsers, affinityGroup)),
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalActionProvider(userAnswers, requestUtr)),
        bind[CarfIdRetrievalAction].toInstance(new FakeCarfIdRetrievalAction(injectedParsers)),
        bind[ChangeDetailsDataRequiredAction].toInstance(new FakeChangeDetailsDataRequiredAction(userAnswers)),
        bind[BasicAuthAction].toInstance(new FakeBasicAuthAction(injectedParsers)),
        bind[PasscodeAction].toInstance(new FakePasscodeAction(injectedParsers)),
        bind[SubmissionLockAction].to[FakeSubmissionLockAction],
        bind[SessionRepository].toInstance(mockSessionRepository)
      )

  implicit val hc: HeaderCarrier    = HeaderCarrier()
  implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global

  implicit class UserAnswersExtension(userAnswers: UserAnswers) {

    def withPage[T](page: Settable[T] & Gettable[T], value: T)(implicit
        writes: Writes[T],
        rds: Reads[T]
    ): UserAnswers = {
      val updatedData = userAnswers.data.setObject(page.path, Json.toJson(value)) match {
        case JsSuccess(jsValue, _) =>
          Success(jsValue)
        case JsError(errors)       =>
          Failure(JsResultException(errors))
      }
      userAnswers.copy(data = updatedData.success.value)
    }

    def withoutPage[T](page: Settable[T])(implicit writes: Writes[T]): UserAnswers =
      userAnswers.remove(page).success.value

  }

  lazy val testIndFindAddress: IndFindAddress = IndFindAddress("SW1A 1AA", Some("10"))

  val clock: Clock = Clock.fixed(Instant.ofEpochMilli(1718118467838L), ZoneId.of(ukTimeZoneStringId))

  lazy val testPostcode: String = validPostcodes.sample.value

  lazy val testIsThisYourBusinessPageDetails = IsThisYourBusinessPageDetails(testBusinessDetails, Some(true))

  def oneAddressResponse: AddressResponse =
    AddressResponse(
      id = "123",
      uprn = testUPRN,
      address = AddressRecord(
        lines = List("1 Test", "Test Street", "Test Region"),
        town = "Testingtown",
        postcode = testPostcode,
        country = CountryRecord(code = "GB", name = "United Kingdom")
      )
    )

  lazy val testAddressUk: AddressUk = AddressUk(
    addressLine1 = "1 Test",
    addressLine2 = Some("Test Street"),
    addressLine3 = Some("Test Region"),
    townOrCity = "Testingtown",
    postCode = testPostcode,
    countryUk = CountryUk("GB", "United Kingdom")
  )

  lazy val testAddressAndUprns: Seq[AddressAndUPRN] = Seq(
    AddressAndUPRN(testAddressUk, testUPRN),
    AddressAndUPRN(testAddressUk, testUPRN),
    AddressAndUPRN(testAddressUk, testUPRN)
  )

  lazy val multipleAddressResponses: Seq[AddressResponse] =
    Seq(oneAddressResponse, oneAddressResponse, oneAddressResponse)

  val testSignOutUrl: String       = "http://localhost:9553/bas-gateway/sign-out-without-state"
  val testLoginContinueUrl: String = "http://localhost:17000/register-for-cryptoasset-reporting"

  val testAddressRegistrationResponse = AddressRegistrationResponse(
    addressLine1 = "2 High Street",
    addressLine2 = Some("Birmingham"),
    addressLine3 = None,
    addressLine4 = None,
    postalCode = Some("B23 2AZ"),
    countryCode = "GB",
    countryName = None
  )

  val testBusinessDetails =
    BusinessDetails(name = "TestName", address = testAddressRegistrationResponse, safeId = testSafeId)

  val testName           = "Bob"
  val testNameAlt        = "Rob"
  val testEmail          = "hi@example.com"
  val testEmailAlt       = "bye@example.com"
  val testPhone          = "07123456789"
  val testDob: LocalDate = LocalDate.of(1990, 1, 31)

  def testIndividualDisplaySubscriptionResponse(hasPhone: Boolean) = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = DisplaySubscriptionContact(
          individual =
            Some(DisplaySubscriptionIndividual(firstName = "Timmy", middleName = Some("Tim"), lastName = "Timothy")),
          organisation = None,
          email = testEmail,
          phone = if (hasPhone) Some(testPhone) else None,
          mobile = None
        ),
        secondaryContact = None
      )
    )
  )

  def testOrganisationContact = DisplaySubscriptionContact(
    individual = None,
    organisation = Some(DisplaySubscriptionOrganisation(name = "Bobby")),
    email = testEmail,
    phone = Some(testPhone),
    mobile = None
  )

  def testOrganisationContactAlt = DisplaySubscriptionContact(
    individual = None,
    organisation = Some(DisplaySubscriptionOrganisation(name = "Robby")),
    email = testEmailAlt,
    phone = Some(testPhone),
    mobile = None
  )

  lazy val testOrganisationDisplaySubscriptionResponse = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = testOrganisationContact,
        secondaryContact = None
      )
    )
  )

  lazy val testDisplaySubscriptionResponseWithoutBusinessName = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = None,
        gbUser = true,
        primaryContact = testOrganisationContact,
        secondaryContact = None
      )
    )
  )

  lazy val testOrganisationDisplaySubscriptionResponseSecondContact = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = testOrganisationContact,
        secondaryContact = Some(testOrganisationContact)
      )
    )
  )

  lazy val testOrganisationDisplaySubscriptionResponseSecondContactDifferentDetails =
    DisplaySubscriptionResponse(success =
      DisplaySubscriptionSuccess(
        processingDate = LocalDate.now().toString,
        carfSubscriptionDetails = DisplaySubscriptionDetails(
          carfReference = testSubscriptionId.value,
          tradingName = Some("testTradingName"),
          gbUser = true,
          primaryContact = testOrganisationContact,
          secondaryContact = Some(testOrganisationContactAlt)
        )
      )
    )

  lazy val testOrganisationDisplaySubscriptionResponseWithNoPhone = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = testOrganisationContact.copy(phone = None),
        secondaryContact = None
      )
    )
  )

  lazy val testOrgDisplaySubscriptionResponseWithSecondaryNoPhone = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = testOrganisationContact,
        secondaryContact = Some(testOrganisationContact.copy(phone = None))
      )
    )
  )

  lazy val testInvalidDisplaySubscriptionResponseBoth = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = DisplaySubscriptionContact(
          individual =
            Some(DisplaySubscriptionIndividual(firstName = "Timmy", middleName = Some("Tim"), lastName = "Timothy")),
          organisation = Some(DisplaySubscriptionOrganisation(name = "Timmy Ltd.")),
          email = testEmail,
          phone = Some(testPhone),
          mobile = None
        ),
        secondaryContact = None
      )
    )
  )

  val testInvalidDisplaySubscriptionResponse = DisplaySubscriptionResponse(success =
    DisplaySubscriptionSuccess(
      processingDate = LocalDate.now().toString,
      carfSubscriptionDetails = DisplaySubscriptionDetails(
        carfReference = testSubscriptionId.value,
        tradingName = Some("testTradingName"),
        gbUser = true,
        primaryContact = DisplaySubscriptionContact(
          individual = None,
          organisation = None,
          email = testEmail,
          phone = Some(testPhone),
          mobile = None
        ),
        secondaryContact = None
      )
    )
  )

  val testContactDetails = ContactDetails(
    emailAddress = testEmail,
    phoneNumber = Some(testPhone)
  )

  val testAddressDetails = AddressDetails(
    addressLine1 = "123 Test Street",
    addressLine2 = Some("Test Area"),
    addressLine3 = None,
    townOrCity = "Test City",
    postalCode = Some("TE5T 1NG"),
    countryCode = "GB"
  )

  val testAddressDetailsUk = AddressDetails(
    addressLine1 = "1 Test",
    addressLine2 = Some("Test Street"),
    addressLine3 = Some("Test Region"),
    townOrCity = "Testingtown",
    postalCode = Some(testPostcode),
    countryCode = "GB"
  )

  val testBusinessAddress = OrganisationBusinessAddress(
    addressLine1 = "123 Test Street",
    addressLine2 = Some("Test Area"),
    region = None,
    townOrCity = "Test City",
    postcode = Some("TE5T 1NG"),
    country = Country("GB", "United Kingdom")
  )

  val testIndWithoutIdAddressNonUk: IndWithoutIdAddressNonUk = IndWithoutIdAddressNonUk(
    addressLine1 = "1 Test",
    addressLine2 = Some("Test Street"),
    townOrCity = "Testingchussets",
    region = Some("North of X"),
    postcode = Some("123456"),
    country = Country(code = "IE", description = "Ireland")
  )

  val testAddressDetailsIndNonUk = AddressDetails(
    addressLine1 = "1 Test",
    addressLine2 = Some("Test Street"),
    addressLine3 = Some("North of X"),
    townOrCity = "Testingchussets",
    postalCode = Some("123456"),
    countryCode = "IE"
  )
}
