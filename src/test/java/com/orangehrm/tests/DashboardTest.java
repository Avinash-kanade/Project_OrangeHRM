package com.orangehrm.tests;

import com.aventstack.extentreports.Status;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.assertions.PageAssertions;
import com.microsoft.playwright.options.WaitUntilState;
import com.orangehrm.base.BaseTest;
import com.orangehrm.config.ConfigReader;
import com.orangehrm.pages.AdminPage;
import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.utils.ExtentReportManager;
import org.testng.Assert;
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

    private static final List<String> ESS_EXPECTED_WIDGETS = List.of(
            "Time at Work",
            "My Actions",
            "Quick Launch",
            "Buzz Latest Posts",
            "Employees on Leave Today"
    );

    private static final List<String> ADMIN_ONLY_WIDGETS = List.of(
            "Employee Distribution by Sub Unit",
            "Employee Distribution by Location"
    );

    private static final List<String> ESS_QUICK_LAUNCH_ACTIONS = List.of(
            "Apply Leave",
            "My Leave",
            "My Timesheet"
    );

    private static final List<String> ADMIN_ONLY_QUICK_LAUNCH_ACTIONS = List.of(
            "Assign Leave",
            "Leave List",
            "Timesheets"
    );

    private static final String TEMP_ESS_PASSWORD = "TestPass@123";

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

    private LocatorAssertions.IsVisibleOptions visibleWait() {
        return new LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs());
    }

    private void deleteTempUserSafely(AdminPage adminPage, String username) {
        if (username == null || username.isEmpty()) {
            return;
        }
        try {
            adminPage.dismissToasts();
            adminPage.navigateDirectly();
            adminPage.searchByUsername(username);
            Locator row = adminPage.getUserRowByUsername(username);
            if (row.count() > 0 && row.first().isVisible()) {
                adminPage.deleteUserByUsername(username);
                adminPage.getToastMessage("Successfully Deleted")
                        .waitFor(new Locator.WaitForOptions().setTimeout(10000));
            }
        } catch (Exception ignored) {
            // Cleanup should never mask the original test failure.
        }
    }

    private void assertDistributionWidgetChartAndLegend(String widgetTitle) {
        Locator widget = dashboardPage.widgetByName(widgetTitle);
        assertThat(widget).isVisible(visibleWait());

        Locator canvas = dashboardPage.widgetCanvas(widgetTitle);
        Locator legendItems = dashboardPage.widgetChartLegendItems(widgetTitle);
        Locator emptyState = widget.getByText(Pattern.compile("No Data|No Records", Pattern.CASE_INSENSITIVE));
        canvas.or(emptyState).first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs()));
        if (canvas.count() > 0 && canvas.first().isVisible()) {
            Assert.assertNotNull(canvas.first().boundingBox(), widgetTitle + " canvas should have rendered bounds");
            Assert.assertTrue(canvas.first().boundingBox().width > 0 && canvas.first().boundingBox().height > 0,
                    widgetTitle + " canvas dimensions should be positive");
            assertThat(legendItems.first()).isVisible(visibleWait());
            Assert.assertTrue(legendItems.count() > 0, widgetTitle + " should display legend items");
            for (int i = 0; i < legendItems.count(); i++) {
                String label = legendItems.nth(i).innerText().trim();
                Assert.assertFalse(label.isEmpty(), widgetTitle + " legend item " + i + " should have a label");
            }
            logStep(widgetTitle + " rendered canvas chart with " + legendItems.count() + " legend items");
        } else {
            assertThat(widget).containsText(Pattern.compile("No Data|No Records", Pattern.CASE_INSENSITIVE));
            logStep(widgetTitle + " displayed empty state");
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

    @Test(description = "TC-DSH-002: Verify all core Dashboard widgets are visible")
    public void coreWidgetsShouldBeVisible() {
        logStep("Checking visibility of all " + EXPECTED_WIDGETS.size() + " core Dashboard widgets");
        LocatorAssertions.IsVisibleOptions waitOptions = new LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs());
        for (String widgetTitle : EXPECTED_WIDGETS) {
            assertThat(dashboardPage.widgetByName(widgetTitle)).isVisible(waitOptions);
        }
        logStep("All core Dashboard widgets are visible");
    }

    @Test(description = "TC-DSH-007: Verify Quick Launch actions are displayed on the Dashboard")
    public void quickLaunchActionsShouldBeVisible() {
        logStep("Verifying Quick Launch buttons count and visibility");
        assertThat(dashboardPage.quickLaunchButtons()).hasCount(EXPECTED_QUICK_LAUNCH_ACTIONS.size());
        for (String action : EXPECTED_QUICK_LAUNCH_ACTIONS) {
            assertThat(dashboardPage.quickLaunchButton(action)).isVisible();
        }
        logStep("Verified all Quick Launch action buttons are visible");
    }

    @Test(description = "TC-DSH-008 / TC-DSH-009: Verify all 6 Quick Launch actions navigate to their corresponding pages")
    public void quickLaunchShouldNavigateToTargetPages() {
        Map<String, String> quickLaunchRoutes = new LinkedHashMap<>();
        quickLaunchRoutes.put("Assign Leave", ".*/leave/assignLeave");
        quickLaunchRoutes.put("Leave List", ".*/leave/viewLeaveList");
        quickLaunchRoutes.put("Timesheets", ".*/time/viewEmployeeTimesheet");
        quickLaunchRoutes.put("Apply Leave", ".*/leave/applyLeave");
        quickLaunchRoutes.put("My Leave", ".*/leave/viewMyLeaveList");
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

    @Test(description = "TC-DSH-023: Verify sidebar search filters menu items and restores them when cleared")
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

    @Test(description = "TC-DSH-022: Verify sidebar toggle collapses and expands the navigation panel")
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

    @Test(description = "TC-DSH-001: Verify sidebar navigation opens PIM and returns to Dashboard")
    public void sidebarNavigationShouldWork() {
        logStep("Navigating to PIM module via sidebar");
        dashboardPage.navigateToSidebarModule("PIM");
        assertUrlMatches(".*/pim/viewEmployeeList");

        logStep("Navigating back to Dashboard via sidebar");
        dashboardPage.navigateToSidebarModule("Dashboard");
        assertDashboardReady();
    }

    @Test(description = "TC-DSH-024 / TC-DSH-025: Verify user dropdown menu options and About modal on Dashboard")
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
        assertThat(dashboardPage.aboutModal()).containsText(Pattern.compile("OrangeHRM OS\\s+\\d+\\.\\d+"));
        assertThat(dashboardPage.aboutModal()).containsText(Pattern.compile("Active Employees:\\s*\\d+"));

        logStep("Closing About modal");
        dashboardPage.closeAboutModal();
        assertThat(dashboardPage.aboutModal()).isHidden();
    }

    @Test(description = "TC-DSH-004: Verify Time at Work stopwatch button opens attendance page")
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

    @Test(description = "TC-DSH-004: Verify Time at Work widget displays time metrics, chart canvas, and stopwatch button")
    public void timeAtWorkWidgetShouldDisplayDetails() {
        Locator widget = dashboardPage.widgetByName("Time at Work");
        assertThat(widget).isVisible(visibleWait());
        assertThat(widget).containsText(Pattern.compile("Today|This Week"));
        assertThat(widget).containsText(Pattern.compile("\\d+h\\s+\\d+m"));
        assertThat(dashboardPage.timeAtWorkPunchButton()).isVisible(visibleWait());
        assertThat(dashboardPage.widgetCanvas("Time at Work")).isVisible(visibleWait());
        logStep("Verified Time at Work metrics, stopwatch button, and chart canvas");
    }

    @Test(description = "TC-DSH-005: Verify My Actions widget displays pending task items or empty state")
    public void myActionsWidgetShouldDisplayTasksOrEmptyState() {
        Locator widget = dashboardPage.widgetByName("My Actions");
        assertThat(widget).isVisible(visibleWait());
        Locator items = dashboardPage.myActionItems();
        Locator emptyState = widget.getByText("No Pending Actions to Perform");
        items.or(emptyState).first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs()));
        if (items.count() > 0) {
            for (int i = 0; i < items.count(); i++) {
                String text = items.nth(i).innerText().trim();
                Assert.assertTrue(text.matches(".*\\(\\d+\\).*"),
                        "Expected pending action item with numeric count, got: " + text);
            }
            logStep("Verified My Actions displays " + items.count() + " pending task item(s)");
        } else {
            assertThat(widget).containsText("No Pending Actions to Perform");
            logStep("Verified My Actions displays empty state");
        }
    }

    @Test(description = "TC-DSH-013: Verify Buzz Latest Posts widget displays post cards or empty state")
    public void buzzLatestPostsWidgetShouldDisplayPostsOrEmptyState() {
        Locator widget = dashboardPage.widgetByName("Buzz Latest Posts");
        assertThat(widget).isVisible(visibleWait());
        Locator posts = dashboardPage.buzzPostCards();
        Locator emptyState = widget.getByText(Pattern.compile("No Posts|No Records", Pattern.CASE_INSENSITIVE));
        posts.or(emptyState).first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs()));
        if (posts.count() > 0) {
            assertThat(posts.first()).isVisible(visibleWait());
            Assert.assertFalse(posts.first().innerText().trim().isEmpty(),
                    "First Buzz post card should contain content");
            logStep("Verified Buzz Latest Posts displays " + posts.count() + " post card(s)");
        } else {
            assertThat(widget).containsText(Pattern.compile("No Posts|No Records", Pattern.CASE_INSENSITIVE));
            logStep("Verified Buzz Latest Posts displays empty state");
        }
    }

    @Test(description = "TC-DSH-014: Verify Employees on Leave Today widget displays Admin config icon and data or empty state")
    public void employeesOnLeaveTodayWidgetShouldRenderForAdmin() {
        Locator widget = dashboardPage.widgetByName("Employees on Leave Today");
        assertThat(widget).isVisible(visibleWait());
        assertThat(dashboardPage.leaveTodayConfigIcon()).isVisible(visibleWait());
        Locator leaveCards = dashboardPage.leaveTodayCards();
        Locator emptyState = widget.getByText("No Employees are on Leave Today");
        leaveCards.or(emptyState).first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs()));
        if (leaveCards.count() > 0) {
            assertThat(leaveCards.first()).isVisible(visibleWait());
            Assert.assertFalse(leaveCards.first().innerText().trim().isEmpty(),
                    "Leave card should display employee details");
            logStep("Verified Employees on Leave Today displays " + leaveCards.count() + " card(s)");
        } else {
            assertThat(widget).containsText("No Employees are on Leave Today");
            logStep("Verified Employees on Leave Today displays empty state");
        }
    }

    @Test(description = "TC-DSH-015: Verify Employee Distribution by Sub Unit chart canvas and legend render")
    public void subUnitDistributionWidgetShouldRenderChartAndLegend() {
        assertDistributionWidgetChartAndLegend("Employee Distribution by Sub Unit");
    }

    @Test(description = "TC-DSH-016: Verify Employee Distribution by Location chart canvas and legend render")
    public void locationDistributionWidgetShouldRenderChartAndLegend() {
        assertDistributionWidgetChartAndLegend("Employee Distribution by Location");
    }

    @Test(description = "TC-DSH-002 / TC-DSH-007: Verify ESS user sees role-appropriate Dashboard widgets and Quick Launch shortcuts")
    public void essUserDashboardShouldShowRoleAppropriateWidgetsAndShortcuts() {
        String essUsername = "auto_dash_ess_" + (System.currentTimeMillis() % 1_000_000L);
        AdminPage adminPage = new AdminPage(getPage());
        BrowserContext essContext = null;
        try {
            adminPage.navigateDirectly();
            adminPage.addSystemUser("ESS", "a", "Enabled", essUsername, TEMP_ESS_PASSWORD, TEMP_ESS_PASSWORD);
            assertThat(adminPage.getToastMessage("Successfully Saved")).isVisible(visibleWait());

            essContext = getPage().context().browser().newContext();
            Page essPage = essContext.newPage();
            essPage.setDefaultTimeout(timeoutMs());
            essPage.navigate(ConfigReader.get("base.url"),
                    new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            essPage.getByPlaceholder("Username").waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs()));

            DashboardPage essDashboard = new LoginPage(essPage).login(essUsername, TEMP_ESS_PASSWORD);
            assertThat(essPage).hasURL(Pattern.compile(".*/dashboard/index"),
                    new PageAssertions.HasURLOptions().setTimeout(timeoutMs()));
            assertThat(essDashboard.heading()).isVisible(visibleWait());

            for (String widgetTitle : ESS_EXPECTED_WIDGETS) {
                assertThat(essDashboard.widgetByName(widgetTitle)).isVisible(visibleWait());
            }
            for (String adminWidget : ADMIN_ONLY_WIDGETS) {
                assertThat(essDashboard.widgetByName(adminWidget)).hasCount(0);
            }
            assertThat(essDashboard.leaveTodayConfigIcon()).hasCount(0);

            assertThat(essDashboard.quickLaunchButtons()).hasCount(ESS_QUICK_LAUNCH_ACTIONS.size());
            for (String action : ESS_QUICK_LAUNCH_ACTIONS) {
                assertThat(essDashboard.quickLaunchButton(action)).isVisible(visibleWait());
            }
            for (String adminAction : ADMIN_ONLY_QUICK_LAUNCH_ACTIONS) {
                assertThat(essDashboard.quickLaunchButton(adminAction)).hasCount(0);
            }
            logStep("Verified ESS Dashboard widgets, hidden Admin widgets, and 3 permitted Quick Launch shortcuts");
        } finally {
            if (essContext != null) {
                essContext.close();
            }
            deleteTempUserSafely(adminPage, essUsername);
        }
    }
}
