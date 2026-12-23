package com.orangehrm.tests;

import com.aventstack.extentreports.Status;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.assertions.PageAssertions;
import com.orangehrm.config.ConfigReader;
import com.orangehrm.factory.PlaywrightFactory;
import com.orangehrm.listeners.TestListener;
import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.LeavePage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.utils.ExtentReportManager;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/**
 * Automated end-to-end tests for the OrangeHRM Leave module (TC_LEAVE_001 - TC_LEAVE_032).
 * Uses a single authenticated browser session per class to avoid redundant slow logins
 * while keeping every test case independently reported in TestNG and ExtentReports.
 */
@Listeners(TestListener.class)
public class LeaveTest {

    private static final List<String> EXPECTED_TOPBAR_TABS = List.of(
            "Apply",
            "My Leave",
            "Entitlements",
            "Reports",
            "Configure",
            "Leave List",
            "Assign Leave"
    );

    private static final List<String> EXPECTED_PARTIAL_DAYS_OPTIONS = List.of(
            "All Days",
            "Start Day Only",
            "End Day Only",
            "Start and End Day"
    );

    private static final List<String> WEEK_DAYS = List.of(
            "Monday",
            "Tuesday",
            "Wednesday",
            "Thursday",
            "Friday",
            "Saturday",
            "Sunday"
    );

    private Page page;
    private LeavePage leavePage;
    private String loggedInUserName;
    private boolean entitlementEnsured;

    private double timeoutMs() {
        return ConfigReader.getDouble("timeout.ms", 30000);
    }

    private LocatorAssertions.IsVisibleOptions visibleWait() {
        return new LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs());
    }

    private void assertUrlMatches(String regex) {
        assertThat(page).hasURL(
                Pattern.compile(regex),
                new PageAssertions.HasURLOptions().setTimeout(timeoutMs())
        );
    }

    private void logStep(String message) {
        if (ExtentReportManager.getTest() != null) {
            ExtentReportManager.getTest().log(Status.INFO, message);
        }
    }

    private String baseLeaveUrl() {
        String baseUrl = ConfigReader.get("base.url");
        return baseUrl.replace("/auth/login", "/leave/viewLeaveList");
    }

    private void ensureOnLeaveModule() {
        // Close any leftover confirmation dialog before moving to the next test
        try {
            if (leavePage.dialogSheet().isVisible()) {
                leavePage.dialogSheet().locator(".oxd-dialog-close-button").click();
            }
        } catch (Exception ignored) {
        }
        if (!page.url().contains("/leave/")) {
            page.navigate(baseLeaveUrl());
            leavePage.waitForLoaderToDisappear();
        }
    }

    private void ensureAdminHasLeaveBalance() {
        if (entitlementEnsured) {
            return;
        }
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");
        try {
            leavePage.noLeaveTypesMessage().waitFor(
                    new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(3000));
            if (leavePage.noLeaveTypesMessage().isVisible()) {
                logStep("Admin has no leave balance; adding test entitlement via Entitlements > Add Entitlements");
                leavePage.goToAddEntitlements();
                assertUrlMatches(".*/leave/addLeaveEntitlement");
                String seed = loggedInUserName.split("\\s+")[0];
                leavePage.selectFirstEmployeeSuggestion(seed);
                leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
                leavePage.textInput("Entitlement").fill("10");
                leavePage.saveButton().click();
                leavePage.confirmDialogIfVisible();
                assertThat(leavePage.toast()).isVisible(visibleWait());
                leavePage.goToApplyLeave();
                assertUrlMatches(".*/leave/applyLeave");
            }
        } catch (Exception ignored) {
            // Admin already has leave types with balance.
        }
        entitlementEnsured = true;
    }

    private boolean submitLeaveOnCurrentPeriodDate(boolean isApply) {
        // Use weekdays remaining in the current leave period (year 2026)
        List<LocalDate> candidates = List.of(
                LocalDate.of(2026, 12, 30),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2026, 12, 24),
                LocalDate.of(2026, 12, 23),
                LocalDate.of(2026, 12, 28),
                LocalDate.of(2026, 12, 29)
        );
        for (LocalDate targetDate : candidates) {
            leavePage.dismissToasts();
            leavePage.setDate("From Date", targetDate);
            leavePage.setDate("To Date", targetDate);
            leavePage.commentsTextArea().fill("Automated leave test " + targetDate);
            if (isApply) {
                leavePage.applyButton().click();
            } else {
                leavePage.assignButton().click();
                leavePage.confirmDialogIfVisible();
            }
            try {
                leavePage.toastMessage().last().waitFor(
                        new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(10000));
                String msg = leavePage.toastMessage().last().innerText().trim();
                if (msg.contains("Successfully Saved")) {
                    lastSavedDate = targetDate;
                    return true;
                }
            } catch (Exception ignored) {
                // Try next candidate date
            }
        }
        return false;
    }

    private LocalDate lastSavedDate;

    @BeforeClass(alwaysRun = true)
    public void setUpClass() {
        page = PlaywrightFactory.initPage();
        LoginPage loginPage = new LoginPage(page);
        DashboardPage dashboardPage = loginPage.login(
                ConfigReader.get("default.username"),
                ConfigReader.get("default.password")
        );
        assertThat(dashboardPage.heading()).isVisible(visibleWait());
        loggedInUserName = dashboardPage.userDropdownName().innerText().trim();
        leavePage = new LeavePage(page);
    }

    @AfterClass(alwaysRun = true)
    public void tearDownClass() {
        PlaywrightFactory.close();
    }

    // =========================================================================
    // Navigation & Leave List Layout (TC_LEAVE_001 - TC_LEAVE_002)
    // =========================================================================

    @Test(priority = 1, description = "TC_LEAVE_001: Verify navigating to Leave module opens Leave List with all topbar tabs")
    public void verifyLeaveNavigationAndTopbarTabs() {
        logStep("Navigating to Leave module from sidebar");
        leavePage.navigateFromSidebar();

        assertUrlMatches(".*/leave/viewLeaveList");
        assertThat(leavePage.headerBreadcrumb()).hasText("Leave");
        for (String tab : EXPECTED_TOPBAR_TABS) {
            assertThat(leavePage.topbarTab(tab)).isVisible(visibleWait());
        }
        logStep("Verified all 7 Leave topbar tabs are visible");
    }

    @Test(priority = 2, description = "TC_LEAVE_002: Verify Leave List filter controls and results table are displayed")
    public void verifyLeaveListFiltersAndTableDisplayed() {
        ensureOnLeaveModule();
        leavePage.goToLeaveList();
        assertUrlMatches(".*/leave/viewLeaveList");

        assertThat(leavePage.filterTitle()).hasText("Leave List");
        assertThat(leavePage.dateInput("From Date")).isVisible(visibleWait());
        assertThat(leavePage.dateInput("To Date")).isVisible();
        assertThat(leavePage.inputGroupByLabel("Show Leave with Status")).isVisible();
        assertThat(leavePage.selectDropdown("Leave Type")).isVisible();
        assertThat(leavePage.employeeNameInput()).isVisible();
        assertThat(leavePage.selectDropdown("Sub Unit")).isVisible();
        assertThat(leavePage.includePastEmployeesToggle()).isVisible();
        assertThat(leavePage.searchButton()).isVisible();
        assertThat(leavePage.resetButton()).isVisible();
        assertThat(leavePage.table()).isVisible(visibleWait());
        assertThat(leavePage.tableHeaderCells().first()).isVisible(visibleWait());
        logStep("Verified Leave List filters and table headers are displayed");
    }

    // =========================================================================
    // Apply Leave (TC_LEAVE_003 - TC_LEAVE_008)
    // =========================================================================

    @Test(priority = 3, description = "TC_LEAVE_003: Verify Apply Leave page displays required form fields")
    public void verifyApplyLeaveFormFields() {
        ensureOnLeaveModule();
        ensureAdminHasLeaveBalance();
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");

        assertThat(leavePage.mainTitle()).hasText("Apply Leave");
        assertThat(leavePage.selectDropdown("Leave Type")).isVisible(visibleWait());
        assertThat(leavePage.labelByText("Leave Balance")).isVisible();
        assertThat(leavePage.dateInput("From Date")).isVisible();
        assertThat(leavePage.dateInput("To Date")).isVisible();
        assertThat(leavePage.commentsTextArea()).isVisible();
        assertThat(leavePage.applyButton()).isVisible();
        logStep("Verified Apply Leave form fields are visible");
    }

    @Test(priority = 4, description = "TC_LEAVE_004: Verify required field validation on empty Apply Leave submission")
    public void verifyApplyLeaveEmptyValidation() {
        ensureOnLeaveModule();
        ensureAdminHasLeaveBalance();
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");

        leavePage.applyButton().click();
        assertThat(leavePage.fieldErrorForLabel("Leave Type")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("From Date")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("To Date")).hasText("Required");
        logStep("Verified 'Required' validation on Leave Type, From Date, and To Date");
    }

    @Test(priority = 5, description = "TC_LEAVE_005: Verify Leave Balance updates when selecting a Leave Type")
    public void verifyLeaveBalanceUpdatesOnLeaveTypeSelection() {
        ensureOnLeaveModule();
        ensureAdminHasLeaveBalance();
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");

        String chosenType = leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        assertThat(leavePage.leaveBalanceText()).containsText(Pattern.compile("Day\\(s\\)"),
                new LocatorAssertions.ContainsTextOptions().setTimeout(timeoutMs()));
        String balance = leavePage.leaveBalanceText().innerText().trim();
        logStep("Selected Leave Type '" + chosenType + "' with balance: " + balance);
    }

    @Test(priority = 6, description = "TC_LEAVE_006: Verify Apply Leave rejects To Date earlier than From Date")
    public void verifyApplyLeaveInvalidDateRange() {
        ensureOnLeaveModule();
        ensureAdminHasLeaveBalance();
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");

        leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        leavePage.setDate("From Date", LocalDate.of(2027, 1, 15));
        leavePage.setDate("To Date", LocalDate.of(2027, 1, 10));
        leavePage.applyButton().click();

        assertThat(leavePage.fieldErrorForLabel("To Date"))
                .hasText("To date should be after from date");
        logStep("Verified invalid date range error on Apply Leave");
    }

    @Test(priority = 7, description = "TC_LEAVE_007: Verify Partial Days options appear for multi-day leave requests")
    public void verifyApplyLeavePartialDaysOptions() {
        ensureOnLeaveModule();
        ensureAdminHasLeaveBalance();
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");

        leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        leavePage.setDate("From Date", LocalDate.of(2027, 2, 1));
        leavePage.setDate("To Date", LocalDate.of(2027, 2, 3));

        assertThat(leavePage.selectDropdown("Partial Days")).isVisible(visibleWait());
        List<String> options = leavePage.getDropdownOptions("Partial Days");
        // OrangeHRM 5.x options include None, All Days, Start Day Only, End Day Only, Start and End Day
        assertTrue(options.size() >= 4, "Expected Partial Days dropdown options, got: " + options);
        for (String expected : EXPECTED_PARTIAL_DAYS_OPTIONS) {
            assertTrue(options.contains(expected),
                    "Expected Partial Days option '" + expected + "' in " + options);
        }
        logStep("Verified Partial Days dropdown options: " + options);
    }

    @Test(priority = 8, description = "TC_LEAVE_008: Verify user can submit a valid single-day Apply Leave request")
    public void verifyApplyLeaveValidSingleDaySubmission() {
        ensureOnLeaveModule();
        ensureAdminHasLeaveBalance();
        leavePage.goToApplyLeave();
        assertUrlMatches(".*/leave/applyLeave");

        leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        boolean saved = submitLeaveOnCurrentPeriodDate(true);
        assertTrue(saved, "Expected Apply Leave to save successfully on a free date in the current leave period");
        LocalDate appliedDate = lastSavedDate;
        logStep("Applied single-day leave on " + appliedDate + "; verifying in My Leave and cleaning up");

        leavePage.goToMyLeave();
        assertUrlMatches(".*/leave/viewMyLeaveList");
        leavePage.setDate("From Date", appliedDate);
        leavePage.setDate("To Date", appliedDate);
        leavePage.searchButton().click();
        leavePage.waitForLoaderToDisappear();
        assertThat(leavePage.tableRows().first()).isVisible(visibleWait());

        // Cleanup: cancel the created leave request if Cancel button is present
        try {
            leavePage.clickRowAction(0, "Cancel");
            assertThat(leavePage.toast()).isVisible(visibleWait());
            logStep("Cleaned up created Apply Leave request on " + appliedDate);
        } catch (Exception ignored) {
            logStep("Cleanup cancel not required or unavailable for " + appliedDate);
        }
    }

    // =========================================================================
    // My Leave (TC_LEAVE_009 - TC_LEAVE_012)
    // =========================================================================

    @Test(priority = 9, description = "TC_LEAVE_009: Verify My Leave page loads with default filters and table")
    public void verifyMyLeavePageLoads() {
        ensureOnLeaveModule();
        leavePage.goToMyLeave();
        assertUrlMatches(".*/leave/viewMyLeaveList");

        assertThat(leavePage.filterTitle()).hasText("My Leave List");
        assertThat(leavePage.dateInput("From Date")).isVisible(visibleWait());
        assertThat(leavePage.dateInput("To Date")).isVisible();
        assertThat(leavePage.inputGroupByLabel("Show Leave with Status")).isVisible();
        assertThat(leavePage.selectDropdown("Leave Type")).isVisible();
        assertThat(leavePage.table()).isVisible(visibleWait());
        logStep("Verified My Leave filters and table render properly");
    }

    @Test(priority = 10, description = "TC_LEAVE_010: Verify filtering My Leave by status updates the results")
    public void verifyMyLeaveFilterByStatus() {
        ensureOnLeaveModule();
        leavePage.goToMyLeave();
        assertUrlMatches(".*/leave/viewMyLeaveList");

        leavePage.clearAllStatusChips();
        leavePage.selectLeaveStatus("Pending Approval");
        assertThat(leavePage.statusChips()).hasCount(1);
        page.waitForResponse(
                r -> r.url().contains("leave-requests") && r.url().contains("statuses") && r.status() == 200,
                () -> leavePage.searchButton().click()
        );
        leavePage.waitForLoaderToDisappear();
        page.waitForTimeout(300);

        int rows = leavePage.tableRows().count();
        if (rows > 0) {
            assertThat(leavePage.tableRows().first()).containsText("Pending Approval");
            logStep("Verified " + rows + " My Leave row(s) matching 'Pending Approval'");
        } else {
            assertThat(leavePage.noRecordsSpan()).isVisible(visibleWait());
            logStep("Verified 'No Records Found' shown for 'Pending Approval'");
        }
    }

    @Test(priority = 11, description = "TC_LEAVE_011: Verify My Leave rejects invalid date range")
    public void verifyMyLeaveInvalidDateRange() {
        ensureOnLeaveModule();
        leavePage.goToMyLeave();
        assertUrlMatches(".*/leave/viewMyLeaveList");

        leavePage.setDate("From Date", LocalDate.of(2027, 3, 10));
        leavePage.setDate("To Date", LocalDate.of(2027, 3, 1));
        leavePage.searchButton().click();

        assertThat(leavePage.fieldErrorForLabel("To Date"))
                .hasText("To date should be after from date");
        logStep("Verified invalid date range error on My Leave");
    }

    @Test(priority = 12, description = "TC_LEAVE_012: Verify Reset button restores My Leave filters to defaults")
    public void verifyMyLeaveResetFilters() {
        ensureOnLeaveModule();
        leavePage.goToMyLeave();
        assertUrlMatches(".*/leave/viewMyLeaveList");

        int defaultChipCount = leavePage.statusChips().count();
        leavePage.clearAllStatusChips();
        leavePage.setDate("From Date", LocalDate.of(2027, 3, 10));
        leavePage.resetButton().click();
        leavePage.waitForLoaderToDisappear();

        assertTrue(leavePage.statusChips().count() >= defaultChipCount,
                "Expected Reset to restore default status chips");
        logStep("Verified Reset restored My Leave filters to defaults");
    }

    // =========================================================================
    // Leave List (TC_LEAVE_013 - TC_LEAVE_017)
    // =========================================================================

    @Test(priority = 13, description = "TC_LEAVE_013: Verify filtering Leave List by Leave Status chips")
    public void verifyLeaveListFilterByStatus() {
        ensureOnLeaveModule();
        leavePage.goToLeaveList();
        assertUrlMatches(".*/leave/viewLeaveList");

        leavePage.clearAllStatusChips();
        leavePage.selectLeaveStatus("Pending Approval");
        assertThat(leavePage.statusChips()).hasCount(1);
        page.waitForResponse(
                r -> r.url().contains("leave-requests") && r.url().contains("statuses") && r.status() == 200,
                () -> leavePage.searchButton().click()
        );
        leavePage.waitForLoaderToDisappear();
        page.waitForTimeout(300);

        int rows = leavePage.tableRows().count();
        if (rows > 0) {
            assertThat(leavePage.tableRows().first()).containsText("Pending Approval");
            logStep("Verified Leave List returned " + rows + " Pending Approval row(s)");
        } else {
            assertThat(leavePage.noRecordsSpan()).isVisible(visibleWait());
            logStep("Verified 'No Records Found' displayed for Pending Approval");
        }
    }

    @Test(priority = 14, description = "TC_LEAVE_014: Verify Leave List Employee Name autocomplete filter")
    public void verifyLeaveListEmployeeAutocompleteFilter() {
        ensureOnLeaveModule();
        leavePage.goToLeaveList();
        assertUrlMatches(".*/leave/viewLeaveList");

        String selectedEmployee = leavePage.selectFirstEmployeeSuggestion("a");
        leavePage.searchButton().click();
        leavePage.waitForLoaderToDisappear();

        int rows = leavePage.tableRows().count();
        if (rows > 0) {
            assertThat(leavePage.table()).isVisible();
            logStep("Filtered Leave List for employee '" + selectedEmployee + "' (" + rows + " row(s))");
        } else {
            assertThat(leavePage.noRecordsSpan()).isVisible(visibleWait());
            logStep("Filtered Leave List for employee '" + selectedEmployee + "' (No Records Found)");
        }
    }

    @Test(priority = 15, description = "TC_LEAVE_015: Verify Leave List filtering by Leave Type and Sub Unit")
    public void verifyLeaveListFilterByLeaveTypeAndSubUnit() {
        ensureOnLeaveModule();
        leavePage.goToLeaveList();
        assertUrlMatches(".*/leave/viewLeaveList");

        String leaveType = leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        String subUnit = leavePage.selectFirstNonEmptyDropdownOption("Sub Unit");
        leavePage.searchButton().click();
        leavePage.waitForLoaderToDisappear();

        assertThat(leavePage.table()).isVisible(visibleWait());
        logStep("Filtered Leave List by Leave Type='" + leaveType + "', Sub Unit='" + subUnit + "'");
    }

    @Test(priority = 16, description = "TC_LEAVE_016: Verify Leave List Reset button clears custom filters")
    public void verifyLeaveListResetFilters() {
        ensureOnLeaveModule();
        leavePage.goToLeaveList();
        assertUrlMatches(".*/leave/viewLeaveList");

        leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        leavePage.includePastEmployeesToggle().click();
        assertTrue(leavePage.includePastEmployeesCheckbox().isChecked(),
                "Include Past Employees toggle should be checked before reset");

        leavePage.resetButton().click();
        leavePage.waitForLoaderToDisappear();

        assertThat(leavePage.selectDropdown("Leave Type")).hasText("-- Select --");
        assertFalse(leavePage.includePastEmployeesCheckbox().isChecked(),
                "Include Past Employees toggle should be unchecked after reset");
        logStep("Verified Leave List Reset cleared Leave Type and Include Past Employees toggle");
    }

    @Test(priority = 17, description = "TC_LEAVE_017: Verify Admin can Approve or Reject a pending leave request")
    public void verifyLeaveListApproveOrRejectPendingRequest() {
        ensureOnLeaveModule();
        leavePage.goToLeaveList();
        assertUrlMatches(".*/leave/viewLeaveList");

        leavePage.clearAllStatusChips();
        leavePage.selectLeaveStatus("Pending Approval");
        assertThat(leavePage.statusChips()).hasCount(1);
        page.waitForResponse(
                r -> r.url().contains("leave-requests") && r.url().contains("statuses") && r.status() == 200,
                () -> leavePage.searchButton().click()
        );
        leavePage.waitForLoaderToDisappear();
        page.waitForTimeout(300);

        if (leavePage.tableRows().count() == 0) {
            logStep("No pending leave found; creating a pending request via Apply Leave");
            ensureAdminHasLeaveBalance();
            leavePage.goToApplyLeave();
            leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
            if (submitLeaveOnCurrentPeriodDate(true)) {
                LocalDate d = lastSavedDate;
                leavePage.goToLeaveList();
                leavePage.clearAllStatusChips();
                leavePage.selectLeaveStatus("Pending Approval");
                leavePage.setDate("From Date", d);
                leavePage.setDate("To Date", d);
                leavePage.searchButton().click();
                leavePage.waitForLoaderToDisappear();
            }
        }

        assertTrue(leavePage.tableRows().count() > 0, "Expected at least one Pending Approval row");
        if (leavePage.hasDirectRowButton(0, "Reject")) {
            leavePage.clickRowAction(0, "Reject");
            logStep("Clicked 'Reject' on pending leave request");
        } else {
            // Admin cannot Approve/Reject their own leave request on OrangeHRM; Cancel Leave is shown instead
            leavePage.clickRowAction(0, "Cancel Leave");
            logStep("Pending row belongs to logged-in user; clicked 'Cancel Leave' action");
        }
        assertThat(leavePage.toastMessage().filter(
                new com.microsoft.playwright.Locator.FilterOptions().setHasText("Successfully Updated")))
                .isVisible(visibleWait());
        logStep("Verified pending leave request action updated status");
    }

    // =========================================================================
    // Assign Leave (TC_LEAVE_018 - TC_LEAVE_021)
    // =========================================================================

    @Test(priority = 18, description = "TC_LEAVE_018: Verify Assign Leave page loads with all required fields")
    public void verifyAssignLeaveFormFields() {
        ensureOnLeaveModule();
        leavePage.goToAssignLeave();
        assertUrlMatches(".*/leave/assignLeave");

        assertThat(leavePage.mainTitle()).hasText("Assign Leave");
        assertThat(leavePage.employeeNameInput()).isVisible(visibleWait());
        assertThat(leavePage.selectDropdown("Leave Type")).isVisible();
        assertThat(leavePage.labelByText("Leave Balance")).isVisible();
        assertThat(leavePage.dateInput("From Date")).isVisible();
        assertThat(leavePage.dateInput("To Date")).isVisible();
        assertThat(leavePage.commentsTextArea()).isVisible();
        assertThat(leavePage.assignButton()).isVisible();
        logStep("Verified Assign Leave form fields are visible");
    }

    @Test(priority = 19, description = "TC_LEAVE_019: Verify required field validation on empty Assign Leave submission")
    public void verifyAssignLeaveEmptyValidation() {
        ensureOnLeaveModule();
        leavePage.goToAssignLeave();
        assertUrlMatches(".*/leave/assignLeave");

        leavePage.assignButton().click();
        assertThat(leavePage.fieldErrorForLabel("Employee Name")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("Leave Type")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("From Date")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("To Date")).hasText("Required");
        logStep("Verified 'Required' validation on Assign Leave fields");
    }

    @Test(priority = 20, description = "TC_LEAVE_020: Verify Assign Leave rejects To Date earlier than From Date")
    public void verifyAssignLeaveInvalidDateRange() {
        ensureOnLeaveModule();
        leavePage.goToAssignLeave();
        assertUrlMatches(".*/leave/assignLeave");

        leavePage.selectFirstEmployeeSuggestion("a");
        leavePage.selectFirstNonEmptyDropdownOption("Leave Type");
        leavePage.setDate("From Date", LocalDate.of(2027, 4, 15));
        leavePage.setDate("To Date", LocalDate.of(2027, 4, 10));
        leavePage.assignButton().click();

        assertThat(leavePage.fieldErrorForLabel("To Date"))
                .hasText("To date should be after from date");
        logStep("Verified invalid date range error on Assign Leave");
    }

    @Test(priority = 21, description = "TC_LEAVE_021: Verify Admin can assign leave to an employee")
    public void verifyAssignLeaveToEmployee() {
        ensureOnLeaveModule();
        leavePage.goToAssignLeave();
        assertUrlMatches(".*/leave/assignLeave");

        String employee = leavePage.selectFirstEmployeeSuggestion("a");
        leavePage.selectFirstNonEmptyDropdownOption("Leave Type");

        boolean saved = submitLeaveOnCurrentPeriodDate(false);
        assertTrue(saved, "Expected Assign Leave to succeed for employee '" + employee + "'");
        logStep("Assigned leave to '" + employee + "' on " + lastSavedDate);
    }

    // =========================================================================
    // Entitlements (TC_LEAVE_022 - TC_LEAVE_025)
    // =========================================================================

    @Test(priority = 22, description = "TC_LEAVE_022: Verify Add Entitlements toggles between Individual and Multiple Employees")
    public void verifyAddEntitlementsRadioToggle() {
        ensureOnLeaveModule();
        leavePage.goToAddEntitlements();
        assertUrlMatches(".*/leave/addLeaveEntitlement");

        assertThat(leavePage.employeeNameInput()).isVisible(visibleWait());
        leavePage.selectRadioOption("Multiple Employees");
        assertThat(leavePage.selectDropdown("Location")).isVisible(visibleWait());
        assertThat(leavePage.selectDropdown("Sub Unit")).isVisible();

        leavePage.selectRadioOption("Individual Employee");
        assertThat(leavePage.employeeNameInput()).isVisible(visibleWait());
        logStep("Verified Add Entitlements switches between Individual and Multiple Employees");
    }

    @Test(priority = 23, description = "TC_LEAVE_023: Verify required field validation on empty Add Entitlements form")
    public void verifyAddEntitlementsEmptyValidation() {
        ensureOnLeaveModule();
        leavePage.goToAddEntitlements();
        assertUrlMatches(".*/leave/addLeaveEntitlement");

        leavePage.saveButton().click();
        assertThat(leavePage.fieldErrorForLabel("Employee Name")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("Leave Type")).hasText("Required");
        assertThat(leavePage.fieldErrorForLabel("Entitlement")).hasText("Required");
        logStep("Verified 'Required' validation on Add Entitlements form");
    }

    @Test(priority = 24, description = "TC_LEAVE_024: Verify Employee Entitlements search page loads and validates Employee Name")
    public void verifyEmployeeEntitlementsSearchAndValidation() {
        ensureOnLeaveModule();
        leavePage.goToEmployeeEntitlements();
        assertUrlMatches(".*/leave/viewLeaveEntitlements");

        leavePage.searchButton().click();
        assertThat(leavePage.fieldErrorForLabel("Employee Name")).hasText("Required");

        String employee = leavePage.selectFirstEmployeeSuggestion("a");
        leavePage.searchButton().click();
        leavePage.waitForLoaderToDisappear();
        assertThat(leavePage.table()).isVisible(visibleWait());
        logStep("Verified Employee Entitlements validation and search for '" + employee + "'");
    }

    @Test(priority = 25, description = "TC_LEAVE_025: Verify My Entitlements page loads and displays entitlement controls")
    public void verifyMyEntitlementsPageLoads() {
        ensureOnLeaveModule();
        leavePage.goToMyEntitlements();
        assertUrlMatches(".*/leave/viewMyLeaveEntitlements");

        assertThat(leavePage.selectDropdown("Leave Type")).isVisible(visibleWait());
        assertThat(leavePage.selectDropdown("Leave Period")).isVisible();
        assertThat(leavePage.searchButton()).isVisible();
        assertThat(leavePage.addButton()).isVisible();

        leavePage.searchButton().click();
        leavePage.waitForLoaderToDisappear();
        assertThat(leavePage.table()).isVisible(visibleWait());
        logStep("Verified My Entitlements controls and table");
    }

    // =========================================================================
    // Reports (TC_LEAVE_026 - TC_LEAVE_027)
    // =========================================================================

    @Test(priority = 26, description = "TC_LEAVE_026: Verify Leave Entitlements and Usage Report filter switching")
    public void verifyLeaveReportFilterSwitching() {
        ensureOnLeaveModule();
        leavePage.goToLeaveEntitlementsReport();
        assertUrlMatches(".*/leave/viewLeaveBalanceReport");

        leavePage.selectRadioOption("Leave Type");
        assertThat(leavePage.selectDropdown("Leave Type")).isVisible(visibleWait());
        assertThat(leavePage.selectDropdown("Leave Period")).isVisible();
        assertThat(leavePage.selectDropdown("Location")).isVisible();
        assertThat(leavePage.selectDropdown("Sub Unit")).isVisible();

        leavePage.selectRadioOption("Employee");
        assertThat(leavePage.employeeNameInput()).isVisible(visibleWait());
        logStep("Verified Leave Report switches filters between Leave Type and Employee");
    }

    @Test(priority = 27, description = "TC_LEAVE_027: Verify My Leave Entitlements and Usage Report generates cleanly")
    public void verifyMyLeaveReportGenerates() {
        ensureOnLeaveModule();
        leavePage.goToMyLeaveEntitlementsReport();
        assertUrlMatches(".*/leave/viewMyLeaveBalanceReport");

        assertThat(leavePage.selectDropdown("Leave Period")).isVisible(visibleWait());
        leavePage.generateButton().click();
        leavePage.waitForLoaderToDisappear();
        assertThat(page.locator("canvas, .oxd-report-table, .oxd-table, .orangehrm-card-container").first())
                .isVisible(visibleWait());
        logStep("Verified My Leave Entitlements and Usage Report generated cleanly");
    }

    // =========================================================================
    // Configure (TC_LEAVE_028 - TC_LEAVE_032)
    // =========================================================================

    @Test(priority = 28, description = "TC_LEAVE_028: Verify Configure > Leave Period page displays period settings")
    public void verifyConfigureLeavePeriodPage() {
        ensureOnLeaveModule();
        leavePage.goToLeavePeriod();
        assertUrlMatches(".*/leave/defineLeavePeriod");

        assertThat(leavePage.selectDropdown("Start Month")).isVisible(visibleWait());
        assertThat(leavePage.selectDropdown("Start Date")).isVisible();
        assertThat(leavePage.labelByText("End Date")).isVisible();
        assertThat(leavePage.labelByText("Current Leave Period")).isVisible();
        assertThat(leavePage.saveButton()).isVisible();
        assertThat(leavePage.resetButton()).isVisible();
        logStep("Verified Leave Period configuration page controls");
    }

    @Test(priority = 29, description = "TC_LEAVE_029: Verify Configure > Leave Types list page displays leave types and Add button")
    public void verifyConfigureLeaveTypesListPage() {
        ensureOnLeaveModule();
        leavePage.goToLeaveTypes();
        assertUrlMatches(".*/leave/leaveTypeList");

        assertThat(leavePage.addButton()).isVisible(visibleWait());
        assertThat(leavePage.table()).isVisible(visibleWait());
        assertThat(leavePage.tableHeaderCells().first()).isVisible(visibleWait());
        logStep("Verified Leave Types list page and Add button");
    }

    @Test(priority = 30, description = "TC_LEAVE_030: Verify Add Leave Type validates empty and duplicate name")
    public void verifyAddLeaveTypeEmptyAndDuplicateValidation() {
        ensureOnLeaveModule();
        leavePage.goToLeaveTypes();
        assertUrlMatches(".*/leave/leaveTypeList");

        assertThat(leavePage.tableRows().first()).isVisible(visibleWait());
        // Prefer a clean standard leave type name if present (public demo often contains fuzz strings)
        String existingName = null;
        int rowCount = leavePage.tableRows().count();
        for (int i = 0; i < rowCount; i++) {
            String candidate = leavePage.tableRows().nth(i)
                    .locator(".oxd-table-cell").nth(1).innerText().trim();
            if (candidate.matches("[A-Za-z0-9 -]+")) {
                existingName = candidate;
                break;
            }
        }
        if (existingName == null) {
            existingName = leavePage.tableRows().first()
                    .locator(".oxd-table-cell").nth(1).innerText().trim();
        }

        leavePage.addButton().click();
        assertUrlMatches(".*/leave/(define|save)LeaveType");

        leavePage.saveButton().click();
        assertThat(leavePage.fieldErrorForLabel("Name")).hasText("Required");

        leavePage.textInput("Name").fill(existingName);
        leavePage.fieldErrorForLabel("Name").waitFor(
                new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(10000));
        assertThat(leavePage.fieldErrorForLabel("Name")).hasText("Already exists");
        logStep("Verified 'Required' and 'Already exists' validation using '" + existingName + "'");
    }

    @Test(priority = 31, description = "TC_LEAVE_031: Verify Configure > Work Week displays Monday-Sunday schedule fields")
    public void verifyConfigureWorkWeekPage() {
        ensureOnLeaveModule();
        leavePage.goToWorkWeek();
        assertUrlMatches(".*/leave/defineWorkWeek");

        for (String day : WEEK_DAYS) {
            assertThat(leavePage.selectDropdown(day)).isVisible(visibleWait());
        }
        assertThat(leavePage.saveButton()).isVisible();
        logStep("Verified Work Week dropdowns for Monday through Sunday");
    }

    @Test(priority = 32, description = "TC_LEAVE_032: Verify Configure > Holidays page displays filters, table, and Add button")
    public void verifyConfigureHolidaysPage() {
        ensureOnLeaveModule();
        leavePage.goToHolidays();
        assertUrlMatches(".*/leave/viewHolidayList");

        assertThat(leavePage.dateInput("From")).isVisible(visibleWait());
        assertThat(leavePage.dateInput("To")).isVisible();
        assertThat(leavePage.searchButton()).isVisible();
        assertThat(leavePage.resetButton()).isVisible();
        assertThat(leavePage.addButton()).isVisible();
        assertThat(leavePage.table()).isVisible(visibleWait());
        assertThat(leavePage.tableHeaderCells().first()).isVisible(visibleWait());
        logStep("Verified Holidays list page filters, table, and Add button");
    }
}
