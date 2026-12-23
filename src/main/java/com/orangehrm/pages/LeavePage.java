package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Page Object for the OrangeHRM Leave module covering Leave List, Apply Leave,
 * My Leave, Assign Leave, Entitlements, Reports, and Configure sub-modules.
 */
public class LeavePage {

    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter ALT_DATE = DateTimeFormatter.ofPattern("yyyy-dd-MM");

    private final Page page;
    private final Locator headerBreadcrumb;
    private final Locator mainTitle;
    private final Locator filterTitle;
    private final Locator topbarNav;
    private final Locator table;
    private final Locator tableHeaderCells;
    private final Locator tableRows;
    private final Locator fieldErrors;
    private final Locator toast;
    private final Locator toastMessage;
    private final Locator dialogSheet;
    private final Locator autocompleteOptions;
    private final Locator noRecordsSpan;
    private final Locator loader;

    public LeavePage(Page page) {
        this.page = page;
        this.headerBreadcrumb = page.locator(".oxd-topbar-header-breadcrumb-module");
        this.mainTitle = page.locator("h6.orangehrm-main-title");
        this.filterTitle = page.locator("h5.oxd-table-filter-title");
        this.topbarNav = page.locator(".oxd-topbar-body-nav");
        this.table = page.locator(".oxd-table");
        this.tableHeaderCells = page.locator(".oxd-table-header-cell");
        this.tableRows = page.locator(".oxd-table-body .oxd-table-card");
        this.fieldErrors = page.locator(".oxd-input-field-error-message");
        this.toast = page.locator(".oxd-toast");
        this.toastMessage = page.locator(".oxd-text--toast-message");
        this.dialogSheet = page.locator(".oxd-dialog-sheet");
        this.autocompleteOptions = page.locator(".oxd-autocomplete-option");
        this.noRecordsSpan = page.locator("span.oxd-text--span").filter(
                new Locator.FilterOptions().setHasText(Pattern.compile("No Records Found")));
        this.loader = page.locator(".oxd-form-loader, .oxd-loading-spinner");
    }

    public static Pattern exactText(String text) {
        String escaped = text.replaceAll("([.*+?^${}()|\\[\\]\\\\])", "\\\\$1");
        return Pattern.compile("^\\s*" + escaped + "\\s*$");
    }

    // --- Core Navigation ---

    public Locator headerBreadcrumb() {
        return headerBreadcrumb;
    }

    public Locator mainTitle() {
        return mainTitle;
    }

    public Locator filterTitle() {
        return filterTitle;
    }

    public Locator topbarTab(String tabName) {
        return topbarNav.locator(".oxd-topbar-body-nav-tab-item").filter(
                new Locator.FilterOptions().setHasText(exactText(tabName)));
    }

    public LeavePage clickTopbarTab(String tabName) {
        topbarTab(tabName).click();
        return this;
    }

    public LeavePage openTopbarSubmenu(String menuName, String itemName) {
        topbarTab(menuName).click();
        page.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName(itemName).setExact(true)).click();
        waitForLoaderToDisappear();
        return this;
    }

    public LeavePage navigateFromSidebar() {
        page.locator(".oxd-main-menu-item").filter(new Locator.FilterOptions()
                .setHas(page.locator(".oxd-main-menu-item--name",
                        new Page.LocatorOptions().setHasText(exactText("Leave"))))).click();
        waitForLoaderToDisappear();
        return this;
    }

    public LeavePage goToPath(String path) {
        String current = page.url();
        int idx = current.indexOf("/web/index.php/");
        String origin = idx >= 0
                ? current.substring(0, idx + "/web/index.php".length())
                : current;
        page.navigate(origin + path);
        waitForLoaderToDisappear();
        return this;
    }

    public LeavePage goToLeaveList() {
        return goToPath("/leave/viewLeaveList");
    }

    public LeavePage goToApplyLeave() {
        return goToPath("/leave/applyLeave");
    }

    public LeavePage goToMyLeave() {
        return goToPath("/leave/viewMyLeaveList");
    }

    public LeavePage goToAssignLeave() {
        return goToPath("/leave/assignLeave");
    }

    public LeavePage goToAddEntitlements() {
        return goToPath("/leave/addLeaveEntitlement");
    }

    public LeavePage goToEmployeeEntitlements() {
        return goToPath("/leave/viewLeaveEntitlements");
    }

    public LeavePage goToMyEntitlements() {
        return goToPath("/leave/viewMyLeaveEntitlements");
    }

    public LeavePage goToLeaveEntitlementsReport() {
        return goToPath("/leave/viewLeaveBalanceReport");
    }

    public LeavePage goToMyLeaveEntitlementsReport() {
        return goToPath("/leave/viewMyLeaveBalanceReport");
    }

    public LeavePage goToLeavePeriod() {
        return goToPath("/leave/defineLeavePeriod");
    }

    public LeavePage goToLeaveTypes() {
        return goToPath("/leave/leaveTypeList");
    }

    public LeavePage goToWorkWeek() {
        return goToPath("/leave/defineWorkWeek");
    }

    public LeavePage goToHolidays() {
        return goToPath("/leave/viewHolidayList");
    }

    public void waitForLoaderToDisappear() {
        try {
            // Brief wait in case the spinner mounts a moment after navigation/click
            page.waitForTimeout(300);
            loader.first().waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                    .setTimeout(20000));
        } catch (Exception ignored) {
            // Loader may not appear or already disappeared.
        }
    }

    // --- Generic Form / Field Helpers ---

    public Locator inputGroupByLabel(String label) {
        return page.locator(".oxd-input-group").filter(new Locator.FilterOptions()
                .setHas(page.locator("label.oxd-label",
                        new Page.LocatorOptions().setHasText(exactText(label)))));
    }

    public Locator labelByText(String label) {
        return page.locator("label.oxd-label").filter(
                new Locator.FilterOptions().setHasText(exactText(label)));
    }

    public Locator fieldErrorForLabel(String label) {
        return inputGroupByLabel(label).locator(".oxd-input-field-error-message");
    }

    public Locator fieldErrors() {
        return fieldErrors;
    }

    public Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    public Locator addButton() {
        return page.locator("button.oxd-button").filter(
                new Locator.FilterOptions().setHasText(exactText("Add")));
    }

    public Locator searchButton() {
        return button("Search");
    }

    public Locator resetButton() {
        return button("Reset");
    }

    public Locator saveButton() {
        return button("Save");
    }

    public Locator applyButton() {
        return button("Apply");
    }

    public Locator assignButton() {
        return button("Assign");
    }

    public Locator generateButton() {
        return button("Generate");
    }

    public Locator selectDropdown(String label) {
        return inputGroupByLabel(label).locator(".oxd-select-text");
    }

    public List<String> getDropdownOptions(String label) {
        selectDropdown(label).click();
        Locator options = page.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        List<String> texts = options.allInnerTexts().stream().map(String::trim).toList();
        // Close dropdown by clicking the trigger again
        selectDropdown(label).click();
        return texts;
    }

    public LeavePage selectDropdownOption(String label, String optionText) {
        selectDropdown(label).click();
        page.locator(".oxd-select-dropdown .oxd-select-option").filter(
                new Locator.FilterOptions().setHasText(exactText(optionText))).click();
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

    public Locator dateInput(String label) {
        return inputGroupByLabel(label).locator("input");
    }

    public String formatDateForInput(String label, LocalDate date) {
        String placeholder = dateInput(label).getAttribute("placeholder");
        if (placeholder != null && placeholder.toLowerCase().contains("dd-mm")) {
            return date.format(ALT_DATE);
        }
        return date.format(ISO_DATE);
    }

    public LeavePage setDate(String label, LocalDate date) {
        waitForLoaderToDisappear();
        String formatted = formatDateForInput(label, date);
        Locator input = dateInput(label);
        input.click();
        input.press("Control+a");
        input.fill(formatted);
        input.press("Tab");
        return this;
    }

    public static LocalDate nextWeekday(LocalDate start) {
        LocalDate candidate = start;
        while (candidate.getDayOfWeek() == DayOfWeek.SATURDAY
                || candidate.getDayOfWeek() == DayOfWeek.SUNDAY) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    public Locator textInput(String label) {
        return inputGroupByLabel(label).locator("input");
    }

    public Locator commentsTextArea() {
        return inputGroupByLabel("Comments").locator("textarea");
    }

    public Locator leaveBalanceText() {
        return inputGroupByLabel("Leave Balance").locator(".orangehrm-leave-balance-text");
    }

    public Locator noLeaveTypesMessage() {
        return page.getByText("No Leave Types with Leave Balance");
    }

    // --- Employee Autocomplete ---

    public Locator employeeNameInput() {
        return inputGroupByLabel("Employee Name").locator("input");
    }

    public String selectFirstEmployeeSuggestion(String seedText) {
        Locator input = employeeNameInput();
        input.click();
        input.fill(seedText);
        // Wait for live options (exclude "Searching...." and "No Records Found")
        page.waitForFunction(
                "() => { const opts = Array.from(document.querySelectorAll('.oxd-autocomplete-option')); "
                        + "return opts.some(o => { const t = o.innerText.trim(); "
                        + "return t.length > 0 && !t.includes('Searching') && !t.includes('No Records Found'); }); }",
                null,
                new Page.WaitForFunctionOptions().setTimeout(15000));
        int count = autocompleteOptions.count();
        for (int i = 0; i < count; i++) {
            String text = autocompleteOptions.nth(i).innerText().trim();
            if (!text.isEmpty() && !text.contains("Searching") && !text.contains("No Records Found")) {
                autocompleteOptions.nth(i).click();
                return text;
            }
        }
        throw new IllegalStateException("No employee suggestion found for seed: " + seedText);
    }

    // --- Multi-select status chips ---

    public Locator statusChips() {
        return page.locator(".oxd-chip.oxd-multiselect-chips-selected");
    }

    public LeavePage clearAllStatusChips() {
        try {
            statusChips().first().waitFor(new Locator.WaitForOptions().setTimeout(5000));
        } catch (Exception ignored) {
            // No chips initially selected
        }
        while (statusChips().count() > 0) {
            statusChips().first().locator("i").click();
        }
        return this;
    }

    public LeavePage selectLeaveStatus(String status) {
        inputGroupByLabel("Show Leave with Status").locator(".oxd-select-text").click();
        page.locator(".oxd-select-dropdown .oxd-select-option").filter(
                new Locator.FilterOptions().setHasText(exactText(status))).click();
        return this;
    }

    // --- Toggle / Switch / Radios ---

    public Locator includePastEmployeesToggle() {
        return page.locator(".oxd-switch-input");
    }

    public Locator includePastEmployeesCheckbox() {
        return page.locator(".oxd-switch-wrapper input[type='checkbox']");
    }

    public Locator radioOption(String label) {
        return page.locator(".oxd-radio-wrapper").filter(
                new Locator.FilterOptions().setHasText(exactText(label)));
    }

    public LeavePage selectRadioOption(String label) {
        radioOption(label).locator("label").click();
        return this;
    }

    // --- Table, Toast, Dialog ---

    public Locator table() {
        return table;
    }

    public Locator tableHeaderCells() {
        return tableHeaderCells;
    }

    public Locator tableRows() {
        return tableRows;
    }

    public Locator noRecordsSpan() {
        return noRecordsSpan;
    }

    public Locator toast() {
        return toast;
    }

    public Locator toastMessage() {
        return toastMessage;
    }

    public Locator dialogSheet() {
        return dialogSheet;
    }

    public LeavePage confirmDialogIfVisible() {
        try {
            dialogSheet.waitFor(new Locator.WaitForOptions().setTimeout(4000));
            Locator confirmBtn = dialogSheet.getByRole(
                    AriaRole.BUTTON,
                    new Locator.GetByRoleOptions().setName(Pattern.compile("^\\s*(Confirm|Ok|OK)\\s*$")));
            confirmBtn.first().click();
            dialogSheet.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                    .setTimeout(10000));
        } catch (Exception ignored) {
            // Confirmation dialog only appears for certain entitlement/balance flows.
        }
        return this;
    }

    public LeavePage dismissToasts() {
        try {
            Locator closeButtons = page.locator(".oxd-toast-close");
            while (closeButtons.count() > 0 && closeButtons.first().isVisible()) {
                closeButtons.first().click();
            }
        } catch (Exception ignored) {
        }
        return this;
    }

    public LeavePage clickRowAction(int rowIndex, String actionName) {
        Locator row = tableRows.nth(rowIndex);
        Locator directBtn = row.getByRole(AriaRole.BUTTON,
                new Locator.GetByRoleOptions().setName(actionName).setExact(true));
        if (directBtn.count() > 0 && directBtn.first().isVisible()) {
            directBtn.first().click();
        } else {
            row.locator(".oxd-table-cell-actions button.oxd-icon-button").last().click();
            page.locator(".oxd-table-dropdown .oxd-table-dropdown-item, .oxd-dropdown-menu li, ul[role='menu'] li")
                    .filter(new Locator.FilterOptions().setHasText(exactText(actionName)))
                    .first().click();
        }
        return this;
    }

    public boolean hasDirectRowButton(int rowIndex, String buttonName) {
        Locator row = tableRows.nth(rowIndex);
        Locator directBtn = row.getByRole(AriaRole.BUTTON,
                new Locator.GetByRoleOptions().setName(buttonName).setExact(true));
        return directBtn.count() > 0 && directBtn.first().isVisible();
    }
}
