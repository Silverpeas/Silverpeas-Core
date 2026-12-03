/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.silverpeas.core.security.authentication;

import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import org.silverpeas.core.SilverpeasExceptionMessages;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.admin.service.AdminController;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.security.authentication.AuthenticationResponse.Status;
import org.silverpeas.core.security.authentication.exception.*;
import org.silverpeas.core.security.authentication.twofactor.TwoFactorAuthenticationService;
import org.silverpeas.core.security.authentication.twofactor.model.TwoFactorAuthentication;
import org.silverpeas.core.security.authentication.twofactor.TrustedDeviceService;
import org.silverpeas.core.security.encryption.ContentEncryptionService;
import org.silverpeas.core.security.authentication.twofactor.repository.TwoFactorSecretRepository;
import org.silverpeas.core.security.authentication.verifier.AuthenticationUserVerifierFactory;
import org.silverpeas.core.security.authentication.verifier.UserCanLoginVerifier;
import org.silverpeas.kernel.SilverpeasRuntimeException;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;

import javax.naming.InitialContext;
import javax.sql.DataSource;
import java.sql.Connection;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static java.util.Arrays.stream;

/**
 * A service for authenticating a user in Silverpeas. This service is the entry point for any
 * authentication process as it wraps all the mechanism and the delegation to perform the actual
 * authentication.
 * <p>
 * This service wraps all the mechanism to perform the authentication process itself. It uses for
 * doing an authentication server that is mapped with the user domain.
 */
@Service
public class AuthenticationService implements Authentication {
  private static final String TWO_FACTOR_MANDATORY_SETTING = "twoFactorTotpMandatory";
  private static final String TWO_FACTOR_ENABLED_SETTING = "twoFactorTotpEnabled";

  private static final String DATA_SOURCE_JNDI_NAME;
  private static final String DOMAIN_TABLE_NAME;
  private static final String DOMAIN_ID_COLUMN_NAME;
  private static final String DOMAIN_AUTHENTICATION_SERVER_COLUMN_NAME;
  private static final String KEY_STORE_TABLE_NAME;
  private static final String KEY_STORE_KEY_COLUMN_NAME;
  private static final String KEY_STORE_LOGIN_COLUMN_NAME;
  private static final String KEY_STORE_DOMAIN_ID_COLUMN_NAME;
  private static final String USER_TABLE_NAME;
  private static final String USER_ID_COLUMN_NAME;
  private static final String USER_LOGIN_COLUMN_NAME;
  private static final String USER_DOMAIN_COLUMN_NAME;
  private static final SettingBundle AUTHENTICATION_SETTINGS = ResourceLocator.getSettingBundle(
      "org.silverpeas.authentication.settings.authenticationSettings");
  private static final SecureRandom KEY_GENERATOR = new SecureRandom();

  @Inject
  private AdminController adminController;

  @Inject
  private TwoFactorAuthenticationService twoFactorAuthenticationService;

  @Inject
  private TrustedDeviceService trustedDeviceService;

  @Inject
  private ContentEncryptionService encryptionService;

  @Inject
  private TwoFactorSecretRepository keyResetRepository;

  private static final Predicate<Domain> DOMAIN_WITH_AUTHENTICATION_SERVER = d -> {
    final AuthenticationServer authenticationServer =
        AuthenticationServer.getAuthenticationServer(d.getAuthenticationServer());
    return authenticationServer.hasProtocols();
  };

  /**
   * Constructs a new AuthenticationService instance.
   */
  protected AuthenticationService() {
  }

  /**
   * Opens a new connection to the Silverpeas database.
   */
  private static Connection openConnection() throws AuthenticationException {
    Connection connection;

    try {
      DataSource dataSource = InitialContext.doLookup(DATA_SOURCE_JNDI_NAME);
      connection = dataSource.getConnection();
    } catch (Exception iex) {
      throw new AuthenticationHostException(
          "Connection failure with datasource " + DATA_SOURCE_JNDI_NAME, iex);
    }
    return connection;
  }

  /**
   * Closes the specified connection to the Silverpeas database
   */
  private static void closeConnection(Connection con) {
    DBUtil.close(con);
  }

  /**
   * Gets all the available user domains. A domain in Silverpeas is a repository of users with its
   * own authentication process.
   * <p>
   * At each user domain is associated an authentication server that is responsible for the
   * authentication of the domain's users.
   * @return an unmodifiable list of user domains.
   */
  @Nonnull
  public List<AuthDomain> getAllAuthDomains() {
    List<AuthDomain> domains;
    try {
      domains = stream(Administration.get()
          .getAllDomains()).filter(DOMAIN_WITH_AUTHENTICATION_SERVER)
          .collect(Collectors.toList());
    } catch (AdminException e) {
      SilverLogger.getLogger(this).error(e);
      domains = Collections.emptyList();
    }
    return domains;
  }

  @Override
  public AuthenticationResponse authenticate(final AuthenticationCredential userCredential) {
    AuthenticationResponse result;
    try {
      String token = checkAuthentication(userCredential);
      if (StringUtil.isNotDefined(token)) {
        // defensive: a successful authentication must come with a token identifying the user.
        // Without it, no session can be opened, so treat it as an authentication failure.
        SilverLogger.getLogger(this)
            .error("Authentication succeeded without any token for login ''{0}'' in domain {1}",
            userCredential.getLogin(), userCredential.getDomainId());
        result = AuthenticationResponse.error(Status.UNKNOWN_FAILURE);
      } else {
        result = AuthenticationResponse.succeed(token);
      }
    } catch (AuthenticationBadCredentialException e) {
      if (isThereMultipleDomainsDefined()) {
        result = AuthenticationResponse.error(Status.BAD_LOGIN_PASSWORD_DOMAIN);
      } else {
        result = AuthenticationResponse.error(Status.BAD_LOGIN_PASSWORD);
      }
    } catch (AuthenticationPwdNotAvailException e) {
      result = AuthenticationResponse.error(Status.NO_PASSWORD);
    } catch (AuthenticationPasswordExpired e) {
      result = AuthenticationResponse.error(Status.PASSWORD_EXPIRED);
    } catch (AuthenticationPasswordMustBeChangedAtNextLogon e) {
      result = AuthenticationResponse.error(Status.PASSWORD_TO_CHANGE);
    } catch (AuthenticationPasswordMustBeChangedOnFirstLogin e) {
      result = AuthenticationResponse.error(Status.PASSWORD_TO_CHANGE_ON_FIRST_LOGIN);
    } catch (AuthenticationTwoFactorRequiredException e) {
      // A valid password was provided, but the configured second factor is required.
      // This is an intermediate authentication state, not an authentication failure.
      result = AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
    } catch (AuthenticationUserAccountBlockedException e) {
      result = AuthenticationResponse.error(Status.USER_ACCOUNT_BLOCKED);
    } catch (AuthenticationUserAccountDeactivatedException e) {
      result = AuthenticationResponse.error(Status.USER_ACCOUNT_DEACTIVATED);
    } catch (AuthenticationException ae) {
      // Keep the original exception in the logs so that authentication failures which occur
      // before the second-factor decision can be diagnosed without exposing implementation
      // details to the caller.
      SilverLogger.getLogger(this).error("Authentication failed unexpectedly", ae);
      result = AuthenticationResponse.error(Status.UNKNOWN_FAILURE);
    }

    logAuthenticationResult(result, userCredential);

    return result;
  }

  /**
   * Logs a pending second factor as a normal step and failed authentication as an error.
   * @param result the outcome of the authentication attempt.
   * @param userCredential the credentials identifying the user and domain.
   */
  private void logAuthenticationResult(final AuthenticationResponse result,
      final AuthenticationCredential userCredential) {
    if (result.getStatus() == Status.TWO_FACTOR_REQUIRED) {
      SilverLogger.getLogger(this).info(
          "Authentication requires a second factor for login ''{0}'' in domain {1}",
          userCredential.getLogin(), userCredential.getDomainId());
    } else if (!result.getStatus().succeeded()) {
      SilverLogger.getLogger(this)
          .error("Authentication error ({0}) with login ''{1}'' and domain id ''{2}''",
              result.getStatus().toString(), userCredential.getLogin(),
              userCredential.getDomainId());
    }
  }

  private String checkAuthentication(final AuthenticationCredential userCredential)
      throws AuthenticationException {
    final String key;
    if (userCredential.hasBeenRemotelyAuthenticated()) {
      key = authenticateByLoginAndDomain(userCredential);
    } else {
      key = authenticateByLoginAndPasswordAndDomain(userCredential);
    }
    return key;
  }

  /**
   * Authenticates the user with the login, password, and domain contained in the specified
   * authentication credential.
   * @param credential an authentication credential with the login and the password of the user, and
   * with the domain to which the user belongs.
   * @return an authentication key if the authentication succeed, null otherwise.
   */
  private String authenticateByLoginAndPasswordAndDomain(AuthenticationCredential credential)
      throws AuthenticationException {
    // Test data coming from calling page
    String password = credential.getPassword();
    String domainId = credential.getDomainId();
    if (password == null || domainId == null) {
      throw new AuthenticationPwdNotAvailException("No password or no domain is specified!");
    }

    // Verify that the user can log in
    AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential).verify();

    try (Connection connection = openConnection()) {
      AuthenticationServer authenticationServer = getAuthenticationServer(connection, domainId);

      // Store information about password change capabilities
      credential.getCapabilities()
          .put(AuthenticationProtocol.PASSWORD_CHANGE_ALLOWED,
              authenticationServer.isPasswordChangeAllowed() ? "yes" : "no");

      // Authentication test
      authenticationServer.authenticate(credential);

      // Password authentication has succeeded. Do not create the Silverpeas authentication
      // token before the second factor has been validated.
      if (isTwoFactorEnabled()) {
        final int userId = getUserId(credential);
        if (!isAnonymousUser(userId)) {
          final boolean configured = twoFactorAuthenticationService.getAuthentication(userId)
              .map(TwoFactorAuthentication::isEnabled)
              .orElse(false);
          final boolean mandatory = AUTHENTICATION_SETTINGS.getBoolean(
              TWO_FACTOR_MANDATORY_SETTING, false);
          if (configured || mandatory) {
            throw new AuthenticationTwoFactorRequiredException();
          }
        }
      }

      // Generate a random key and store it in database
      return getAuthToken(credential);

    } catch (SQLException e) {
      SilverLogger.getLogger(this).warn(e);
      throw new AuthenticationException(e);
    }
  }

  /**
   * Authenticates the user only by its login and the domain to which he belongs.
   * @param credential an authentication credential with the login and the domain to which the user
   * belongs.
   * @return an authentication key if the authentication succeed.
   * @throws AuthenticationBadCredentialException if no user matches the login in the domain.
   * @throws AuthenticationException if the authentication fails for any other reason.
   */
  private String authenticateByLoginAndDomain(AuthenticationCredential credential)
      throws AuthenticationException {
    // Test data coming from calling page
    String login = credential.getLogin();
    String domainId = credential.getDomainId();
    if (domainId == null) {
      throw new AuthenticationException("No domain is specified!");
    }
    final boolean authenticationOK;
    try (Connection connection = openConnection()) {
      final JdbcSqlQuery query = JdbcSqlQuery.select(USER_ID_COLUMN_NAME)
          .from(USER_TABLE_NAME)
          .where(USER_DOMAIN_COLUMN_NAME + " = ?", Integer.parseInt(domainId));
      if (credential.loginIgnoreCase()) {
        query.and("lower(" + USER_LOGIN_COLUMN_NAME + ") = lower(?)", login);
      } else {
        query.and(USER_LOGIN_COLUMN_NAME + " = ?", login);
      }
      authenticationOK = !query.executeWith(connection, row -> true).isEmpty();
    } catch (Exception ex) {
      SilverLogger.getLogger(this).warn(ex);
      throw new AuthenticationException(ex);
    }

    if (!authenticationOK) {
      throw new AuthenticationBadCredentialException(
          "No user with login ''{0}'' in domain {1}", login, domainId);
    }

    // Verify that the user can log in
    AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential).verify();

    // Do not create the Silverpeas authentication token before the second factor
    // has been validated, including for remotely authenticated users.
    if (isTwoFactorEnabled()) {
      final int userId = getUserId(credential);
      if (!isAnonymousUser(userId)) {
        final boolean configured = twoFactorAuthenticationService.getAuthentication(userId)
            .map(TwoFactorAuthentication::isEnabled)
            .orElse(false);
        final boolean mandatory = AUTHENTICATION_SETTINGS.getBoolean(
            TWO_FACTOR_MANDATORY_SETTING, false);
        if (configured || mandatory) {
          throw new AuthenticationTwoFactorRequiredException();
        }
      }
    }

    // Generate a random key and store it in database
    try {
      return getAuthToken(credential);
    } catch (Exception e) {
      SilverLogger.getLogger(this).warn(e);
      throw new AuthenticationException(e);
    }
  }

  /**
   * Changes the password of the specified user credential with the specified new one. In order to
   * change the password of a user, the user will be first authenticated. The specified credential
   * won't be updated by the password change.
   * @param credential the current authentication credential of the user.
   * @param newPassword User new password the new password to set.
   * @throws AuthenticationException if an error occurs while changing the password of the specified
   * credential.
   */
  public void changePassword(AuthenticationCredential credential, String newPassword)
      throws AuthenticationException {
    changePasswordAndEmail(credential, newPassword, null);
  }

  /**
   * Changes the password and email of the specified user credential with the specified new ones. In
   * order to change the password and email of a user, the user will be first authenticated. The
   * specified credential won't be updated by the password change.
   * @param credential the current authentication credential of the user.
   * @param newPassword User new password the new password to set.
   * @param email User email the email to set.
   * @throws AuthenticationException if an error occurs while changing the password and email of the
   * specified credential.
   */
  public void changePasswordAndEmail(AuthenticationCredential credential, String newPassword,
      String email) throws AuthenticationException {
    // Test data coming from calling page
    String oldPassword = credential.getPassword();
    String domainId = credential.getDomainId();
    if (oldPassword == null || domainId == null || newPassword == null) {
      throw new AuthenticationBadCredentialException("The password or the domain isn't set!");
    }

    // Verify that the user can log in
    final UserCanLoginVerifier userCanLoginVerifier =
        AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential);
    userCanLoginVerifier.verify();
    try (Connection connection = openConnection()) {
      getAuthenticationServer(connection, domainId).changePassword(credential, newPassword);
      AuthenticationUserVerifierFactory.removeFromRequestCache(userCanLoginVerifier.getUser());
    } catch (AuthenticationException ex) {
      SilverLogger.getLogger(this).warn(ex);
      throw ex;
    } catch (SQLException e) {
      SilverLogger.getLogger(this).error(e);
      throw new SilverpeasRuntimeException(e);
    }

    // Treatments on password change
    onPasswordAndEmailChanged(credential, email);
  }

  /**
   * Checks the global switch and whether the configured encryption key can actually be read.
   * Missing or inaccessible keys invalidate existing enrollments and their credentials. The normal
   * password or remote authentication checks still apply before a session can be opened.
   */
  private boolean isTwoFactorEnabled() {
    if (!AUTHENTICATION_SETTINGS.getBoolean(TWO_FACTOR_ENABLED_SETTING, false)) {
      return false;
    }
    if (!encryptionService.isCipherKeyDefined()) {
      keyResetRepository.resetAll();
      return false;
    }
    return true;
  }

  private boolean isAnonymousUser(final int userId) {
    final UserDetail user = UserDetail.getById(String.valueOf(userId));
    return user != null && user.isAnonymous();
  }

  /**
   * Checks whether the TOTP authentication of the specified user is temporarily locked.
   * @param login the user login.
   * @param domainId the user domain identifier.
   * @return true when the configured second factor is locked.
   */
  public boolean isTwoFactorLocked(final String login, final String domainId) {
    try {
      if (!isTwoFactorEnabled()) {
        return false;
      }
      final AuthenticationCredential credential =
          AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
      final int userId = getUserId(credential);
      return twoFactorAuthenticationService.getAuthentication(userId)
          .map(authentication -> authentication.isEnabled() && authentication.isLocked())
          .orElse(false);
    } catch (AuthenticationException e) {
      SilverLogger.getLogger(this).warn(e);
      return false;
    }
  }

  /**
   * Completes a pending local authentication with the second factor.
   *
   * <p>No password is accepted by this method. The caller must already have authenticated
   * the user with the password and keep the pending authentication state server-side.</p>
   *
   * @param login the password-authenticated user login.
   * @param domainId the user domain identifier.
   * @param code the TOTP or single-use recovery code.
   * @return the authentication token on success, or a pending second-factor response.
   */
  public AuthenticationResponse authenticateTwoFactor(
      final String login, final String domainId, final String code) {
    try {
      if (!isTwoFactorEnabled()) {
        return AuthenticationResponse.error(Status.BAD_LOGIN_PASSWORD);
      }
      final AuthenticationCredential credential =
          AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
      final int userId = getUserId(credential);
      // A recovery code has 10 characters from the configured recovery alphabet.
      // Route to exactly one validator so a failed attempt is counted only once.
      final String normalizedCode = code == null ? "" :
          code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
      final boolean recoveryCode = normalizedCode.matches("[ABCDEFGHJKLMNPQRSTUVWXYZ2-9]{10}");
      final boolean valid = recoveryCode
          ? twoFactorAuthenticationService.validateRecoveryCode(userId, code)
          : twoFactorAuthenticationService.validate(userId, code);
      if (!valid) {
        return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
      }

      AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential).verify();
      return AuthenticationResponse.succeed(getAuthToken(credential));
    } catch (AuthenticationException e) {
      SilverLogger.getLogger(this).warn(e);
      return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
    }
  }

  /**
   * Completes a pending authentication with a trusted device.
   *
   * @param login the user login.
   * @param domainId the user domain identifier.
   * @param trustedDeviceToken the trusted-device token received from the browser.
   * @param userAgent the current browser user-agent.
   * @return the authentication response, including a rotated trusted-device token on success.
   */
  public AuthenticationResponse authenticateTrustedDevice(final String login,
      final String domainId, final String trustedDeviceToken, final String userAgent) {
    try {
      if (!isTwoFactorEnabled() ||
          !AUTHENTICATION_SETTINGS.getBoolean("twoFactorTrustedDeviceEnabled", false) ||
          !StringUtil.isDefined(trustedDeviceToken)) {
        return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
      }

      final AuthenticationCredential credential =
          AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
      final int userId = getUserId(credential);
      final String rotatedToken = trustedDeviceService.validateAndRotate(
          userId, trustedDeviceToken, userAgent);
      if (!StringUtil.isDefined(rotatedToken)) {
        return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
      }

      AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential).verify();
      return AuthenticationResponse.succeed(getAuthToken(credential), rotatedToken);
    } catch (AuthenticationException e) {
      SilverLogger.getLogger(this).warn(e);
      return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
    }
  }

  /**
   * Creates a trusted-device token for a user after a successful second-factor authentication.
   *
   * @param login the user login.
   * @param domainId the user domain identifier.
   * @param userAgent the browser user-agent.
   * @return the clear-text trusted-device token.
   * @throws AuthenticationException if the authenticated user cannot be resolved.
   */
  public String createTrustedDevice(final String login, final String domainId,
      final String userAgent) throws AuthenticationException {
    final AuthenticationCredential credential =
        AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
    final int userId = getUserId(credential);
    return trustedDeviceService.create(userId, userAgent);
  }

  /**
   * Gets the remaining validity of a trusted-device token, in seconds.
   *
   * @param login the user login.
   * @param domainId the user domain identifier.
   * @param token the clear-text browser token.
   * @return the remaining lifetime in seconds, or zero when the token is unknown or expired.
   * @throws AuthenticationException if the authenticated user cannot be resolved.
   */
  public long getTrustedDeviceRemainingLifetime(final String login,
      final String domainId, final String token) throws AuthenticationException {
    final AuthenticationCredential credential =
        AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
    return trustedDeviceService.getRemainingLifetime(getUserId(credential), token);
  }

  /**
   * Indicates whether the user must enroll a TOTP factor before completing authentication.
   *
   * @param login the user login.
   * @param domainId the user domain identifier.
   * @return whether mandatory two-factor authentication requires an enrollment.
   */
  public boolean isTwoFactorEnrollmentRequired(final String login, final String domainId) {
    if (!isTwoFactorEnabled() ||
        !AUTHENTICATION_SETTINGS.getBoolean(TWO_FACTOR_MANDATORY_SETTING, false)) {
      return false;
    }
    try {
      final AuthenticationCredential credential =
          AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
      final int userId = getUserId(credential);
      return twoFactorAuthenticationService.getAuthentication(userId)
          .map(authentication -> !authentication.isEnabled())
          .orElse(true);
    } catch (AuthenticationException e) {
      SilverLogger.getLogger(this).warn(e);
      return false;
    }
  }

  /**
   * Starts a TOTP enrollment for a user whose password has already been authenticated.
   *
   * @param login the password-authenticated user login.
   * @param domainId the user domain identifier.
   * @return the pending authenticator configuration.
   * @throws AuthenticationException if the authenticated user cannot be resolved.
   */
  public TwoFactorAuthentication startTwoFactorEnrollment(final String login, final String domainId)
      throws AuthenticationException {
    final AuthenticationCredential credential =
        AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
    final int userId = getUserId(credential);
    return twoFactorAuthenticationService.startEnrollment(userId);
  }

  /**
   * Confirms a mandatory TOTP enrollment and creates the final authentication token.
   *
   * @param login the password-authenticated user login.
   * @param domainId the user domain identifier.
   * @param code the code proving possession of the pending authenticator.
   * @return the authentication token on success, or a pending second-factor response.
   */
  public AuthenticationResponse authenticateTwoFactorEnrollment(
      final String login, final String domainId, final String code) {
    try {
      if (!isTwoFactorEnabled() ||
          !AUTHENTICATION_SETTINGS.getBoolean(TWO_FACTOR_MANDATORY_SETTING, false)) {
        return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
      }
      final AuthenticationCredential credential =
          AuthenticationCredential.newWithAsLogin(login).withAsDomainId(domainId);
      final int userId = getUserId(credential);
      if (!twoFactorAuthenticationService.confirmEnrollment(userId, code)) {
        return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
      }
      AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential).verify();
      return AuthenticationResponse.succeed(getAuthToken(credential));
    } catch (AuthenticationException e) {
      SilverLogger.getLogger(this).warn(e);
      return AuthenticationResponse.error(Status.TWO_FACTOR_REQUIRED);
    }
  }

  private int getUserId(final Connection connection,
      final AuthenticationCredential credential) throws AuthenticationException {
    final String domainId = credential.getDomainId();
    if (!StringUtil.isInteger(domainId)) {
      throw new AuthenticationException("Unable to resolve the user domain");
    }

    final JdbcSqlQuery query = JdbcSqlQuery.select(USER_ID_COLUMN_NAME)
        .from(USER_TABLE_NAME)
        .where(USER_DOMAIN_COLUMN_NAME + " = ?", Integer.parseInt(domainId));

    if (credential.loginIgnoreCase()) {
      query.and("lower(" + USER_LOGIN_COLUMN_NAME + ") = lower(?)", credential.getLogin());
    } else {
      query.and(USER_LOGIN_COLUMN_NAME + " = ?", credential.getLogin());
    }

    try {
      final Integer userId = query.executeUniqueWith(connection,
          row -> row.getInt(USER_ID_COLUMN_NAME));
      if (userId == null || userId < 0) {
        throw new AuthenticationException("Unable to resolve the authenticated user");
      }
      return userId;
    } catch (SQLException e) {
      throw new AuthenticationException("Unable to resolve the authenticated user", e);
    }
  }

  private int getUserId(final AuthenticationCredential credential) throws AuthenticationException {
    try (Connection connection = openConnection()) {
      return getUserId(connection, credential);
    } catch (SQLException e) {
      throw new AuthenticationException("Unable to resolve the authenticated user", e);
    }
  }

  @Override
  public String getAuthToken(AuthenticationCredential credential) {
    String authKey = generateToken();
    storeAuthenticationKey(credential.getLogin(), credential.getDomainId(), authKey);
    return authKey;
  }

  @Override
  public User getUserByAuthToken(final String authToken) throws AuthenticationException {
    Administration admin = Administration.get();
    try {
      String userId = admin.getUserIdByAuthenticationKey(authToken);
      return admin.getUserDetail(userId);
    } catch (AdminException e) {
      throw new AuthenticationException(e);
    }
  }

  /**
   * Gets the Authentication server name for the given domain.
   * @param domainId the unique domain identifier.
   * @return the authentication server name related to the specified domain.
   */
  private String getAuthenticationServerName(Connection con, String domainId)
      throws AuthenticationException {
    JdbcSqlQuery query = JdbcSqlQuery.select(DOMAIN_AUTHENTICATION_SERVER_COLUMN_NAME)
        .from(DOMAIN_TABLE_NAME)
        .where(DOMAIN_ID_COLUMN_NAME + " = ?", Integer.parseInt(domainId));
    try {
      String domainServerName = query.executeUniqueWith(con, row -> {
          String serverName = row.getString(DOMAIN_AUTHENTICATION_SERVER_COLUMN_NAME);
          if (!StringUtil.isDefined(serverName)) {
            throw new SQLException("No server found for domain of id " + domainId);
          } else {
            return serverName;
          }
      });
      if (StringUtil.isNotDefined(domainServerName)) {
        throw new SQLException("No such domain with id " + domainId);
      }
      return domainServerName;
    } catch (SQLException e) {
      throw new AuthenticationException(e.getMessage(), e);
    }
  }

  /**
   * Builds a random authentication key. The key is drawn from a cryptographically strong random
   * number generator shared by all the authentications, so that the keys generated at the same
   * time, even for the same user, are distinct and unpredictable.
   * @return the generated authentication key.
   */
  static String generateToken() {
    return String.valueOf(KEY_GENERATOR.nextInt());
  }

  private void storeAuthenticationKey(String login, String domainId, String sKey) {
    Transaction.performInOne(() -> {
      JdbcSqlQuery query = JdbcSqlQuery.insertInto(KEY_STORE_TABLE_NAME)
          .withInsertParam(KEY_STORE_KEY_COLUMN_NAME, Integer.parseInt(sKey))
          .withInsertParam(KEY_STORE_LOGIN_COLUMN_NAME, login)
          .withInsertParam(KEY_STORE_DOMAIN_ID_COLUMN_NAME, Integer.parseInt(domainId));

      try (Connection connection = openConnection()) {
        query.executeWith(connection);
      } catch (SQLException ex) {
        SilverLogger.getLogger(this).error(
            SilverpeasExceptionMessages.failureOnAdding("authentication key for login", login),
            ex);
      }
      return null;
    });
  }

  /**
   * Resets the specified password of the user behind the specified authentication credential with
   * the specified one. The reset operation can only be performed if the password change is allowed
   * by the domain to which the user belongs. It doesn't require the user to be authenticated but,
   * as consequence, requires to be run in a privileged mode (only an administrator or the system
   * itself can do this operation). The privileged mode isn't checked by this method, hence it is
   * the responsibility of the caller to ensure this. The specified credential won't be updated by
   * the password reset.
   * @param credential the authentication credential of the user for which the password has to be
   * reset.
   * @param newPassword the password with which the credential password will be reset.
   * @throws AuthenticationException if an error occurs while resetting the credential password.
   */
  public void resetPassword(AuthenticationCredential credential, String newPassword)
      throws AuthenticationException {
    // Test data coming from calling page
    String login = credential.getLogin();
    String domainId = credential.getDomainId();
    if (domainId == null || newPassword == null) {
      throw new AuthenticationBadCredentialException(
          "The login, the password or the domain isn't set!");
    }

    // Verify that the user can log in
    AuthenticationUserVerifierFactory.getUserCanLoginVerifier(credential).verify();

    Connection connection = null;
    try {
      connection = openConnection();

      // Build a AuthenticationServer instance
      AuthenticationServer authenticationServer = getAuthenticationServer(connection, domainId);

      // Authentication test
      authenticationServer.resetPassword(login, credential.loginIgnoreCase(), newPassword);
    } catch (AuthenticationException ex) {
      SilverLogger.getLogger(this).warn(ex);
      throw ex;
    } finally {
      closeConnection(connection);
    }

    // Treatments on password change
    onPasswordAndEmailChanged(credential, null);
  }

  private void onPasswordAndEmailChanged(AuthenticationCredential credential, final String email)
      throws AuthenticationException {
    UserDetail user = UserDetail.getById(
        adminController.getUserIdByLoginAndDomain(credential.getLogin(), credential.getDomainId()));

    // A password change invalidates previously trusted browsers.
    trustedDeviceService.revokeAll(Integer.parseInt(user.getId()));

    // Notify that the user has changed his password.
    AuthenticationUserVerifierFactory.getUserMustChangePasswordVerifier(user)
        .notifyPasswordChange();

    // Updating some data
    UserFull userFull = adminController.getUserFull(user.getId());

    // Reset the counter of number of successful connections for the given user.
    userFull.setNbSuccessfulLoginAttempts(0);

    // Register the date of credential change
    userFull.setLastLoginCredentialUpdateDate(new Date());

    // Set email
    if (StringUtil.isDefined(email)) {
      userFull.setEmailAddress(email);
    }

    // Persisting user data changes.
    try {
      adminController.updateUserFull(userFull);
    } catch (AdminException e) {
      throw new AuthenticationException("Cannot update user full information", e);
    }
  }

  /**
   * Is the change of a user password is allowed by specified user domain?
   * @param domainId the unique identifier of the user domain.
   * @return true if the password of the users in the specified domain can be changed, false
   * otherwise.
   */
  boolean isPasswordChangeAllowed(String domainId) {
    Connection connection = null;
    try {
      // Open connection
      connection = openConnection();

      // Build a AuthenticationServer instance
      AuthenticationServer authenticationServer = getAuthenticationServer(connection, domainId);

      return authenticationServer.isPasswordChangeAllowed();
    } catch (AuthenticationException ex) {
      SilverLogger.getLogger(this).warn(ex);
    } finally {
      closeConnection(connection);
    }
    return false;
  }

  private AuthenticationServer getAuthenticationServer(Connection con, String domainId)
      throws AuthenticationException {
    // Get authentication server name
    String authenticationServerName = getAuthenticationServerName(con, domainId);

    // Return the AuthenticationServer instance with the specified unique name
    return AuthenticationServer.getAuthenticationServer(authenticationServerName);
  }

  static {
    SettingBundle settings =
        ResourceLocator.getSettingBundle("org.silverpeas.authentication.domains");

    DATA_SOURCE_JNDI_NAME = settings.getString("SQLDomainDataSourceJNDIName");

    DOMAIN_TABLE_NAME = settings.getString("SQLDomainTableName");
    DOMAIN_ID_COLUMN_NAME = settings.getString("SQLDomainIdColumnName");
    DOMAIN_AUTHENTICATION_SERVER_COLUMN_NAME =
        settings.getString("SQLDomainAuthenticationServerColumnName");

    KEY_STORE_TABLE_NAME = settings.getString("SQLKeyStoreTableName");
    KEY_STORE_KEY_COLUMN_NAME = settings.getString("SQLKeyStoreKeyColumnName");
    KEY_STORE_LOGIN_COLUMN_NAME = settings.getString("SQLKeyStoreLoginColumnName");
    KEY_STORE_DOMAIN_ID_COLUMN_NAME = settings.getString("SQLKeyStoreDomainIdColumnName");

    USER_TABLE_NAME = settings.getString("SQLUserTableName");
    USER_ID_COLUMN_NAME = settings.getString("SQLUserIdColumnName");
    USER_LOGIN_COLUMN_NAME = settings.getString("SQLUserLoginColumnName");
    USER_DOMAIN_COLUMN_NAME = settings.getString("SQLUserDomainColumnName");
  }
}
