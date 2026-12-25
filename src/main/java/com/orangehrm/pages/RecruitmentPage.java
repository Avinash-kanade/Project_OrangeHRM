package com.orangehrm.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.options.WaitUntilState;
import com.orangehrm.config.ConfigReader;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Page Object for the OrangeHRM Recruitment module
 * (Vacancies, Candidates, Filtering, Candidate Workflow, Deletion, and Validation).
 */
public class RecruitmentPage {
    public static final String CANDIDATES_PATH = "/recruitment/viewCandidates";
    public static final String ADD_CANDIDATE_PATH = "/recruitment/addCandidate";
    public static final String VACANCIES_PATH = "/recruitment/viewJobVacancy";
    public static final String ADD_VACANCY_PATH = "/recruitment/addJobVacancy";

    private static final Pattern JS_REGEX_META = Pattern.compile("[.*+?^${}()|\\[\\]\\\\]");
    private static final Pattern RECORDS_COUNT_PATTERN = Pattern.compile("\\((\\d+)\\)");
    private static final Pattern CANDIDATE_ID_PATTERN = Pattern.compile("/recruitment/addCandidate/(\\d+)");
    private static final Pattern VACANCY_ID_PATTERN = Pattern.compile("/recruitment/addJobVacancy/(\\d+)");

    private final Page tab;

    // Sidebar & Headings
    private final Locator recruitmentMenuLink;
    private final Locator candidatesHeading;
    private final Locator vacanciesHeading;
    private final Locator addCandidateHeading;
    private final Locator addVacancyHeading;
    private final Locator editVacancyHeading;

    // Common buttons & table controls
    private final Locator addButton;
    private final Locator searchButton;
    private final Locator resetButton;
    private final Locator saveButton;
    private final Locator cancelButton;
    private final Locator deleteSelectedButton;
    private final Locator confirmDeleteButton;
    private final Locator cancelDeleteButton;
    private final Locator deleteDialog;
    private final Locator recordsFoundLabel;
    private final Locator tableHeaderCells;
    private final Locator tableRows;
    private final Locator loader;

    // Add/Edit Candidate name fields
    private final Locator firstNameInput;
    private final Locator middleNameInput;
    private final Locator lastNameInput;

    // Candidate profile stage & edit toggle
    private final Locator candidateStatusLabel;
    private final Locator applicationStageHeading;
    private final Locator editSwitch;

    public RecruitmentPage(Page tab) {
        this.tab = tab;

        this.recruitmentMenuLink = tab.getByRole(
                AriaRole.LINK, new Page.GetByRoleOptions().setName("Recruitment").setExact(true));
        this.candidatesHeading = tab.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Candidates"));
        this.vacanciesHeading = tab.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Vacancies"));
        this.addCandidateHeading = tab.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Add Candidate"));
        this.addVacancyHeading = tab.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Add Vacancy"));
        this.editVacancyHeading = tab.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Edit Vacancy"));

        this.addButton = tab.locator("button")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Add\\s*$")));
        this.searchButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search").setExact(true));
        this.resetButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Reset").setExact(true));
        this.saveButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save").setExact(true));
        this.cancelButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cancel").setExact(true));
        this.deleteSelectedButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Delete Selected"));
        this.confirmDeleteButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Yes, Delete"));
        this.cancelDeleteButton = tab.getByRole(
                AriaRole.BUTTON, new Page.GetByRoleOptions().setName("No, Cancel"));
        this.deleteDialog = tab.locator(".oxd-dialog-sheet");

        this.recordsFoundLabel = tab.locator("span.oxd-text--span")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("Record(s)? Found")));
        this.tableHeaderCells = tab.locator(".oxd-table-header .oxd-table-header-cell");
        this.tableRows = tab.locator(".oxd-table-card");
        this.loader = tab.locator(".oxd-form-loader, .oxd-loading-spinner");

        this.firstNameInput = tab.getByPlaceholder("First Name");
        this.middleNameInput = tab.getByPlaceholder("Middle Name");
        this.lastNameInput = tab.getByPlaceholder("Last Name");

        this.candidateStatusLabel = tab.locator(".orangehrm-recruitment-status p");
        this.applicationStageHeading = tab.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Application Stage"));
        this.editSwitch = tab.locator(".oxd-switch-input");
    }

    private static double defaultTimeoutMs() {
        return ConfigReader.getDouble("timeout.ms", 30000);
    }

    public static Pattern exactTextPattern(String text) {
        return exactNormalizedTextPattern(text);
    }

    /**
     * Matches exact text while collapsing consecutive whitespace (OrangeHRM renders
     * two spaces between First Name and Last Name when Middle Name is empty).
     */
    public static Pattern exactNormalizedTextPattern(String text) {
        String normalized = text.trim().replaceAll("\\s+", " ");
        String[] tokens = normalized.split(" ");
        StringBuilder sb = new StringBuilder("^\\s*");
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                sb.append("\\s+");
            }
            sb.append(JS_REGEX_META.matcher(tokens[i]).replaceAll("\\\\$0"));
        }
        sb.append("\\s*$");
        return Pattern.compile(sb.toString());
    }

    private static Predicate<Response> apiGetMatcher(String substring) {
        return r -> r.url().contains(substring)
                && "GET".equals(r.request().method())
                && r.status() == 200;
    }

    public String baseAppUrl() {
        String current = tab.url();
        String sourceUrl = (current != null && current.contains("/web/index.php/"))
                ? current
                : ConfigReader.get("base.url");
        int idx = sourceUrl.indexOf("/web/index.php/");
        return idx >= 0
                ? sourceUrl.substring(0, idx + "/web/index.php".length())
                : sourceUrl.replace("/auth/login", "");
    }

    public void waitForLoaderToDisappear() {
        try {
            tab.waitForTimeout(300);
            loader.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.HIDDEN)
                    .setTimeout(20000));
        } catch (Exception ignored) {
            // Loader may not appear or already disappeared.
        }
    }

    public void dismissToasts() {
        try {
            Locator closeButtons = tab.locator(".oxd-toast-close");
            while (closeButtons.count() > 0 && closeButtons.first().isVisible()) {
                closeButtons.first().click();
            }
        } catch (Exception ignored) {
        }
    }

    // =========================================================================
    // Generic Form Helpers
    // =========================================================================

    public Locator inputGroupByExactLabel(String labelText) {
        Locator exactLabel = tab.locator("label")
                .filter(new Locator.FilterOptions().setHasText(exactTextPattern(labelText)));
        return tab.locator(".oxd-input-group").filter(new Locator.FilterOptions().setHas(exactLabel));
    }

    public Locator inputByExactLabel(String labelText) {
        return inputGroupByExactLabel(labelText).locator("input");
    }

    public Locator textareaByExactLabel(String labelText) {
        return inputGroupByExactLabel(labelText).locator("textarea");
    }

    public Locator selectByExactLabel(String labelText) {
        return inputGroupByExactLabel(labelText).locator(".oxd-select-text");
    }

    public Locator autocompleteByExactLabel(String labelText) {
        return inputGroupByExactLabel(labelText).getByPlaceholder("Type for hints...");
    }

    public List<String> getDropdownOptions(Locator dropdown) {
        dropdown.click();
        Locator options = tab.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        try {
            options.nth(1).waitFor(new Locator.WaitForOptions().setTimeout(6000));
        } catch (Exception ignored) {
            // Dropdown may legitimately contain only one option.
        }
        List<String> texts = options.allInnerTexts().stream().map(String::trim).toList();
        // Close dropdown cleanly
        dropdown.click();
        return texts;
    }

    public String selectFirstNonPlaceholderOption(Locator dropdown) {
        dropdown.click();
        Locator options = tab.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        try {
            options.nth(1).waitFor(new Locator.WaitForOptions().setTimeout(6000));
        } catch (Exception ignored) {
            // Continue and inspect what's available
        }
        int count = options.count();
        for (int i = 0; i < count; i++) {
            String text = options.nth(i).innerText().trim();
            if (!text.isEmpty() && !text.startsWith("--")) {
                options.nth(i).click();
                dropdown.filter(new Locator.FilterOptions().setHasText(exactTextPattern(text))).waitFor();
                return text;
            }
        }
        dropdown.click();
        throw new IllegalStateException("No selectable options found in dropdown.");
    }

    public String selectAlternateOption(Locator dropdown, String currentOption) {
        dropdown.click();
        Locator options = tab.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        try {
            options.nth(1).waitFor(new Locator.WaitForOptions().setTimeout(6000));
        } catch (Exception ignored) {
        }
        int count = options.count();
        for (int i = 0; i < count; i++) {
            String text = options.nth(i).innerText().trim();
            if (!text.isEmpty() && !text.startsWith("--") && !text.equals(currentOption)) {
                options.nth(i).click();
                dropdown.filter(new Locator.FilterOptions().setHasText(exactTextPattern(text))).waitFor();
                return text;
            }
        }
        dropdown.click();
        return null;
    }

    public void selectDropdownOption(Locator dropdown, String optionText) {
        dropdown.click();
        Locator options = tab.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        try {
            options.nth(1).waitFor(new Locator.WaitForOptions().setTimeout(5000));
        } catch (Exception ignored) {
        }
        options.filter(new Locator.FilterOptions().setHasText(exactTextPattern(optionText))).first().click();
        dropdown.filter(new Locator.FilterOptions().setHasText(exactTextPattern(optionText))).waitFor();
    }

    /**
     * Selects a Hiring Manager in the Candidates filter dropdown.
     * OrangeHRM's autocomplete (Add Vacancy) includes middle names, whereas the Candidates
     * Hiring Manager filter dropdown omits them (showing only First Last).
     */
    public String selectHiringManagerOption(Locator dropdown, String fullName) {
        dropdown.click();
        Locator options = tab.locator(".oxd-select-dropdown .oxd-select-option");
        options.first().waitFor();
        try {
            options.nth(1).waitFor(new Locator.WaitForOptions().setTimeout(5000));
        } catch (Exception ignored) {
        }

        String normalized = fullName.trim().replaceAll("\\s+", " ");
        Locator exactMatch = options.filter(new Locator.FilterOptions().setHasText(exactTextPattern(normalized)));
        if (exactMatch.count() > 0) {
            String selected = exactMatch.first().innerText().trim();
            exactMatch.first().click();
            dropdown.filter(new Locator.FilterOptions().setHasText(exactTextPattern(selected))).waitFor();
            return selected;
        }

        String[] tokens = normalized.split(" ");
        if (tokens.length >= 3) {
            String firstLast = tokens[0] + " " + tokens[tokens.length - 1];
            Locator shortMatch = options.filter(new Locator.FilterOptions().setHasText(exactTextPattern(firstLast)));
            if (shortMatch.count() > 0) {
                String selected = shortMatch.first().innerText().trim();
                shortMatch.first().click();
                dropdown.filter(new Locator.FilterOptions().setHasText(exactTextPattern(selected))).waitFor();
                return selected;
            }
        }

        List<String> available = options.allInnerTexts().stream().map(String::trim).toList();
        dropdown.click();
        throw new IllegalStateException(
                "Hiring Manager '" + fullName + "' not found in dropdown. Available options: " + available);
    }

    public String selectAutocompleteHint(Locator input, String hintText) {
        return selectAutocompleteHintExcluding(input, hintText, null);
    }

    public String selectAutocompleteHintExcluding(Locator input, String hintText, String excludedText) {
        double timeoutMs = defaultTimeoutMs();
        input.click();
        input.fill(hintText);
        tab.waitForFunction(
                "() => { const opts = Array.from(document.querySelectorAll('.oxd-autocomplete-option')); "
                        + "return opts.some(o => { const t = o.innerText.trim(); "
                        + "return t.length > 0 && !t.includes('Searching') && !t.includes('No Records Found'); }); }",
                null,
                new Page.WaitForFunctionOptions().setTimeout(timeoutMs));
        Locator options = tab.locator(".oxd-autocomplete-option");
        int count = options.count();
        String fallback = null;
        int fallbackIdx = -1;
        for (int i = 0; i < count; i++) {
            String text = options.nth(i).innerText().trim();
            if (text.isEmpty() || text.contains("Searching") || text.contains("No Records Found")) {
                continue;
            }
            if (excludedText == null || !text.equalsIgnoreCase(excludedText)) {
                options.nth(i).click();
                return text;
            }
            if (fallback == null) {
                fallback = text;
                fallbackIdx = i;
            }
        }
        if (fallbackIdx >= 0) {
            options.nth(fallbackIdx).click();
            return fallback;
        }
        throw new IllegalStateException("No autocomplete suggestion found for hint: " + hintText);
    }

    // =========================================================================
    // Navigation
    // =========================================================================

    public void navigateFromMenu() {
        recruitmentMenuLink.click();
        waitForLoaderToDisappear();
    }

    public void navigateToPath(String path) {
        String targetUrl = baseAppUrl() + path;
        String apiSubstring = null;
        if (CANDIDATES_PATH.equals(path)) {
            apiSubstring = "/api/v2/recruitment/candidates";
        } else if (VACANCIES_PATH.equals(path)) {
            apiSubstring = "/api/v2/recruitment/vacancies";
        }

        Page.NavigateOptions navOptions = new Page.NavigateOptions()
                .setWaitUntil(WaitUntilState.DOMCONTENTLOADED);
        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                if (apiSubstring != null) {
                    try {
                        tab.waitForResponse(
                                apiGetMatcher(apiSubstring),
                                new Page.WaitForResponseOptions().setTimeout(defaultTimeoutMs()),
                                () -> tab.navigate(targetUrl, navOptions));
                    } catch (Exception e) {
                        if (tab.url().startsWith("chrome-error://")) {
                            throw e;
                        }
                        // Redirected (e.g., unauthorized ESS user) or cached response.
                    }
                } else {
                    tab.navigate(targetUrl, navOptions);
                }
                if (tab.url().startsWith("chrome-error://")) {
                    throw new IllegalStateException("Navigation landed on error page: " + tab.url());
                }
                break;
            } catch (RuntimeException e) {
                if (attempt == maxAttempts) {
                    throw e;
                }
                tab.waitForTimeout(1000);
            }
        }
        waitForLoaderToDisappear();
    }

    public void navigateToCandidates() {
        navigateToPath(CANDIDATES_PATH);
    }

    public void navigateToVacancies() {
        navigateToPath(VACANCIES_PATH);
    }

    public void openTopbarLink(String linkName) {
        tab.locator(".oxd-topbar-body-nav-tab-item")
                .filter(new Locator.FilterOptions().setHasText(exactTextPattern(linkName)))
                .click();
        waitForLoaderToDisappear();
    }

    // =========================================================================
    // Headings & Common Controls
    // =========================================================================

    public Locator getRecruitmentMenuLink() {
        return recruitmentMenuLink;
    }

    public Locator getCandidatesHeading() {
        return candidatesHeading;
    }

    public Locator getVacanciesHeading() {
        return vacanciesHeading;
    }

    public Locator getAddCandidateHeading() {
        return addCandidateHeading;
    }

    public Locator getAddVacancyHeading() {
        return addVacancyHeading;
    }

    public Locator getEditVacancyHeading() {
        return editVacancyHeading;
    }

    public Locator getAddButton() {
        return addButton;
    }

    public Locator getSaveButton() {
        return saveButton;
    }

    public Locator getCancelButton() {
        return cancelButton;
    }

    public Locator getSearchButton() {
        return searchButton;
    }

    public Locator getResetButton() {
        return resetButton;
    }

    public Locator getDeleteSelectedButton() {
        return deleteSelectedButton;
    }

    public Locator getDeleteDialog() {
        return deleteDialog;
    }

    public Locator getRecordsFoundLabel() {
        return recordsFoundLabel;
    }

    public int getRecordsFoundCount() {
        recordsFoundLabel.waitFor();
        String text = recordsFoundLabel.innerText().trim();
        if (text.contains("No Records Found")) {
            return 0;
        }
        Matcher matcher = RECORDS_COUNT_PATTERN.matcher(text);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        throw new IllegalStateException("Unexpected records count text: " + text);
    }

    public List<String> getTableHeaderTexts() {
        waitForLoaderToDisappear();
        tableHeaderCells.first().waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        return tableHeaderCells.allInnerTexts().stream().map(String::trim).toList();
    }

    public Locator getTableRows() {
        return tableRows;
    }

    public String getCellText(Locator row, int columnIndex) {
        return row.locator(".oxd-table-cell").nth(columnIndex).innerText().trim();
    }

    public List<String> getColumnValues(int columnIndex) {
        return tableRows.locator(".oxd-table-cell:nth-child(" + (columnIndex + 1) + ")")
                .allInnerTexts().stream().map(String::trim).toList();
    }

    public void clickAdd() {
        addButton.click();
        waitForLoaderToDisappear();
    }

    public void clickSave() {
        saveButton.click();
    }

    public void clickCancel() {
        cancelButton.click();
        waitForLoaderToDisappear();
    }

    public void clickSearch() {
        String apiSubstring = tab.url().contains(VACANCIES_PATH)
                ? "/api/v2/recruitment/vacancies"
                : "/api/v2/recruitment/candidates";
        try {
            tab.waitForResponse(
                    apiGetMatcher(apiSubstring),
                    new Page.WaitForResponseOptions().setTimeout(defaultTimeoutMs()),
                    searchButton::click);
        } catch (Exception ignored) {
            // Validation-only or cached response
        }
        waitForLoaderToDisappear();
        tab.waitForTimeout(250);
    }

    public void clickReset() {
        String apiSubstring = tab.url().contains(VACANCIES_PATH)
                ? "/api/v2/recruitment/vacancies"
                : "/api/v2/recruitment/candidates";
        try {
            tab.waitForResponse(
                    apiGetMatcher(apiSubstring),
                    new Page.WaitForResponseOptions().setTimeout(defaultTimeoutMs()),
                    resetButton::click);
        } catch (Exception ignored) {
            // Fallback if no API call triggered
        }
        waitForLoaderToDisappear();
        tab.waitForTimeout(250);
    }

    public void selectRowCheckbox(Locator row) {
        row.locator(".oxd-checkbox-wrapper").click();
    }

    public void clickTrashForRow(Locator row) {
        row.locator("button:has(i.bi-trash)").click();
    }

    public void clickConfirmDelete() {
        confirmDeleteButton.click();
    }

    public void clickCancelDelete() {
        cancelDeleteButton.click();
    }

    // =========================================================================
    // Vacancy Helpers
    // =========================================================================

    public void enterVacancyName(String name) {
        inputByExactLabel("Vacancy Name").fill(name);
    }

    public Locator getVacancyNameInput() {
        return inputByExactLabel("Vacancy Name");
    }

    public Locator getVacancyJobTitleDropdown() {
        return selectByExactLabel("Job Title");
    }

    public Locator getHiringManagerAutocomplete() {
        return autocompleteByExactLabel("Hiring Manager");
    }

    public Locator getActiveSwitchInput() {
        return tab.locator(".orangehrm-card-container .oxd-switch-input").first();
    }

    public Locator getActiveSwitchCheckbox() {
        return tab.locator(".orangehrm-card-container input[type='checkbox']").first();
    }

    public void setVacancyActive(boolean active) {
        Locator checkbox = getActiveSwitchCheckbox();
        if (checkbox.isChecked() != active) {
            getActiveSwitchInput().click();
        }
    }

    public String createVacancy(String vacancyName, String jobTitle, String hiringManagerHint, boolean active) {
        navigateToVacancies();
        clickAdd();
        addVacancyHeading.waitFor();
        enterVacancyName(vacancyName);
        if (jobTitle == null) {
            selectFirstNonPlaceholderOption(getVacancyJobTitleDropdown());
        } else {
            selectDropdownOption(getVacancyJobTitleDropdown(), jobTitle);
        }
        String selectedManager = selectAutocompleteHint(getHiringManagerAutocomplete(), hiringManagerHint);
        setVacancyActive(active);
        clickSave();
        tab.waitForURL(Pattern.compile(".*/recruitment/addJobVacancy/\\d+"),
                new Page.WaitForURLOptions().setTimeout(defaultTimeoutMs()));
        editVacancyHeading.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        waitForLoaderToDisappear();
        return selectedManager;
    }

    public String extractVacancyIdFromUrl() {
        Matcher m = VACANCY_ID_PATTERN.matcher(tab.url());
        return m.find() ? m.group(1) : null;
    }

    public Locator getVacancyRowByName(String vacancyName) {
        Locator nameCell = tab.locator("div.oxd-table-cell:nth-child(2)")
                .filter(new Locator.FilterOptions().setHasText(exactNormalizedTextPattern(vacancyName)));
        return tableRows.filter(new Locator.FilterOptions().setHas(nameCell));
    }

    public void filterVacanciesByVacancyName(String vacancyName) {
        selectDropdownOption(selectByExactLabel("Vacancy"), vacancyName);
        clickSearch();
    }

    public void editVacancyByName(String vacancyName) {
        Locator row = getVacancyRowByName(vacancyName);
        row.locator("button:has(i.bi-pencil-fill)").click();
        waitForLoaderToDisappear();
        editVacancyHeading.waitFor();
    }

    // =========================================================================
    // Candidate Helpers
    // =========================================================================

    public Locator getFirstNameInput() {
        return firstNameInput;
    }

    public Locator getMiddleNameInput() {
        return middleNameInput;
    }

    public Locator getLastNameInput() {
        return lastNameInput;
    }

    public Locator getEmailInput() {
        return inputByExactLabel("Email");
    }

    public Locator getVacancyDropdown() {
        return selectByExactLabel("Vacancy");
    }

    public Locator getJobTitleFilterDropdown() {
        return selectByExactLabel("Job Title");
    }

    public Locator getHiringManagerFilterDropdown() {
        return selectByExactLabel("Hiring Manager");
    }

    public Locator getStatusFilterDropdown() {
        return selectByExactLabel("Status");
    }

    public Locator getCandidateNameFilterInput() {
        return autocompleteByExactLabel("Candidate Name");
    }

    public void fillCandidateForm(String firstName, String middleName, String lastName,
                                  String vacancyName, String email) {
        if (firstName != null) {
            firstNameInput.fill(firstName);
        }
        if (middleName != null) {
            middleNameInput.fill(middleName);
        }
        if (lastName != null) {
            lastNameInput.fill(lastName);
        }
        if (vacancyName != null && !vacancyName.isEmpty()) {
            selectDropdownOption(getVacancyDropdown(), vacancyName);
        }
        if (email != null) {
            getEmailInput().fill(email);
        }
    }

    /**
     * Creates a candidate and returns the candidate numeric ID extracted from the redirected profile URL.
     */
    public String createCandidate(String firstName, String middleName, String lastName,
                                  String vacancyName, String email) {
        navigateToCandidates();
        clickAdd();
        addCandidateHeading.waitFor();
        fillCandidateForm(firstName, middleName, lastName, vacancyName, email);
        clickSave();
        tab.waitForURL(Pattern.compile(".*/recruitment/addCandidate/\\d+"),
                new Page.WaitForURLOptions().setWaitUntil(WaitUntilState.COMMIT).setTimeout(defaultTimeoutMs()));
        applicationStageHeading.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        waitForLoaderToDisappear();
        return extractCandidateIdFromUrl();
    }

    public String extractCandidateIdFromUrl() {
        Matcher m = CANDIDATE_ID_PATTERN.matcher(tab.url());
        return m.find() ? m.group(1) : null;
    }

    public void openCandidateById(String candidateId) {
        navigateToPath(ADD_CANDIDATE_PATH + "/" + candidateId);
        applicationStageHeading.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        waitForLoaderToDisappear();
    }

    public Locator getCandidateRowByName(String fullName) {
        Locator nameCell = tab.locator("div.oxd-table-cell:nth-child(3)")
                .filter(new Locator.FilterOptions().setHasText(exactNormalizedTextPattern(fullName)));
        return tableRows.filter(new Locator.FilterOptions().setHas(nameCell));
    }

    public Locator getApplicationStageHeading() {
        return applicationStageHeading;
    }

    public void filterCandidatesByName(String hintAndFullName) {
        selectAutocompleteHint(getCandidateNameFilterInput(), hintAndFullName);
        clickSearch();
    }

    public void viewCandidateByName(String fullName) {
        getCandidateRowByName(fullName).locator("button:has(i.bi-eye-fill)").click();
        waitForLoaderToDisappear();
        applicationStageHeading.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
    }

    public String getCurrentCandidateStatus() {
        candidateStatusLabel.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        String raw = candidateStatusLabel.innerText().trim();
        return raw.replaceFirst("^Status:\\s*", "").trim();
    }

    public Locator getCandidateStatusLabel() {
        return candidateStatusLabel;
    }

    public Locator getEditSwitch() {
        return editSwitch;
    }

    public void clearAndFill(Locator input, String value) {
        input.click();
        input.press("Control+A");
        input.press("Backspace");
        if (value != null && !value.isEmpty()) {
            input.fill(value);
        }
    }

    public void enableCandidateEditMode() {
        editSwitch.first().click();
        waitForLoaderToDisappear();
        saveButton.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
    }

    // =========================================================================
    // Candidate Workflow Actions
    // =========================================================================

    public Locator getWorkflowButton(String label) {
        return tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(label).setExact(true));
    }

    public void performSimpleWorkflowAction(String actionButtonName, String notes) {
        getWorkflowButton(actionButtonName).click();
        waitForLoaderToDisappear();
        if (notes != null && !notes.isEmpty()) {
            Locator notesArea = textareaByExactLabel("Notes");
            if (notesArea.count() > 0 && notesArea.first().isVisible()) {
                notesArea.first().fill(notes);
            }
        }
        clickSave();
        getToastMatching(Pattern.compile("Successfully (Updated|Saved)"))
                .waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        waitForLoaderToDisappear();
        candidateStatusLabel.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
    }

    public void openScheduleInterviewForm() {
        getWorkflowButton("Schedule Interview").click();
        waitForLoaderToDisappear();
        inputByExactLabel("Interview Title").waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
    }

    public String formatValidInterviewDate() {
        Locator dateInput = inputByExactLabel("Date");
        String placeholder = dateInput.getAttribute("placeholder");
        LocalDate futureDate = LocalDate.now().plusDays(3);
        if (placeholder != null && placeholder.toLowerCase().contains("dd-mm-yyyy")) {
            return futureDate.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        }
        if (placeholder != null && placeholder.toLowerCase().contains("dd-mm")) {
            return futureDate.format(DateTimeFormatter.ofPattern("yyyy-dd-MM"));
        }
        return futureDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }

    public void scheduleInterview(String title, String interviewerHint, String dateOverride) {
        openScheduleInterviewForm();
        inputByExactLabel("Interview Title").fill(title);
        selectAutocompleteHint(autocompleteByExactLabel("Interviewer"), interviewerHint);
        String dateValue = (dateOverride != null) ? dateOverride : formatValidInterviewDate();
        inputByExactLabel("Date").fill(dateValue);
        clickSave();
        getToastMatching(Pattern.compile("Successfully (Updated|Saved)"))
                .waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
        waitForLoaderToDisappear();
        candidateStatusLabel.waitFor(new Locator.WaitForOptions().setTimeout(defaultTimeoutMs()));
    }

    // =========================================================================
    // Feedback & Validation
    // =========================================================================

    public Locator getToastMessage(String expectedText) {
        return tab.locator(".oxd-toast").filter(new Locator.FilterOptions().setHasText(expectedText));
    }

    public Locator getToastMatching(Pattern pattern) {
        return tab.locator(".oxd-toast").filter(new Locator.FilterOptions().setHasText(pattern));
    }

    public Locator getRequiredFieldErrors() {
        return tab.locator(".oxd-input-field-error-message")
                .filter(new Locator.FilterOptions().setHasText("Required"));
    }

    public Locator getFieldErrorMessage(String errorText) {
        return tab.locator(".oxd-input-field-error-message")
                .filter(new Locator.FilterOptions().setHasText(errorText));
    }

    public Locator getFieldErrorInsideGroup(String labelText, String errorText) {
        return inputGroupByExactLabel(labelText)
                .locator(".oxd-input-field-error-message")
                .filter(new Locator.FilterOptions().setHasText(errorText));
    }
}
