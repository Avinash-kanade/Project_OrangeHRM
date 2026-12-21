package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Page Object for the OrangeHRM Dashboard page.
 */
public class DashboardPage {

    private final Page page;
    private final Locator heading;
    private final Locator userDropdown;
    private final Locator logoutMenuItem;

    public DashboardPage(Page page) {
        this.page = page;
        this.heading = page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Dashboard"));
        this.userDropdown = page.locator(".oxd-userdropdown-tab");
        this.logoutMenuItem = page.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName("Logout"));
    }

    public Locator heading() {
        return heading;
    }

    public LoginPage logout() {
        userDropdown.click();
        logoutMenuItem.click();
        return new LoginPage(page);
    }
}
