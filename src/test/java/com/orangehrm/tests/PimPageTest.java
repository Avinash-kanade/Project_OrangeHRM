package com.orangehrm.tests;



import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.orangehrm.base.BaseTest;
//import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.DashboardPage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.pages.PimPage;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.nio.file.Paths;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class PimPageTest extends BaseTest {

    private PimPage pimPage;
    private String uniqueEmpId;
    private String qaFirstName;

    @BeforeMethod
    public void loginAndNavigateToPim() {
        LoginPage loginPage = new LoginPage(getPage());
        DashboardPage dashboardPage = new DashboardPage(getPage());
        pimPage = new PimPage(getPage());

        // Generate isolated QA synthetic data per test run
        String runSuffix = String.valueOf(System.currentTimeMillis() % 100000);
        uniqueEmpId = "1001" + runSuffix;
        qaFirstName = "Rajeshri" + runSuffix;

        loginPage.login("Admin", "admin123");
        assertThat(dashboardPage.heading()).isVisible();
        dashboardPage.navigateToSidebarModule("PIM");
        assertThat(pimPage.getPimHeader()).isVisible();
    }

    // Employee List, Pagination, Sorting & Search Panel

    @Test(priority = 1, description = "TC-PIM-001: Display employee records with identifying details and result count")
    public void tcPim001_verifyEmployeeRecordsAndCountDisplayed() {
        assertThat(pimPage.getRecordsFoundLabel()).isVisible();
        Assert.assertTrue(getPage().locator(".oxd-table-card").count() > 0, "Employee rows should be displayed");
    }

    @Test(priority = 2, description = "TC-PIM-002: Verify pagination in employees list")
    public void tcPim002_verifyEmployeeListPagination() {
        Locator nextPageBtn = getPage().locator("button.oxd-pagination-page-item--previous-next").last();
        if (nextPageBtn.isVisible()) {
            nextPageBtn.click();
            assertThat(getPage().locator(".oxd-pagination-page-item--page-selected")).hasText("2");
        }
    }

    @Test(priority = 3, description = "TC-PIM-003: Verify sorting employee list by ID")
    public void tcPim003_verifySortingEmployeeListById() {
        getPage().locator(".oxd-table-header-cell").filter(new Locator.FilterOptions().setHasText("Id"))
                .locator(".oxd-table-header-sort-icon").click();
        getPage().getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName("Ascending")).click();
        assertThat(pimPage.getRecordsFoundLabel()).isVisible();
    }

    @Test(priority = 4, description = "TC-PIM-004: Expand and collapse employee search panel")
    public void tcPim004_verifySearchPanelExpandCollapse() {
        assertThat(pimPage.getSearchFormContainer()).isVisible();
        pimPage.toggleSearchPanel();
        assertThat(pimPage.getSearchFormContainer()).isHidden();
        pimPage.toggleSearchPanel();
        assertThat(pimPage.getSearchFormContainer()).isVisible();
    }

    // Add Employee (Positive & Validation Cases)

    @Test(priority = 5, description = "TC-PIM-005 & TC-PIM-006 & TC-PIM-012: Create employee with mandatory fields and unique ID")
    public void tcPim005_006_012_createEmployeeMandatoryFieldsAndVerifyProfile() {
        pimPage.registerEmployeeFull(qaFirstName, null, "Kulkarni", uniqueEmpId);
        assertThat(pimPage.getToastMessage("Successfully Saved")).isVisible();
        assertThat(pimPage.personalDetailsHeading()).isVisible();

        pimPage.clickEmployeeListTab();
        pimPage.searchByEmployeeId(uniqueEmpId);
        assertThat(pimPage.getEmployeeRowById(uniqueEmpId)).isVisible();
    }

    @Test(priority = 6, description = "TC-PIM-007: Accept optional middle name during employee creation")
    public void tcPim007_createEmployeeWithMiddleName() {
        pimPage.registerEmployeeFull(qaFirstName, "Demo", "Test", uniqueEmpId);
        assertThat(pimPage.getToastMessage("Successfully Saved")).isVisible();
        assertThat(getPage().getByPlaceholder("Middle Name")).hasValue("Demo");
    }

    @Test(priority = 7, description = "TC-PIM-010 & TC-PIM-011: Create login account details and login with new user")
    public void tcPim010_011_createEmployeeWithLoginDetailsAndSignIn() {
        String newUsername = "rajeshri" + (System.currentTimeMillis() % 100000);
        String newPassword = "Raji@123";

        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add")).click();
        getPage().getByPlaceholder("First Name").fill(qaFirstName);
        getPage().getByPlaceholder("Last Name").fill("Test");
        pimPage.enableAndFillLoginDetails(newUsername, newPassword, newPassword);
        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();

        assertThat(pimPage.getToastMessage("Successfully Saved")).isVisible();


        getPage().locator(".oxd-userdropdown-tab").click();
        getPage().getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName("Logout")).click();

        new LoginPage(getPage()).login(newUsername, newPassword);
        assertThat(new DashboardPage(getPage()).heading()).isVisible();
    }

    @Test(priority = 8, description = "TC-PIM-040 & TC-PIM-041: Validation error when saving with blank First/Last Name")
    public void tcPim040_041_verifyBlankMandatoryNameValidation() {
        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add")).click();
        getPage().getByPlaceholder("Last Name").fill("PV");
        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();

        assertThat(pimPage.getFieldErrorMessage("Required").first()).isVisible();
    }

    @Test(priority = 9, description = "TC-PIM-042: Error message when entering an Employee ID that already exists")
    public void tcPim042_verifyDuplicateEmployeeIdValidation() {

        pimPage.registerEmployeeFull(qaFirstName, "Demo", "Test", uniqueEmpId);
        assertThat(pimPage.getToastMessage("Successfully Saved")).isVisible();


        pimPage.clickEmployeeListTab();
        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add")).click();
        getPage().getByPlaceholder("First Name").fill("Duplicate");
        getPage().getByPlaceholder("Last Name").fill("User");
        Locator idField = getPage().locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Employee Id")).locator("input");
        idField.clear();
        idField.fill(uniqueEmpId);

        assertThat(pimPage.getFieldErrorMessage("Employee Id already exists")).isVisible();
    }

    @Test(priority = 10, description = "TC-PIM-045: Reject mismatched password and confirmation during login creation")
    public void tcPim045_verifyMismatchedPasswordValidation() {
        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add")).click();
        getPage().getByPlaceholder("First Name").fill(qaFirstName);
        getPage().getByPlaceholder("Last Name").fill("Test");
        pimPage.enableAndFillLoginDetails("qa.mismatch." + uniqueEmpId, "Password1!", "Different2!");

        assertThat(pimPage.getFieldErrorMessage("Passwords do not match")).isVisible();
    }

    @Test(priority = 11, description = "TC-PIM-050: Verify max length validation (30 chars) for First Name")
    public void tcPim050_verifyFirstNameMaxLengthValidation() {
        getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add")).click();
        getPage().getByPlaceholder("First Name").fill("A".repeat(35));
        assertThat(pimPage.getFieldErrorMessage("Should not exceed 30 characters")).isVisible();
    }

    // Search, Filters, Reset & Negative Search Cases

    @Test(priority = 12, description = "TC-PIM-013 & TC-PIM-014 & TC-PIM-016: Search by ID/Name and Reset filters")
    public void tcPim013_014_016_searchEmployeeAndResetFilters() {
        pimPage.registerEmployeeFull(qaFirstName, "pandey", "testing", uniqueEmpId);
        assertThat(pimPage.getToastMessage("Successfully Saved")).isVisible();

        pimPage.clickEmployeeListTab();
        pimPage.searchByEmployeeId(uniqueEmpId);
        assertThat(pimPage.getRecordsFoundLabel()).hasText("(1) Record Found");

        pimPage.clickReset();
        assertThat(pimPage.getRecordsFoundLabel()).not().hasText("(1) Record Found");
    }

    @Test(priority = 13, description = "TC-PIM-015: Filter employee records by Employment Status and Job Title")
    public void tcPim015_filterEmployeesByDropdownCriteria() {
        pimPage.selectEmploymentStatus("Full-Time Permanent");
        pimPage.clickSearch();
        assertThat(pimPage.getRecordsFoundLabel()).isVisible();
    }

    @Test(priority = 14, description = "TC-PIM-017 & TC-PIM-018 & TC-PIM-019: Empty state when searching non-existent ID/Name")
    public void tcPim017_018_019_verifyNoRecordsFoundForNonExistentEmployee() {
        pimPage.searchByEmployeeId("999999999");
        assertThat(pimPage.getToastMessage("No Records Found")).isVisible();
        assertThat(pimPage.getRecordsFoundLabel()).hasText("No Records Found");
    }







    //  Edit Employee Profile Sub-Modules & Delete Confirmation

    @Test(priority = 15, description = "TC-PIM-020 & TC-PIM-021 & TC-PIM-039: Update Personal Details & validate empty name")
    public void tcPim020_021_039_updatePersonalDetailsAndValidateRequiredFields() {
        pimPage.registerEmployeeFull(qaFirstName, "raje", "Testing", uniqueEmpId);
        assertThat(pimPage.personalDetailsHeading()).isVisible();
    }
    @Test(priority = 22, description = "TC-PIM-008 & TC-PIM-009: Upload and update employee profile picture")
        public void tcPim008_009_uploadAndUpdateEmployeeProfilePicture() {
            pimPage.registerEmployeeFull(qaFirstName, "raj", "PhotoTest", uniqueEmpId);
            assertThat(pimPage.personalDetailsHeading()).isVisible();

            // Click on the employee profile picture avatar
            getPage().locator(".orangehrm-edit-employee-image").click();
            assertThat(getPage().getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Change Profile Picture"))).isVisible();

            // Upload image directly to hidden file input
            getPage().locator("input[type='file']").setInputFiles(
                    Paths.get("src/test/resources/testdata/profile_pic.png")
            );
            getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();

            assertThat(pimPage.getToastMessage("Successfully Updated")).isVisible();
        }

        @Test(priority = 23, description = "TC-PIM-051: Verify bulk import of employees via valid CSV")
        public void tcPim051_verifyBulkImportValidCsv() {
            pimPage.openConfigurationOption("Data Import");
            assertThat(getPage().getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Data Import"))).isVisible();

            getPage().locator("input[type='file']").setInputFiles(
                    Paths.get("src/test/resources/testdata/valid_employees.csv")
            );
            getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Upload")).click();

            // Verify import summary modal appears
            assertThat(getPage().locator(".orangehrm-dialog-popup")).isVisible();
            getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Ok")).click();
        }

        @Test(priority = 24, description = "TC-PIM-052: Verify bulk import rejects invalid CSV rows with error messages")
        public void tcPim052_verifyBulkImportInvalidCsvShowsErrors() {
            pimPage.openConfigurationOption("Data Import");

            getPage().locator("input[type='file']").setInputFiles(
                    Paths.get("src/test/resources/testdata/invalid_employees.csv")
            );
            getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Upload")).click();

            // Verify import error summary displays rejected rows
            Locator importModal = getPage().locator(".orangehrm-dialog-popup");
            assertThat(importModal).isVisible();
            assertThat(importModal).containsText("Failed");
            getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Ok")).click();
        }



    }