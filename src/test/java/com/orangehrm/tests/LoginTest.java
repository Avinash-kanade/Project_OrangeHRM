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

/**
 * Smoke tests for OrangeHRM authentication (login, validation, logout).
 */
public class LoginTest extends BaseTest {

    private void logStep(String message) {
        if (ExtentReportManager.getTest() != null) {
            ExtentReportManager.getTest().log(Status.INFO, message);
        }
    }

    @Test(description = "Verify user can log in with valid credentials and reach Dashboard")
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

    @Test(description = "Verify invalid credentials display an error alert")
    public void invalidLoginShouldShowErrorMessage() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Attempting login with invalid password");
        loginPage.loginExpectingFailure(ConfigReader.get("default.username"), "wrongPassword123");

        assertThat(loginPage.errorAlert()).hasText("Invalid credentials");
        assertThat(getPage()).hasURL(Pattern.compile(".*/auth/login"));
        logStep("Verified 'Invalid credentials' alert is displayed");
    }

    @Test(description = "Verify empty login form displays Required validation errors")
    public void emptyLoginShouldShowRequiredValidation() {
        LoginPage loginPage = new LoginPage(getPage());

        logStep("Clicking Login button with empty username and password");
        loginPage.clickLogin();

        assertThat(loginPage.requiredFieldErrors()).hasCount(2);
        assertThat(loginPage.requiredFieldErrors().nth(0)).hasText("Required");
        assertThat(loginPage.requiredFieldErrors().nth(1)).hasText("Required");
        logStep("Verified 'Required' validation shown for both fields");
    }

    @Test(description = "Verify logged-in user can log out and return to Login page")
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
}
