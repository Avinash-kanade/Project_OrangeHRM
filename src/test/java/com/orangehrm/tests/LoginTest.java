package com.orangehrm.tests;

import com.aventstack.extentreports.Status;
import com.orangehrm.base.BaseTest;
import com.orangehrm.config.ConfigReader;
import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.utils.ExtentReportManager;
import org.testng.annotations.Test;

import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;


//Smoke tests for OrangeHRM authentication (login, validation, logout).

public class LoginTest extends BaseTest {

    private void logStep(String message) {
        if (ExtentReportManager.getTest() != null) {
            ExtentReportManager.getTest().log(Status.INFO, message);
        }
    }

    @Test(description = "TC01: Verify user can log in with valid credentials and reach Dashboard")
    public void validLoginShouldNavigateToDashboard() {
        LoginPage loginPage = new LoginPage(getPage());
        String username = ConfigReader.get("default.username");
        String password = ConfigReader.get("default.password");

        logStep("Logging in with valid username: " + username);
        DashboardPage dashboardPage = loginPage.login(username, password);

        assertThat(getPage()).hasURL(Pattern.compile(".*/dashboard/index"));
        assertThat(dashboardPage.heading()).isVisible();
        logStep("Dashboard heading is visible and URL matches /dashboard/index");
    }

    @Test(description = "TC03: Verify invalid credentials display an error alert")
    public void invalidLoginShouldShowErrorMessage() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Attempting login with invalid password");
        loginPage.loginExpectingFailure(ConfigReader.get("default.username"), "wrongPassword123");

        assertThat(loginPage.errorAlert()).hasText("Invalid credentials");
        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/login"));
        logStep("Verified 'Invalid credentials' alert is displayed");
    }

    @Test(description = "TC04: Verify empty login form displays Required validation errors")
    public void emptyLoginShouldShowRequiredValidation() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Clicking Login button with empty username and password");
        loginPage.clickLogin();

        assertThat(loginPage.requiredFieldErrors()).hasCount(2);
        assertThat(loginPage.requiredFieldErrors().nth(0)).hasText("Required");
        assertThat(loginPage.requiredFieldErrors().nth(1)).hasText("Required");
        logStep("Verified 'Required' validation shown for both fields");
    }

    @Test(description = "TC13: Verify logged-in user can log out and return to Login page")
    public void logoutShouldReturnToLoginPage() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Logging in with valid credentials");
        DashboardPage dashboardPage = loginPage.login(
                ConfigReader.get("default.username"),
                ConfigReader.get("default.password")
        );
        assertThat(dashboardPage.heading()).isVisible();

        logStep("Logging out via user dropdown menu");
        LoginPage returnedLoginPage = dashboardPage.logout();

        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/login"));
        assertThat(returnedLoginPage.loginButton()).isVisible();
        logStep("Verified user returned to Login page");
    }

    @Test(description = "TC02: Verify incorrect username displays an error alert")
    public void incorrectUsernameShouldShowErrorMessage() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Attempting login with invalid username");
        loginPage.loginExpectingFailure("wrongUsername123", ConfigReader.get("default.password"));

        assertThat(loginPage.errorAlert()).hasText("Invalid credentials");
        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/login"));
        logStep("Verified 'Invalid credentials' alert is displayed for invalid username");
    }

    @Test(description = "TC05: Verify leaving username empty displays Required validation")
    public void emptyUsernameShouldShowRequiredValidation() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Submitting login form with empty username");
        loginPage.enterPassword(ConfigReader.get("default.password")).clickLogin();

        assertThat(loginPage.requiredFieldErrors()).hasCount(1);
        assertThat(loginPage.fieldErrorFor("Username")).hasText("Required");
        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/login"));
        logStep("Verified 'Required' validation shown for empty username");
    }

    @Test(description = "TC06: Verify leaving password empty displays Required validation")
    public void emptyPasswordShouldShowRequiredValidation() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Submitting login form with empty password");
        loginPage.enterUsername(ConfigReader.get("default.username")).clickLogin();

        assertThat(loginPage.requiredFieldErrors()).hasCount(1);
        assertThat(loginPage.fieldErrorFor("Password")).hasText("Required");
        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/login"));
        logStep("Verified 'Required' validation shown for empty password");
    }

    @Test(description = "TC07: Verify password field masks input characters")
    public void passwordFieldShouldBeMasked() {
        LoginPage loginPage = new LoginPage(getPage());

        loginPage.enterPassword("SampleSecret123");
        assertThat(loginPage.passwordInput()).hasAttribute("type", "password");
        logStep("Verified password input uses type='password'");
    }

    @Test(description = "TC09: Verify Forgot Password link opens recovery page")
    public void forgotPasswordShouldOpenRecoveryPage() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Clicking Forgot Password link");
        loginPage.clickForgotPassword();

        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/requestPasswordResetCode"));
        assertThat(loginPage.resetPasswordHeading()).isVisible();
        logStep("Verified password recovery page opened");
    }

    @Test(description = "TC11: Verify pressing Enter in password field submits login form")
    public void enterKeyInPasswordFieldShouldSubmitLogin() {
        LoginPage loginPage = new LoginPage(getPage());
        String username = ConfigReader.get("default.username");
        String password = ConfigReader.get("default.password");

        logStep("Filling credentials and pressing Enter in password field");
        DashboardPage dashboardPage = loginPage
                .enterUsername(username)
                .enterPassword(password)
                .submitPasswordWithEnter();

        assertThat(getPage()).hasURL(Pattern.compile(".*/dashboard/index"));
        assertThat(dashboardPage.heading()).isVisible();
        logStep("Verified pressing Enter submitted form and opened Dashboard");
    }

    @Test(description = "TC12: Verify Tab key moves focus through login form in logical order")
    public void tabNavigationShouldFollowLogicalOrder() {
        LoginPage loginPage = new LoginPage(getPage());

        loginPage.usernameInput().click();
        assertThat(loginPage.usernameInput()).isFocused();

        getPage().keyboard().press("Tab");
        assertThat(loginPage.passwordInput()).isFocused();

        getPage().keyboard().press("Tab");
        assertThat(loginPage.loginButton()).isFocused();
        logStep("Verified Tab order: Username -> Password -> Login button");
    }
}
