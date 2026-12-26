package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Page Object for the OrangeHRM Login page.
 */
public class LoginPage {

    private final Page page;
    private final Locator usernameInput;
    private final Locator passwordInput;
    private final Locator loginButton;
    private final Locator forgotPasswordLink;
    private final Locator errorAlert;
    private final Locator requiredFieldErrors;

    public LoginPage(Page page) {
        this.page = page;
        this.usernameInput = page.getByPlaceholder("Username");
        this.passwordInput = page.getByPlaceholder("Password");
        this.loginButton = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login"));
        this.forgotPasswordLink = page.locator(".orangehrm-login-forgot-header");
        this.errorAlert = page.locator(".oxd-alert-content-text");
        this.requiredFieldErrors = page.locator(".oxd-input-field-error-message");
    }

    public LoginPage enterUsername(String username) {
        usernameInput.fill(username);
        return this;
    }

    public LoginPage enterPassword(String password) {
        passwordInput.fill(password);
        return this;
    }

    public void clickLogin() {
        loginButton.click();
    }

    public DashboardPage submitPasswordWithEnter() {
        passwordInput.press("Enter");
        return new DashboardPage(page);
    }

    public void clickForgotPassword() {
        forgotPasswordLink.click();
    }

    public DashboardPage login(String username, String password) {
        enterUsername(username);
        enterPassword(password);
        clickLogin();
        return new DashboardPage(page);
    }

    public LoginPage loginExpectingFailure(String username, String password) {
        enterUsername(username);
        enterPassword(password);
        clickLogin();
        return this;
    }

    public Locator usernameInput() {
        return usernameInput;
    }

    public Locator passwordInput() {
        return passwordInput;
    }

    public Locator loginButton() {
        return loginButton;
    }

    public Locator forgotPasswordLink() {
        return forgotPasswordLink;
    }

    public Locator resetPasswordHeading() {
        return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Reset Password"));
    }

    public Locator fieldErrorFor(String fieldPlaceholder) {
        return page.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHas(page.getByPlaceholder(fieldPlaceholder)))
                .locator(".oxd-input-field-error-message");
    }

    public Locator errorAlert() {
        return errorAlert;
    }

    public Locator requiredFieldErrors() {
        return requiredFieldErrors;
    }
}
