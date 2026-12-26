package com.orangehrm.tests;

import com.aventstack.extentreports.Status;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.assertions.PageAssertions;
import com.microsoft.playwright.options.WaitUntilState;
import com.orangehrm.config.ConfigReader;
import com.orangehrm.factory.PlaywrightFactory;
import com.orangehrm.listeners.TestListener;
import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.pages.PimPage;
import com.orangehrm.utils.ExtentReportManager;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Automated tests for the OrangeHRM PIM module (Employee List, Add Employee,
 * Search/Filters, Personal Details, Profile Picture, and Data Import).
 */
@Listeners(TestListener.class)
public class PimTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger(1);
    private static final Path PROFILE_PIC_PATH = Paths.get("src/test/resources/testdata/profile_pic.png");
    private static final Path VALID_CSV_PATH = Paths.get("src/test/resources/testdata/valid_employees.csv");
    private static final Path INVALID_CSV_PATH = Paths.get("src/test/resources/testdata/invalid_employees.csv");

    private Page page;
    private PimPage pimPage;
    private boolean onFreshPimPage;
    private String uniqueEmpId;
    private String qaFirstName;

    private Page getPage() {
        return page;
    }

    private double timeoutMs() {
        return ConfigReader.getDouble("timeout.ms", 30000);
    }

    private double navTimeoutMs() {
        return ConfigReader.getDouble("navigation.timeout.ms", Math.max(timeoutMs(), 120000));
    }

    private LocatorAssertions.IsVisibleOptions visibleWait() {
        return new LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs());
    }

    private void assertUrlMatches(String regex) {
        assertThat(getPage()).hasURL(
                Pattern.compile(regex),
                new PageAssertions.HasURLOptions().setTimeout(timeoutMs())
        );
    }

    private void logStep(String message) {
        if (ExtentReportManager.getTest() != null) {
            ExtentReportManager.getTest().log(Status.INFO, message);
        }
    }

    private String generateUniqueSuffix() {
        long timePart = (System.currentTimeMillis() / 1000) % 1000;
        int seqPart = SEQUENCE.getAndIncrement() % 1000;
        return String.format("%03d%03d", timePart, seqPart);
    }

    @BeforeClass(alwaysRun = true)
    public void setUpClass() {
        page = PlaywrightFactory.initPage();
        page.setDefaultTimeout(timeoutMs());

        LoginPage loginPage = new LoginPage(getPage());
        DashboardPage dashboardPage = new DashboardPage(getPage());
        pimPage = new PimPage(getPage());

        String username = ConfigReader.get("default.username");
        String password = ConfigReader.get("default.password");

        getPage().getByPlaceholder("Username").waitFor(new Locator.WaitForOptions().setTimeout(navTimeoutMs()));
        loginPage.login(username, password);
        assertThat(getPage()).hasURL(
                Pattern.compile(".*/dashboard/index"),
                new PageAssertions.HasURLOptions().setTimeout(navTimeoutMs())
        );
        assertThat(dashboardPage.heading()).isVisible(visibleWait());

        dashboardPage.navigateToSidebarModule("PIM");
        assertUrlMatches(".*/pim/viewEmployeeList");
        assertThat(pimPage.pimHeader()).isVisible(visibleWait());
        pimPage.waitForLoaderToDisappear();
        onFreshPimPage = true;
    }

    @BeforeMethod(alwaysRun = true)
    public void prepareEmployeeListPage() {
        // Generate isolated synthetic employee data (Employee ID <= 10 chars)
        String suffix = generateUniqueSuffix();
        uniqueEmpId = "P" + suffix;
        qaFirstName = "Qa" + suffix;

        if (onFreshPimPage) {
            onFreshPimPage = false;
            return;
        }

        pimPage.navigateDirectly();
        assertUrlMatches(".*/pim/viewEmployeeList");
        assertThat(pimPage.pimHeader()).isVisible(visibleWait());
    }

    @AfterClass(alwaysRun = true)
    public void tearDownClass() {
        PlaywrightFactory.close();
    }

    // --- Employee List, Pagination, Sorting & Search Panel ---

    @Test(priority = 1, description = "TC-PIM-001: Display employee records with identifying details and result count")
    public void tcPim001_verifyEmployeeRecordsAndCountDisplayed() {
        assertThat(pimPage.recordsFoundLabel()).isVisible(visibleWait());
        Assert.assertTrue(pimPage.employeeRows().count() > 0, "Employee rows should be displayed");
        logStep("Verified employee rows and records count are displayed");
    }

    @Test(priority = 2, description = "TC-PIM-002: Verify pagination in employees list")
    public void tcPim002_verifyEmployeeListPagination() {
        Locator nextPageBtn = pimPage.nextPageButton();
        if (nextPageBtn.isVisible()) {
            nextPageBtn.click();
            pimPage.waitForLoaderToDisappear();
            assertThat(pimPage.selectedPageItem()).hasText("2");
            logStep("Navigated to page 2 of employee list");
        } else {
            logStep("Pagination next button not visible (fewer than one full page of records)");
        }
    }

    @Test(priority = 3, description = "TC-PIM-003: Verify sorting employee list by ID")
    public void tcPim003_verifySortingEmployeeListById() {
        pimPage.sortByIdAscending();
        assertThat(pimPage.recordsFoundLabel()).isVisible(visibleWait());

        List<String> ids = pimPage.employeeIdsInTable();
        Assert.assertFalse(ids.isEmpty(), "Employee ID list should not be empty after sorting");
        for (int i = 1; i < ids.size(); i++) {
            String prev = ids.get(i - 1);
            String curr = ids.get(i);
            if (!prev.isEmpty() && !curr.isEmpty()) {
                Assert.assertTrue(
                        curr.compareToIgnoreCase(prev) >= 0,
                        "Expected ascending ID order but found '" + prev + "' before '" + curr + "'"
                );
            }
        }
        logStep("Verified employee list IDs are sorted in ascending order");
    }

    @Test(priority = 4, description = "TC-PIM-004: Expand and collapse employee search panel")
    public void tcPim004_verifySearchPanelExpandCollapse() {
        assertThat(pimPage.searchFormContainer()).isVisible(visibleWait());
        pimPage.toggleSearchPanel();
        assertThat(pimPage.searchFormContainer()).isHidden();
        pimPage.toggleSearchPanel();
        assertThat(pimPage.searchFormContainer()).isVisible(visibleWait());
        logStep("Verified search panel collapses and expands properly");
    }

    // --- Add Employee (Positive & Validation Cases) ---

    @Test(priority = 5, description = "TC-PIM-005 & TC-PIM-006 & TC-PIM-012: Create employee with mandatory fields and unique ID")
    public void tcPim005_006_012_createEmployeeMandatoryFieldsAndVerifyProfile() {
        pimPage.registerEmployeeFull(qaFirstName, null, "Kulkarni", uniqueEmpId);
        assertThat(pimPage.toastMessage("Successfully Saved")).isVisible(visibleWait());
        assertThat(pimPage.personalDetailsHeading()).isVisible(visibleWait());

        pimPage.clickEmployeeListTab();
        pimPage.searchByEmployeeId(uniqueEmpId);
        assertThat(pimPage.employeeRowById(uniqueEmpId)).isVisible(visibleWait());
        logStep("Created employee " + uniqueEmpId + " and verified in Employee List");
    }

    @Test(priority = 6, description = "TC-PIM-007: Accept optional middle name during employee creation")
    public void tcPim007_createEmployeeWithMiddleName() {
        pimPage.registerEmployeeFull(qaFirstName, "Demo", "Test", uniqueEmpId);
        assertThat(pimPage.toastMessage("Successfully Saved")).isVisible(visibleWait());
        assertThat(pimPage.middleNameInput()).hasValue("Demo");
        logStep("Verified optional middle name is saved");
    }

    @Test(priority = 7, description = "TC-PIM-010 & TC-PIM-011: Create login account details and login with new user")
    public void tcPim010_011_createEmployeeWithLoginDetailsAndSignIn() {
        String newUsername = "qauser" + generateUniqueSuffix();
        String newPassword = "QaUser@123";

        pimPage.clickAddButton()
                .fillFirstName(qaFirstName)
                .fillLastName("Test")
                .fillEmployeeId(uniqueEmpId)
                .enableAndFillLoginDetails(newUsername, newPassword, newPassword)
                .clickSaveButton();

        assertThat(pimPage.toastMessage("Successfully Saved")).isVisible(visibleWait());

        // Verify new user login in an isolated BrowserContext so the Admin session stays active
        BrowserContext userContext = null;
        try {
            userContext = getPage().context().browser().newContext();
            Page userPage = userContext.newPage();
            userPage.setDefaultTimeout(timeoutMs());

            userPage.navigate(
                    ConfigReader.get("base.url"),
                    new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
            );
            userPage.getByPlaceholder("Username").waitFor(new Locator.WaitForOptions().setTimeout(navTimeoutMs()));
            DashboardPage userDashboard = new LoginPage(userPage).login(newUsername, newPassword);
            assertThat(userPage).hasURL(
                    Pattern.compile(".*/dashboard/index"),
                    new PageAssertions.HasURLOptions().setTimeout(navTimeoutMs())
            );
            assertThat(userDashboard.heading()).isVisible(visibleWait());
            logStep("Verified newly created employee login account " + newUsername + " can sign in");
        } finally {
            if (userContext != null) {
                userContext.close();
            }
        }
    }

    @Test(priority = 8, description = "TC-PIM-040 & TC-PIM-041: Validation error when saving with blank First/Last Name")
    public void tcPim040_041_verifyBlankMandatoryNameValidation() {
        pimPage.clickAddButton()
                .fillLastName("PV")
                .clickSaveButton();

        assertThat(pimPage.fieldErrorMessage("Required").first()).isVisible(visibleWait());
        logStep("Verified Required validation error appears for blank First Name");
    }

    @Test(priority = 9, description = "TC-PIM-042: Error message when entering an Employee ID that already exists")
    public void tcPim042_verifyDuplicateEmployeeIdValidation() {
        pimPage.registerEmployeeFull(qaFirstName, "Demo", "Test", uniqueEmpId);
        assertThat(pimPage.toastMessage("Successfully Saved")).isVisible(visibleWait());

        pimPage.clickEmployeeListTab()
                .clickAddButton()
                .fillFirstName("Duplicate")
                .fillLastName("User")
                .fillEmployeeId(uniqueEmpId);
        pimPage.employeeIdField().press("Tab");

        assertThat(pimPage.fieldErrorMessage("Employee Id already exists")).isVisible(visibleWait());
        logStep("Verified duplicate Employee ID error for " + uniqueEmpId);
    }

    @Test(priority = 10, description = "TC-PIM-045: Reject mismatched password and confirmation during login creation")
    public void tcPim045_verifyMismatchedPasswordValidation() {
        pimPage.clickAddButton()
                .fillFirstName(qaFirstName)
                .fillLastName("Test")
                .enableAndFillLoginDetails("qa.mismatch." + uniqueEmpId, "Password1!", "Different2!")
                .clickSaveButton();

        assertThat(pimPage.fieldErrorMessage("Passwords do not match")).isVisible(visibleWait());
        logStep("Verified mismatched password validation error is displayed");
    }

    @Test(priority = 11, description = "TC-PIM-050: Verify max length validation (30 chars) for First Name")
    public void tcPim050_verifyFirstNameMaxLengthValidation() {
        pimPage.clickAddButton()
                .fillFirstName("A".repeat(35));

        assertThat(pimPage.fieldErrorMessage("Should not exceed 30 characters")).isVisible(visibleWait());
        logStep("Verified max length validation error for First Name");
    }

    // --- Search, Filters, Reset & Negative Search Cases ---

    @Test(priority = 12, description = "TC-PIM-013 & TC-PIM-014 & TC-PIM-016: Search by ID/Name and Reset filters")
    public void tcPim013_014_016_searchEmployeeAndResetFilters() {
        pimPage.registerEmployeeFull(qaFirstName, "Demo", "Testing", uniqueEmpId);
        assertThat(pimPage.toastMessage("Successfully Saved")).isVisible(visibleWait());

        pimPage.clickEmployeeListTab()
                .searchByEmployeeId(uniqueEmpId);
        assertThat(pimPage.recordsFoundLabel()).hasText("(1) Record Found");

        pimPage.clickReset();
        assertThat(pimPage.recordsFoundLabel()).not().hasText("(1) Record Found");
        logStep("Verified search by Employee ID and Reset filter behavior");
    }

    @Test(priority = 13, description = "TC-PIM-015: Filter employee records by Employment Status and Job Title")
    public void tcPim015_filterEmployeesByDropdownCriteria() {
        String selectedStatus = pimPage.selectFirstNonEmptyDropdownOption("Employment Status");
        String selectedJobTitle = pimPage.selectFirstNonEmptyDropdownOption("Job Title");
        pimPage.clickSearch();

        assertThat(pimPage.recordsFoundLabel()).isVisible(visibleWait());
        logStep("Filtered employees by Employment Status='" + selectedStatus + "' and Job Title='" + selectedJobTitle + "'");
    }

    @Test(priority = 14, description = "TC-PIM-017 & TC-PIM-018 & TC-PIM-019: Empty state when searching non-existent ID/Name")
    public void tcPim017_018_019_verifyNoRecordsFoundForNonExistentEmployee() {
        pimPage.searchByEmployeeId("999999999");
        assertThat(pimPage.toastMessage("No Records Found")).isVisible(visibleWait());
        assertThat(pimPage.recordsFoundLabel()).hasText("No Records Found");
        logStep("Verified empty state for non-existent employee ID");
    }

    // --- Edit Employee Profile, Profile Picture & Data Import ---

    @Test(priority = 15, description = "TC-PIM-020 & TC-PIM-021 & TC-PIM-039: Update Personal Details & validate empty name")
    public void tcPim020_021_039_updatePersonalDetailsAndValidateRequiredFields() {
        pimPage.registerEmployeeFull(qaFirstName, "Initial", "Testing", uniqueEmpId);
        assertThat(pimPage.personalDetailsHeading()).isVisible(visibleWait());

        pimPage.clearFirstName()
                .clickSaveButton();
        assertThat(pimPage.fieldErrorMessage("Required").first()).isVisible(visibleWait());

        pimPage.fillFirstName(qaFirstName)
                .fillMiddleName("Updated")
                .clickSaveButton();
        assertThat(pimPage.toastMessage("Successfully Updated")).isVisible(visibleWait());
        assertThat(pimPage.middleNameInput()).hasValue("Updated");
        logStep("Verified Personal Details required validation and successful update");
    }

    @Test(priority = 16, description = "TC-PIM-008 & TC-PIM-009: Upload and update employee profile picture")
    public void tcPim008_009_uploadAndUpdateEmployeeProfilePicture() {
        pimPage.registerEmployeeFull(qaFirstName, "Pic", "PhotoTest", uniqueEmpId);
        assertThat(pimPage.personalDetailsHeading()).isVisible(visibleWait());

        pimPage.openProfilePictureEditor();
        assertThat(pimPage.changeProfilePictureHeading()).isVisible(visibleWait());

        pimPage.uploadFile(PROFILE_PIC_PATH)
                .clickSaveWithoutLoaderWait();
        assertThat(pimPage.toastMessage("Successfully Updated")).isVisible(visibleWait());
        pimPage.waitForLoaderToDisappear();
        logStep("Uploaded and updated employee profile picture");
    }

    @Test(priority = 17, description = "TC-PIM-051: Verify bulk import of employees via valid CSV")
    public void tcPim051_verifyBulkImportValidCsv() throws IOException {
        Path tempCsv = Files.createTempFile("pim_valid_import_", ".csv");
        try {
            String suffixA = generateUniqueSuffix();
            String suffixB = generateUniqueSuffix();
            String csvContent = Files.readString(VALID_CSV_PATH)
                    .replace("990101", "V" + suffixA)
                    .replace("990102", "V" + suffixB);
            Files.writeString(tempCsv, csvContent);

            pimPage.openConfigurationOption("Data Import");
            assertThat(pimPage.dataImportHeading()).isVisible(visibleWait());

            pimPage.uploadFile(tempCsv)
                    .clickUploadButton();

            Locator importModal = pimPage.importDialogModal();
            assertThat(importModal).isVisible(visibleWait());
            assertThat(importModal).not().containsText("Failed");
            assertThat(importModal).not().containsText("No Records Imported");
            pimPage.confirmDialogOk();
            logStep("Verified bulk import succeeded with valid CSV");
        } finally {
            Files.deleteIfExists(tempCsv);
        }
    }

    @Test(priority = 18, description = "TC-PIM-052: Verify bulk import rejects invalid CSV rows with error messages")
    public void tcPim052_verifyBulkImportInvalidCsvShowsErrors() {
        pimPage.openConfigurationOption("Data Import");
        assertThat(pimPage.dataImportHeading()).isVisible(visibleWait());

        pimPage.uploadFile(INVALID_CSV_PATH)
                .clickUploadButton();

        Locator importModal = pimPage.importDialogModal();
        assertThat(importModal).isVisible(visibleWait());
        assertThat(importModal).containsText("Failed");
        pimPage.confirmDialogOk();
        logStep("Verified bulk import rejected invalid CSV rows");
    }
}
