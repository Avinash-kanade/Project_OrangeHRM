package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.orangehrm.config.ConfigReader;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Page Object for the OrangeHRM PIM module covering Employee List, Add Employee,
 * Personal Details, Profile Picture, and Configuration Data Import.
 */
public class PimPage {

    private final Page page;
    private final Locator pimHeader;
    private final Locator employeeListTab;
    private final Locator addEmployeeTab;
    private final Locator reportsTab;
    private final Locator employeeNameInput;
    private final Locator employeeIdInput;
    private final Locator searchButton;
    private final Locator resetButton;
    private final Locator addButton;
    private final Locator saveButton;
    private final Locator uploadButton;
    private final Locator recordsFoundText;
    private final Locator employeeRows;
    private final Locator searchFormContainer;
    private final Locator searchPanelToggleButton;
    private final Locator autocompleteOptions;
    private final Locator loader;
    private final Locator dialogPopup;

    public PimPage(Page page) {
        this.page = page;
        this.pimHeader = page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("PIM"));
        this.employeeListTab = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Employee List"));
        this.addEmployeeTab = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Add Employee"));
        this.reportsTab = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Reports"));
        this.employeeNameInput = inputGroupByLabel("Employee Name").getByPlaceholder("Type for hints...");
        this.employeeIdInput = inputGroupByLabel("Employee Id").locator("input");
        this.searchButton = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search").setExact(true));
        this.resetButton = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Reset").setExact(true));
        this.addButton = page.locator("button").filter(new Locator.FilterOptions().setHasText(exactText("Add")));
        this.saveButton = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save").setExact(true));
        this.uploadButton = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Upload").setExact(true));
        this.recordsFoundText = page.locator("span.oxd-text--span")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("Record(s)? Found")));
        this.employeeRows = page.locator(".oxd-table-body .oxd-table-card");
        this.searchFormContainer = page.locator(".oxd-table-filter-area");
        this.searchPanelToggleButton = page.locator(".oxd-table-filter-header-options button");
        this.autocompleteOptions = page.locator(".oxd-autocomplete-option");
        this.loader = page.locator(".oxd-form-loader, .oxd-loading-spinner");
        this.dialogPopup = page.locator(".orangehrm-dialog-popup");
    }

    public static Pattern exactText(String text) {
        String escaped = text.replaceAll("([.*+?^${}()|\\[\\]\\\\])", "\\\\$1");
        return Pattern.compile("^\\s*" + escaped + "\\s*$");
    }

    // --- Navigation ---

    public PimPage navigateDirectly() {
        String current = page.url();
        String origin;
        int idx = current.indexOf("/web/index.php/");
        if (idx >= 0) {
            origin = current.substring(0, idx + "/web/index.php".length());
        } else {
            String baseUrl = ConfigReader.get("base.url");
            int baseIdx = baseUrl.indexOf("/web/index.php/");
            origin = baseIdx >= 0 ? baseUrl.substring(0, baseIdx + "/web/index.php".length()) : baseUrl;
        }
        page.navigate(origin + "/pim/viewEmployeeList");
        waitForLoaderToDisappear();
        return this;
    }

    public Locator pimHeader() {
        return pimHeader;
    }

    public PimPage clickAddEmployeeTab() {
        addEmployeeTab.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage clickEmployeeListTab() {
        employeeListTab.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage clickReportsTab() {
        reportsTab.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage openProfileSubTab(String tabName) {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(tabName).setExact(true)).click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage openConfigurationOption(String optionName) {
        page.locator(".oxd-topbar-body-nav-tab")
                .filter(new Locator.FilterOptions().setHasText(exactText("Configuration")))
                .click();
        page.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName(optionName).setExact(true)).click();
        waitForLoaderToDisappear();
        return this;
    }

    public void waitForLoaderToDisappear() {
        try {
            page.waitForTimeout(300);
            loader.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.HIDDEN)
                    .setTimeout(20000));
        } catch (Exception ignored) {
            // Loader may not appear or already disappeared.
        }
    }

    // --- Generic Form Helpers ---

    public Locator inputGroupByLabel(String label) {
        return page.locator(".oxd-input-group").filter(new Locator.FilterOptions()
                .setHas(page.locator("label.oxd-label",
                        new Page.LocatorOptions().setHasText(exactText(label)))));
    }

    private void clearAndFill(Locator input, String value) {
        input.click();
        input.press("Control+a");
        input.fill(value);
    }

    public Locator selectDropdown(String label) {
        return inputGroupByLabel(label).locator(".oxd-select-text");
    }

    public PimPage selectDropdownOption(String label, String optionText) {
        selectDropdown(label).click();
        page.locator(".oxd-select-dropdown .oxd-select-option")
                .filter(new Locator.FilterOptions().setHasText(exactText(optionText)))
                .click();
        return this;
    }

    public String selectFirstNonEmptyDropdownOption(String label) {
        selectDropdown(label).click();
        Locator options = page.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        int count = options.count();
        for (int i = 0; i < count; i++) {
            String text = options.nth(i).innerText().trim();
            if (!text.isEmpty() && !text.equalsIgnoreCase("-- Select --")) {
                options.nth(i).click();
                waitForLoaderToDisappear();
                return text;
            }
        }
        selectDropdown(label).click();
        throw new IllegalStateException("No selectable option found for dropdown: " + label);
    }

    // --- Employee List, Search, Sorting & Pagination ---

    public Locator searchFormContainer() {
        return searchFormContainer;
    }

    public PimPage toggleSearchPanel() {
        searchPanelToggleButton.click();
        return this;
    }

    public PimPage searchByEmployeeId(String empId) {
        clearAndFill(employeeIdInput, empId);
        searchButton.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage searchByEmployeeName(String empName) {
        clearAndFill(employeeNameInput, empName);
        Locator resolvedOption = autocompleteOptions
                .filter(new Locator.FilterOptions().setHasNotText(Pattern.compile("Searching|No Records Found")))
                .first();
        try {
            resolvedOption.waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE)
                    .setTimeout(10000));
            resolvedOption.click();
        } catch (Exception ignored) {
            // Proceed with raw search text when no matching autocomplete option is returned.
        }
        searchButton.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage selectJobTitle(String jobTitle) {
        return selectDropdownOption("Job Title", jobTitle);
    }

    public PimPage selectEmploymentStatus(String status) {
        return selectDropdownOption("Employment Status", status);
    }

    public PimPage clickSearch() {
        searchButton.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage clickReset() {
        resetButton.click();
        waitForLoaderToDisappear();
        return this;
    }

    public Locator recordsFoundLabel() {
        return recordsFoundText;
    }

    public Locator employeeRows() {
        return employeeRows;
    }

    public Locator employeeRowById(String empId) {
        return employeeRows.filter(new Locator.FilterOptions().setHasText(empId));
    }

    public List<String> employeeIdsInTable() {
        return employeeRows.locator(".oxd-table-cell").nth(1).all().isEmpty()
                ? List.of()
                : employeeRows.all().stream()
                .map(row -> row.locator(".oxd-table-cell").nth(1).innerText().trim())
                .toList();
    }

    public Locator nextPageButton() {
        return page.locator("button.oxd-pagination-page-item--previous-next").last();
    }

    public Locator selectedPageItem() {
        return page.locator(".oxd-pagination-page-item--page-selected");
    }

    public PimPage sortByIdAscending() {
        Locator idHeader = page.locator(".oxd-table-header-cell")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Id")))
                .first();
        idHeader.locator(".oxd-table-header-sort-icon").click();
        idHeader.locator(".oxd-table-header-sort-dropdown-item")
                .filter(new Locator.FilterOptions().setHasText(exactText("Ascending")))
                .click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage editEmployeeById(String empId) {
        employeeRowById(empId).locator("button").first().click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage deleteEmployeeById(String empId) {
        employeeRowById(empId).locator("button").nth(1).click();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Yes, Delete").setExact(true)).click();
        waitForLoaderToDisappear();
        return this;
    }

    // --- Add Employee & Personal Details ---

    public PimPage clickAddButton() {
        addButton.click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage clickSaveButton() {
        saveButton.first().click();
        waitForLoaderToDisappear();
        return this;
    }

    public PimPage clickSaveWithoutLoaderWait() {
        saveButton.first().click();
        return this;
    }

    public Locator firstNameInput() {
        return page.getByPlaceholder("First Name");
    }

    public Locator middleNameInput() {
        return page.getByPlaceholder("Middle Name");
    }

    public Locator lastNameInput() {
        return page.getByPlaceholder("Last Name");
    }

    public Locator employeeIdField() {
        return inputGroupByLabel("Employee Id").locator("input");
    }

    public PimPage fillFirstName(String firstName) {
        clearAndFill(firstNameInput(), firstName);
        return this;
    }

    public PimPage fillMiddleName(String middleName) {
        clearAndFill(middleNameInput(), middleName);
        return this;
    }

    public PimPage fillLastName(String lastName) {
        clearAndFill(lastNameInput(), lastName);
        return this;
    }

    public PimPage fillEmployeeId(String empId) {
        clearAndFill(employeeIdField(), empId);
        return this;
    }

    public PimPage clearFirstName() {
        firstNameInput().click();
        firstNameInput().press("Control+a");
        firstNameInput().press("Backspace");
        return this;
    }

    public PimPage registerEmployee(String fName, String lName) {
        return registerEmployeeFull(fName, null, lName, null);
    }

    public PimPage registerEmployeeFull(String fName, String mName, String lName, String empId) {
        clickAddButton();
        fillFirstName(fName);
        if (mName != null) {
            fillMiddleName(mName);
        }
        fillLastName(lName);
        if (empId != null) {
            fillEmployeeId(empId);
        }
        clickSaveButton();
        return this;
    }

    public PimPage enableAndFillLoginDetails(String username, String password, String confirmPassword) {
        page.locator(".oxd-switch-input").click();
        clearAndFill(inputGroupByLabel("Username").locator("input"), username);
        clearAndFill(inputGroupByLabel("Password").locator("input"), password);
        clearAndFill(inputGroupByLabel("Confirm Password").locator("input"), confirmPassword);
        return this;
    }

    public Locator personalDetailsHeading() {
        return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Personal Details"));
    }

    // --- Profile Picture & Data Import ---

    public PimPage openProfilePictureEditor() {
        page.locator(".orangehrm-edit-employee-image").click();
        waitForLoaderToDisappear();
        return this;
    }

    public Locator changeProfilePictureHeading() {
        return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Change Profile Picture"));
    }

    public PimPage uploadFile(Path filePath) {
        page.locator("input[type='file']").setInputFiles(filePath);
        return this;
    }

    public Locator dataImportHeading() {
        return page.locator(".orangehrm-main-title, h1, h2, h3, h4, h5, h6")
                .filter(new Locator.FilterOptions().setHasText(exactText("Data Import")));
    }

    public PimPage clickUploadButton() {
        uploadButton.click();
        waitForLoaderToDisappear();
        return this;
    }

    public Locator importDialogModal() {
        return dialogPopup;
    }

    public PimPage confirmDialogOk() {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Ok").setExact(true)).click();
        return this;
    }

    // --- Feedback Messages ---

    public Locator toastMessage(String expectedText) {
        return page.locator(".oxd-toast").filter(new Locator.FilterOptions().setHasText(expectedText));
    }

    public Locator fieldErrorMessage(String errorText) {
        return page.locator(".oxd-input-field-error-message").filter(new Locator.FilterOptions().setHasText(errorText));
    }
}
