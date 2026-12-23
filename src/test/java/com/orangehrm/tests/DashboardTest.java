package com.orangehrm.tests;

import com.aventstack.extentreports.Status;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.assertions.PageAssertions;
import com.orangehrm.base.BaseTest;
import com.orangehrm.config.ConfigReader;
import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.utils.ExtentReportManager;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Automated tests for the OrangeHRM Dashboard page (widgets, quick launch, sidebar, user menu).
 */
public class DashboardTest extends BaseTest {

    private static final List<String> EXPECTED_WIDGETS = List.of(
            "Time at Work",
            "My Actions",
            "Quick Launch",
            "Buzz Latest Posts",
            "Employees on Leave Today",
            "Employee Distribution by Sub Unit",
            "Employee Distribution by Location"
    );

    private static final List<String> EXPECTED_QUICK_LAUNCH_ACTIONS = List.of(
            "Assign Leave",
            "Leave List",
            "Timesheets",
            "Apply Leave",
            "My Leave",
            "My Timesheet"
    );

    private static final List<String> EXPECTED_USER_MENU_ITEMS = List.of(
            "About",
            "Support",
            "Change Password",
            "Logout"
    );

    private DashboardPage dashboardPage;

    private double timeoutMs() {
        return ConfigReader.getDouble("timeout.ms", 30000);
    }

    private void assertUrlMatches(String regex) {
        assertThat(getPage()).hasURL(
                Pattern.compile(regex),
                new PageAssertions.HasURLOptions().setTimeout(timeoutMs())
        );
    }

    private void assertDashboardReady() {
        assertUrlMatches(".*/dashboard/index");
        assertThat(dashboardPage.heading())
                .isVisible(new LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs()));
    }

    private void logStep(String message) {
        if (ExtentReportManager.getTest() != null) {
            ExtentReportManager.getTest().log(Status.INFO, message);
        }
    }

    @BeforeMethod(alwaysRun = true)
    public void loginToDashboard() {
        LoginPage loginPage = new LoginPage(getPage());
        dashboardPage = loginPage.login(
                ConfigReader.get("default.username"),
                ConfigReader.get("default.password")
        );
        assertDashboardReady();
    }

    @Test(description = "Verify all core Dashboard widgets are visible")
    public void coreWidgetsShouldBeVisible() {
        logStep("Checking visibility of all " + EXPECTED_WIDGETS.size() + " core Dashboard widgets");
        LocatorAssertions.IsVisibleOptions waitOptions = new LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs());
        for (String widgetTitle : EXPECTED_WIDGETS) {
            assertThat(dashboardPage.widgetByName(widgetTitle)).isVisible(waitOptions);
        }
        logStep("All core Dashboard widgets are visible");
    }

    @Test(description = "Verify Quick Launch actions are displayed on the Dashboard")
    public void quickLaunchActionsShouldBeVisible() {
        logStep("Verifying Quick Launch buttons count and visibility");
        assertThat(dashboardPage.quickLaunchButtons()).hasCount(EXPECTED_QUICK_LAUNCH_ACTIONS.size());
        for (String action : EXPECTED_QUICK_LAUNCH_ACTIONS) {
            assertThat(dashboardPage.quickLaunchButton(action)).isVisible();
        }
        logStep("Verified all Quick Launch action buttons are visible");
    }

    @Test(description = "Verify Quick Launch actions navigate to their corresponding pages")
    public void quickLaunchShouldNavigateToTargetPages() {
        Map<String, String> quickLaunchRoutes = new LinkedHashMap<>();
        quickLaunchRoutes.put("Assign Leave", ".*/leave/assignLeave");
        quickLaunchRoutes.put("Leave List", ".*/leave/viewLeaveList");
        quickLaunchRoutes.put("Apply Leave", ".*/leave/applyLeave");
        quickLaunchRoutes.put("My Timesheet", ".*/time/viewMyTimesheet");

        for (Map.Entry<String, String> entry : quickLaunchRoutes.entrySet()) {
            String action = entry.getKey();
            String urlPattern = entry.getValue();

            logStep("Clicking Quick Launch action: " + action);
            dashboardPage.clickQuickLaunch(action);
            assertUrlMatches(urlPattern);

            logStep("Returning to Dashboard via sidebar");
            dashboardPage.navigateToSidebarModule("Dashboard");
            assertDashboardReady();
        }
    }

    @Test(description = "Verify sidebar search filters menu items and restores them when cleared")
    public void sidebarSearchShouldFilterAndRestoreMenuItems() {
        int initialCount = dashboardPage.sidebarMenuItems().count();
        logStep("Initial sidebar menu item count: " + initialCount);
        assertThat(dashboardPage.sidebarMenuItem("Dashboard")).isVisible();
        assertThat(dashboardPage.sidebarMenuItem("PIM")).isVisible();

        logStep("Filtering sidebar with 'PIM'");
        dashboardPage.searchSidebarMenu("PIM");
        assertThat(dashboardPage.sidebarMenuItems()).hasCount(1);
        assertThat(dashboardPage.sidebarMenuItem("PIM")).isVisible();

        logStep("Filtering sidebar with non-existent query");
        dashboardPage.searchSidebarMenu("NonExistentModuleXYZ");
        assertThat(dashboardPage.sidebarMenuItems()).hasCount(0);

        logStep("Clearing sidebar search and verifying menu items are restored");
        dashboardPage.clearSidebarSearch();
        assertThat(dashboardPage.sidebarMenuItems()).hasCount(initialCount);
    }

    @Test(description = "Verify sidebar toggle collapses and expands the navigation panel")
    public void sidebarToggleShouldCollapseAndExpand() {
        logStep("Verifying sidebar starts expanded");
        assertThat(dashboardPage.sidePanel()).not().hasClass(Pattern.compile(".*\\btoggled\\b.*"));

        logStep("Collapsing sidebar");
        dashboardPage.toggleSidebar();
        assertThat(dashboardPage.sidePanel()).hasClass(Pattern.compile(".*\\btoggled\\b.*"));

        logStep("Expanding sidebar");
        dashboardPage.toggleSidebar();
        assertThat(dashboardPage.sidePanel()).not().hasClass(Pattern.compile(".*\\btoggled\\b.*"));
    }

    @Test(description = "Verify sidebar navigation opens PIM and returns to Dashboard")
    public void sidebarNavigationShouldWork() {
        logStep("Navigating to PIM module via sidebar");
        dashboardPage.navigateToSidebarModule("PIM");
        assertUrlMatches(".*/pim/viewEmployeeList");

        logStep("Navigating back to Dashboard via sidebar");
        dashboardPage.navigateToSidebarModule("Dashboard");
        assertDashboardReady();
    }

    @Test(description = "Verify user dropdown menu options and About modal on Dashboard")
    public void userDropdownAndAboutModalShouldWork() {
        logStep("Checking logged-in user name is displayed");
        assertThat(dashboardPage.userDropdownName()).isVisible();
        assertThat(dashboardPage.userDropdownName()).not().isEmpty();

        logStep("Opening user dropdown menu");
        dashboardPage.openUserDropdown();
        assertThat(dashboardPage.userDropdownMenu()).isVisible();
        for (String item : EXPECTED_USER_MENU_ITEMS) {
            assertThat(dashboardPage.userDropdownMenuItem(item)).isVisible();
        }

        logStep("Opening and verifying About modal");
        dashboardPage.openAboutModal();
        assertThat(dashboardPage.aboutModal()).isVisible();
        assertThat(dashboardPage.aboutModal()).containsText("OrangeHRM");

        logStep("Closing About modal");
        dashboardPage.closeAboutModal();
        assertThat(dashboardPage.aboutModal()).isHidden();
    }

    @Test(description = "Verify Time at Work stopwatch button opens attendance page")
    public void timeAtWorkPunchButtonShouldOpenAttendancePage() {
        logStep("Clicking Time at Work attendance action button");
        dashboardPage.clickTimeAtWorkPunchButton();
        assertUrlMatches(".*/attendance/punch(In|Out)");
        logStep("Verified navigation to attendance punch page");
    }

    @Test(description = "Verify Topbar Help (?) button is visible and opens the Help page")
    public void topbarHelpButtonShouldOpenHelpPage() {
        logStep("Verifying Topbar Help (?) button is visible and enabled");
        assertThat(dashboardPage.helpButton()).isVisible();
        assertThat(dashboardPage.helpButton()).isEnabled();

        logStep("Clicking Topbar Help (?) button and waiting for popup tab");
        Page helpPage = dashboardPage.openHelpPage();
        try {
            assertThat(helpPage).hasURL(
                    Pattern.compile(".*orangehrm\\.com.*"),
                    new PageAssertions.HasURLOptions().setTimeout(timeoutMs())
            );
            logStep("Verified Help page opened in new tab: " + helpPage.url());
        } finally {
            helpPage.close();
        }
    }
}
