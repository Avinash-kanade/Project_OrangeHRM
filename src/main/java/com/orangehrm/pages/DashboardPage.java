package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import java.util.regex.Pattern;

/**
 * Page Object for the OrangeHRM Dashboard page.
 */
public class DashboardPage {

    private final Page page;
    private final Locator heading;
    private final Locator userDropdown;
    private final Locator userDropdownName;
    private final Locator userDropdownMenu;
    private final Locator logoutMenuItem;
    private final Locator aboutModal;
    private final Locator aboutModalCloseButton;
    private final Locator helpButton;

    private final Locator sidePanel;
    private final Locator sidebarSearchInput;
    private final Locator sidebarMenuItems;
    private final Locator sidebarToggleButton;

    private final Locator widgetCards;
    private final Locator widgetNames;
    private final Locator quickLaunchButtons;
    private final Locator timeAtWorkPunchButton;

    public DashboardPage(Page page) {
        this.page = page;
        this.heading = page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Dashboard"));
        this.userDropdown = page.locator(".oxd-userdropdown-tab");
        this.userDropdownName = page.locator(".oxd-userdropdown-name");
        this.userDropdownMenu = page.locator(".oxd-dropdown-menu");
        this.logoutMenuItem = page.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName("Logout"));
        this.aboutModal = page.locator(".oxd-dialog-sheet");
        this.aboutModalCloseButton = aboutModal.locator(".oxd-dialog-close-button");
        this.helpButton = page.locator("button[title='Help']");

        this.sidePanel = page.locator(".oxd-sidepanel");
        this.sidebarSearchInput = page.getByPlaceholder("Search");
        this.sidebarMenuItems = page.locator(".oxd-main-menu-item");
        this.sidebarToggleButton = page.locator(".oxd-main-menu-button");

        this.widgetCards = page.locator(".oxd-sheet.orangehrm-dashboard-widget");
        this.widgetNames = page.locator(".orangehrm-dashboard-widget-name");
        this.quickLaunchButtons = page.locator(".orangehrm-quick-launch-card button");
        this.timeAtWorkPunchButton = page.locator(".orangehrm-attendance-card-action");
    }

    public Locator heading() {
        return heading;
    }

    public Locator userDropdownName() {
        return userDropdownName;
    }

    public Locator userDropdownMenu() {
        return userDropdownMenu;
    }

    public Locator userDropdownMenuItem(String name) {
        return page.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    public DashboardPage openUserDropdown() {
        userDropdown.click();
        return this;
    }

    public DashboardPage openAboutModal() {
        if (!userDropdownMenu.isVisible()) {
            openUserDropdown();
        }
        userDropdownMenuItem("About").click();
        return this;
    }

    public Locator aboutModal() {
        return aboutModal;
    }

    public DashboardPage closeAboutModal() {
        aboutModalCloseButton.click();
        return this;
    }

    public Locator helpButton() {
        return helpButton;
    }

    public Page openHelpPage() {
        return page.waitForPopup(helpButton::click);
    }

    public Locator sidePanel() {
        return sidePanel;
    }

    public Locator sidebarMenuItems() {
        return sidebarMenuItems;
    }

    private static Pattern exactText(String text) {
        String escaped = text.replaceAll("([.*+?^${}()|\\[\\]\\\\])", "\\\\$1");
        return Pattern.compile("^\\s*" + escaped + "\\s*$");
    }

    public Locator sidebarMenuItem(String name) {
        return sidebarMenuItems.filter(new Locator.FilterOptions()
                .setHas(page.locator(".oxd-main-menu-item--name",
                        new Page.LocatorOptions().setHasText(exactText(name)))));
    }

    public DashboardPage searchSidebarMenu(String query) {
        sidebarSearchInput.fill(query);
        return this;
    }

    public DashboardPage clearSidebarSearch() {
        sidebarSearchInput.clear();
        return this;
    }

    public DashboardPage toggleSidebar() {
        sidebarToggleButton.click();
        return this;
    }

    public void navigateToSidebarModule(String moduleName) {
        sidebarMenuItem(moduleName).click();
    }

    public Locator widgetCards() {
        return widgetCards;
    }

    public Locator widgetNames() {
        return widgetNames;
    }

    public Locator widgetByName(String title) {
        return widgetCards.filter(new Locator.FilterOptions()
                .setHas(page.locator(".orangehrm-dashboard-widget-name",
                        new Page.LocatorOptions().setHasText(exactText(title)))));
    }

    public Locator widgetCanvas(String title) {
        return widgetByName(title).locator("canvas");
    }

    public Locator widgetChartLegendItems(String title) {
        return widgetByName(title).locator(".oxd-chart-legend li");
    }

    public Locator myActionItems() {
        return widgetByName("My Actions").locator(".orangehrm-todo-list-item");
    }

    public Locator buzzPostCards() {
        return widgetByName("Buzz Latest Posts").locator(".orangehrm-buzz-widget-card");
    }

    public Locator leaveTodayCards() {
        return widgetByName("Employees on Leave Today").locator(".orangehrm-leave-card");
    }

    public Locator leaveTodayConfigIcon() {
        return widgetByName("Employees on Leave Today").locator("i.bi-gear-fill");
    }

    public Locator quickLaunchButtons() {
        return quickLaunchButtons;
    }

    public Locator quickLaunchButton(String title) {
        return page.locator(".orangehrm-quick-launch-card button[title='" + title + "']");
    }

    public void clickQuickLaunch(String title) {
        quickLaunchButton(title).click();
    }

    public Locator timeAtWorkPunchButton() {
        return timeAtWorkPunchButton;
    }

    public void clickTimeAtWorkPunchButton() {
        timeAtWorkPunchButton.click();
    }

    public LoginPage logout() {
        userDropdown.click();
        logoutMenuItem.click();
        return new LoginPage(page);
    }
}
