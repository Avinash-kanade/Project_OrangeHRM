package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

public class PimPage {
    private final Page tab;


    private final Locator pimHeader;
    private final Locator employeeListTab;
    private final Locator addEmployeeTab;
    private final Locator reportsTab;


    private final Locator employeeNameInput;
    private final Locator employeeIdInput;
    private final Locator supervisorNameInput;
    private final Locator employmentStatusDropdown;
    private final Locator includeDropdown;
    private final Locator jobTitleDropdown;
    private final Locator subUnitDropdown;


    private final Locator searchButton;
    private final Locator resetButton;
    private final Locator addButton;
    private final Locator recordsFoundText;

    public PimPage(Page tab) {
        this.tab = tab;


        this.pimHeader = tab.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("PIM"));
        this.employeeListTab = tab.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Employee List"));
        this.addEmployeeTab = tab.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Add Employee"));
        this.reportsTab = tab.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Reports"));


        this.employeeNameInput = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Employee Name"))
                .getByPlaceholder("Type for hints...");
        this.employeeIdInput = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Employee Id"))
                .locator("input");
        this.supervisorNameInput = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Supervisor Name"))
                .getByPlaceholder("Type for hints...");


        this.employmentStatusDropdown = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Employment Status"))
                .locator(".oxd-select-text");
        this.includeDropdown = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Include"))
                .locator(".oxd-select-text");
        this.jobTitleDropdown = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Job Title"))
                .locator(".oxd-select-text");
        this.subUnitDropdown = tab.locator(".oxd-input-group")
                .filter(new Locator.FilterOptions().setHasText("Sub Unit"))
                .locator(".oxd-select-text");


        this.searchButton = tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search"));
        this.resetButton = tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Reset"));
        this.addButton = tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add"));
        this.recordsFoundText = tab.locator("span.oxd-text--span").filter(new Locator.FilterOptions().setHasText("Records Found"));
    }



    public void navigateDirectly() {
        tab.navigate("https://opensource-demo.orangehrmlive.com/web/index.php/pim/viewEmployeeList");
    }

    public Locator getPimHeader() {
        return pimHeader;
    }

    public void clickAddEmployeeTab() {
        addEmployeeTab.click();
    }

    public void clickEmployeeListTab() {
        employeeListTab.click();
    }

    public void clickReportsTab() {
        reportsTab.click();
    }



    public void searchByEmployeeId(String empId) {
        employeeIdInput.fill(empId);
        searchButton.click();
    }

    public void searchByEmployeeName(String empName) {
        employeeNameInput.fill(empName);

        Locator autocompleteOption = tab.getByRole(AriaRole.OPTION).first();
        if (autocompleteOption.isVisible()) {
            autocompleteOption.click();
        }
        searchButton.click();
    }

    public void selectJobTitle(String jobTitle) {
        jobTitleDropdown.click();
        tab.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName(jobTitle)).click();
    }

    public void selectEmploymentStatus(String status) {
        employmentStatusDropdown.click();
        tab.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName(status)).click();
    }

    public void clickSearch() {
        searchButton.click();
    }

    public void clickReset() {
        resetButton.click();
    }



    public void registerEmployee(String fName, String lName) {
        addButton.click();
        tab.getByPlaceholder("First Name").fill(fName);
        tab.getByPlaceholder("Last Name").fill(lName);
        tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
    }

    public Locator personalDetailsHeading() {
        return tab.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Personal Details"));
    }



    public Locator getRecordsFoundLabel() {
        return recordsFoundText;
    }

    public Locator getEmployeeRowById(String empId) {
        return tab.locator(".oxd-table-card").filter(new Locator.FilterOptions().setHasText(empId));
    }

    public void editEmployeeById(String empId) {

        getEmployeeRowById(empId).locator("button").first().click();
    }

    public void deleteEmployeeById(String empId) {

        getEmployeeRowById(empId).locator("button").nth(1).click();
        tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Yes, Delete")).click();
    }






    public void toggleSearchPanel() {
        tab.locator(".oxd-table-filter-header-options button").click();
    }

    public Locator getSearchFormContainer() {
        return tab.locator(".oxd-table-filter-area");
    }

    public void registerEmployeeFull(String fName, String mName, String lName, String empId) {
        addButton.click();
        tab.getByPlaceholder("First Name").fill(fName);
        if (mName != null) tab.getByPlaceholder("Middle Name").fill(mName);
        tab.getByPlaceholder("Last Name").fill(lName);
        if (empId != null) {
            Locator idField = tab.locator(".oxd-input-group")
                    .filter(new Locator.FilterOptions().setHasText("Employee Id"))
                    .locator("input");
            idField.clear();
            idField.fill(empId);
        }
        tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
    }

    public void enableAndFillLoginDetails(String username, String password, String confirmPassword) {
        tab.locator(".oxd-switch-input").click();
        tab.locator(".oxd-input-group").filter(new Locator.FilterOptions().setHasText("Username")).locator("input").fill(username);
        tab.locator(".oxd-input-group").filter(new Locator.FilterOptions().setHasText("Password")).first().locator("input").fill(password);
        tab.locator(".oxd-input-group").filter(new Locator.FilterOptions().setHasText("Confirm Password")).locator("input").fill(confirmPassword);
    }

    public Locator getToastMessage(String expectedText) {
        return tab.locator(".oxd-toast").filter(new Locator.FilterOptions().setHasText(expectedText));
    }

    public Locator getFieldErrorMessage(String errorText) {
        return tab.locator(".oxd-input-field-error-message").filter(new Locator.FilterOptions().setHasText(errorText));
    }

    public void openProfileSubTab(String tabName) {
        tab.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(tabName)).click();
    }

    public void openConfigurationOption(String optionName) {
        tab.locator(".oxd-topbar-body-nav-tab").filter(new Locator.FilterOptions().setHasText("Configuration")).click();
        tab.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName(optionName)).click();
    }

}
