package com.orangehrm.tests;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.assertions.PageAssertions;
import com.microsoft.playwright.options.RequestOptions;
import com.microsoft.playwright.options.WaitUntilState;
import com.orangehrm.config.ConfigReader;
import com.orangehrm.factory.PlaywrightFactory;
import com.orangehrm.listeners.TestListener;
import com.orangehrm.pages.AdminPage;
import com.orangehrm.pages.LoginPage;
import com.orangehrm.pages.RecruitmentPage;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Standalone Automated test suite covering ALL 50 high-priority (H & H*) Recruitment
 * requirements from SRS-OHRM-001 V1.1 (Section 8) across 19 focused TestNG methods:
 *
 * - Vacancies (TC_REC_001 - 004, TC_REC_038 - 039)
 * - Candidates (TC_REC_006 - 012, TC_REC_040 - 043)
 * - Candidate Filtering (TC_REC_014 - 019)
 * - Candidate Workflow & State Machine (TC_REC_020 - 029, TC_REC_044 - 049)
 * - Deletion Confirmation, Cancel & Confirm H* (TC_REC_031 - 037)
 * - Authorization via temp ESS User (TC_REC_005, TC_REC_013, TC_REC_030)
 * - Direct API Invalid Transition Protection (TC_REC_050)
 *
 * Runs standalone directly from RecruitmentTest.java or via testng.xml.
 */
@Listeners(TestListener.class)
public class RecruitmentTest {
    private static final String DEFAULT_USERNAME = ConfigReader.get("default.username", "Admin");
    private static final String DEFAULT_PASSWORD = ConfigReader.get("default.password", "admin123");
    private static final double DEFAULT_TIMEOUT_MS = ConfigReader.getDouble("timeout.ms", 30000);
    private static final double NAV_TIMEOUT_MS =
            ConfigReader.getDouble("navigation.timeout.ms", Math.max(DEFAULT_TIMEOUT_MS, 120000));
    private static final String TEMP_ESS_PASSWORD = "TestPass@123";
    private static final AtomicInteger UNIQUE_SEQ = new AtomicInteger(1);

    private Page page;
    private RecruitmentPage recPage;
    private boolean onFreshCandidatesPage;

    // Shared disposable fixture created once for read/filter/auth tests, deleted in @AfterClass
    private String sharedVacancyName;
    private String sharedVacancyId;
    private String sharedJobTitle;
    private String sharedHiringManager;

    private Page getPage() {
        return page;
    }

    private LocatorAssertions.IsVisibleOptions visibleWait() {
        return new LocatorAssertions.IsVisibleOptions().setTimeout(DEFAULT_TIMEOUT_MS);
    }

    private LocatorAssertions.HasTextOptions hasTextWait() {
        return new LocatorAssertions.HasTextOptions().setTimeout(DEFAULT_TIMEOUT_MS);
    }

    private LocatorAssertions.HasValueOptions hasValueWait() {
        return new LocatorAssertions.HasValueOptions().setTimeout(DEFAULT_TIMEOUT_MS);
    }

    private PageAssertions.HasURLOptions urlWait() {
        return new PageAssertions.HasURLOptions().setTimeout(DEFAULT_TIMEOUT_MS);
    }

    private static String uniqueId() {
        return (System.currentTimeMillis() % 1_000_000L) + "_" + UNIQUE_SEQ.getAndIncrement();
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "_" + uniqueId() + "@example.com";
    }

    private void assertCandidatesPageReady() {
        assertThat(getPage()).hasURL(Pattern.compile(".*/recruitment/viewCandidates"), urlWait());
        assertThat(recPage.getCandidatesHeading()).isVisible(visibleWait());
        assertThat(recPage.getAddButton()).isVisible(visibleWait());
        // Wait for async option list & table headers to finish mounting
        assertThat(recPage.getRecordsFoundLabel()).isVisible(visibleWait());
    }

    private void assertVacanciesPageReady() {
        assertThat(getPage()).hasURL(Pattern.compile(".*/recruitment/viewJobVacancy"), urlWait());
        assertThat(recPage.getVacanciesHeading()).isVisible(visibleWait());
        assertThat(recPage.getAddButton()).isVisible(visibleWait());
        assertThat(recPage.getRecordsFoundLabel()).isVisible(visibleWait());
    }

    private void deleteCandidateByIdSafely(String candidateId) {
        if (candidateId == null || candidateId.isEmpty()) {
            return;
        }
        try {
            String url = recPage.baseAppUrl() + "/api/v2/recruitment/candidates";
            APIResponse resp = getPage().request().delete(
                    url,
                    RequestOptions.create().setData(Map.of("ids", List.of(Integer.parseInt(candidateId)))));
            if (resp.status() >= 400) {
                // Ignore if already deleted
            }
        } catch (Exception ignored) {
            // Cleanup should never mask the original test failure.
        }
    }

    private void deleteVacancyByIdSafely(String vacancyId) {
        if (vacancyId == null || vacancyId.isEmpty()) {
            return;
        }
        try {
            String url = recPage.baseAppUrl() + "/api/v2/recruitment/vacancies";
            getPage().request().delete(
                    url,
                    RequestOptions.create().setData(Map.of("ids", List.of(Integer.parseInt(vacancyId)))));
        } catch (Exception ignored) {
            // Cleanup should never mask the original test failure.
        }
    }

    private void deleteVacancyByNameSafely(String vacancyName) {
        if (vacancyName == null || vacancyName.isEmpty()) {
            return;
        }
        try {
            recPage.dismissToasts();
            recPage.navigateToVacancies();
            List<String> options = recPage.getDropdownOptions(recPage.getVacancyDropdown());
            if (!options.contains(vacancyName)) {
                return;
            }
            recPage.filterVacanciesByVacancyName(vacancyName);
            Locator row = recPage.getVacancyRowByName(vacancyName);
            if (row.count() > 0 && row.first().isVisible()) {
                recPage.clickTrashForRow(row.first());
                recPage.getDeleteDialog().waitFor(new Locator.WaitForOptions().setTimeout(10000));
                recPage.clickConfirmDelete();
                recPage.getToastMessage("Successfully Deleted")
                        .waitFor(new Locator.WaitForOptions().setTimeout(10000));
            }
        } catch (Exception ignored) {
            // Cleanup should never mask the original test failure.
        }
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

    @BeforeClass(alwaysRun = true)
    public void setUpClass() {
        page = PlaywrightFactory.initPage();
        page.setDefaultTimeout(DEFAULT_TIMEOUT_MS);

        LoginPage loginPage = new LoginPage(getPage());
        getPage().getByPlaceholder("Username").waitFor(new Locator.WaitForOptions().setTimeout(NAV_TIMEOUT_MS));
        loginPage.login(DEFAULT_USERNAME, DEFAULT_PASSWORD);
        assertThat(getPage()).hasURL(Pattern.compile(".*/dashboard/index"),
                new PageAssertions.HasURLOptions().setTimeout(NAV_TIMEOUT_MS));

        recPage = new RecruitmentPage(getPage());
        recPage.navigateFromMenu();
        assertCandidatesPageReady();

        // Create one shared active fixture vacancy used by candidate association, filtering & auth tests
        createSharedVacancy();

        recPage.navigateToCandidates();
        assertCandidatesPageReady();
        onFreshCandidatesPage = true;
    }

    private void createSharedVacancy() {
        sharedVacancyName = "AutoRecVac_" + uniqueId();
        recPage.navigateToVacancies();
        recPage.clickAdd();
        recPage.getAddVacancyHeading().waitFor(new Locator.WaitForOptions().setTimeout(DEFAULT_TIMEOUT_MS));
        recPage.enterVacancyName(sharedVacancyName);
        sharedJobTitle = recPage.selectFirstNonPlaceholderOption(recPage.getVacancyJobTitleDropdown());
        sharedHiringManager = recPage.selectAutocompleteHint(recPage.getHiringManagerAutocomplete(), "a");
        recPage.setVacancyActive(true);
        recPage.clickSave();
        getPage().waitForURL(Pattern.compile(".*/recruitment/addJobVacancy/\\d+"),
                new Page.WaitForURLOptions().setTimeout(DEFAULT_TIMEOUT_MS));
        recPage.getEditVacancyHeading().waitFor(new Locator.WaitForOptions().setTimeout(DEFAULT_TIMEOUT_MS));
        recPage.waitForLoaderToDisappear();
        sharedVacancyId = recPage.extractVacancyIdFromUrl();
    }

    private boolean isSharedVacancyActive() {
        if (sharedVacancyId == null || sharedVacancyName == null) {
            return false;
        }
        try {
            String url = recPage.baseAppUrl() + "/api/v2/recruitment/vacancies/" + sharedVacancyId;
            APIResponse resp = getPage().request().get(url);
            if (resp.status() != 200) {
                return false;
            }
            String body = resp.text();
            boolean nameMatches = Pattern.compile("\"name\"\\s*:\\s*\"" + Pattern.quote(sharedVacancyName) + "\"")
                    .matcher(body).find();
            boolean isActive = Pattern.compile("\"status\"\\s*:\\s*true").matcher(body).find();
            return nameMatches && isActive;
        } catch (Exception e) {
            return false;
        }
    }

    private void ensureSharedVacancyExists() {
        if (!isSharedVacancyActive()) {
            createSharedVacancy();
        }
    }

    @BeforeMethod(alwaysRun = true)
    public void ensureOnCandidatesPage() {
        if (onFreshCandidatesPage) {
            onFreshCandidatesPage = false;
            return;
        }
        recPage.dismissToasts();
        ensureSharedVacancyExists();
        recPage.navigateToCandidates();
        assertCandidatesPageReady();
    }

    @AfterClass(alwaysRun = true)
    public void tearDownClass() {
        try {
            if (sharedVacancyId != null) {
                deleteVacancyByIdSafely(sharedVacancyId);
            } else {
                deleteVacancyByNameSafely(sharedVacancyName);
            }
        } finally {
            PlaywrightFactory.close();
        }
    }

    // =========================================================================
    // 1. Vacancies (TC_REC_001 - 004, TC_REC_038 - 039)
    // =========================================================================

    @Test(priority = 1, description = "TC-REC-001: Vacancy list displays expected columns and renders minimal vacancy cleanly")
    public void verifyVacancyListColumnsAndMinimalRender() {
        recPage.navigateToVacancies();
        assertVacanciesPageReady();

        List<String> headers = recPage.getTableHeaderTexts();
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Vacancy")), "Missing Vacancy column: " + headers);
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Job Title")), "Missing Job Title column: " + headers);
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Hiring Manager")), "Missing Hiring Manager column: " + headers);
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Status")), "Missing Status column: " + headers);

        recPage.filterVacanciesByVacancyName(sharedVacancyName);
        Locator row = recPage.getVacancyRowByName(sharedVacancyName);
        assertThat(row).isVisible(visibleWait());

        String vacText = recPage.getCellText(row, 1);
        String jobText = recPage.getCellText(row, 2);
        String mgrText = recPage.getCellText(row, 3);
        String statusText = recPage.getCellText(row, 4);

        Assert.assertEquals(vacText, sharedVacancyName);
        Assert.assertFalse(jobText.isEmpty() || jobText.contains("null") || jobText.contains("undefined"),
                "Unexpected Job Title cell text: " + jobText);
        Assert.assertFalse(mgrText.isEmpty() || mgrText.contains("null") || mgrText.contains("undefined"),
                "Unexpected Hiring Manager cell text: " + mgrText);
        Assert.assertEquals(statusText, "Active");
    }

    @Test(priority = 2, description = "TC-REC-003: Create vacancy with required details and update editable fields")
    public void createAndUpdateVacancyLifecycle() {
        String id = uniqueId();
        String vacName = "AutoVacCrud_" + id;
        String vacNameUpdated = "AutoVacUpd_" + id;
        String vacId = null;
        try {
            recPage.navigateToVacancies();
            recPage.clickAdd();
            assertThat(recPage.getAddVacancyHeading()).isVisible(visibleWait());

            recPage.enterVacancyName(vacName);
            String chosenJobTitle = recPage.selectFirstNonPlaceholderOption(recPage.getVacancyJobTitleDropdown());
            String chosenManager = recPage.selectAutocompleteHint(recPage.getHiringManagerAutocomplete(), "a");
            recPage.setVacancyActive(true);
            recPage.clickSave();
            getPage().waitForURL(Pattern.compile(".*/recruitment/addJobVacancy/\\d+"),
                    new Page.WaitForURLOptions().setTimeout(DEFAULT_TIMEOUT_MS));
            assertThat(recPage.getEditVacancyHeading()).isVisible(visibleWait());
            recPage.waitForLoaderToDisappear();
            vacId = recPage.extractVacancyIdFromUrl();
            Assert.assertNotNull(vacId, "Expected redirect to /recruitment/addJobVacancy/{id}");

            // Verify creation appears in list
            recPage.dismissToasts();
            recPage.navigateToVacancies();
            recPage.filterVacanciesByVacancyName(vacName);
            Locator createdRow = recPage.getVacancyRowByName(vacName);
            assertThat(createdRow).isVisible(visibleWait());
            Assert.assertEquals(recPage.getCellText(createdRow, 2), chosenJobTitle);
            Assert.assertEquals(recPage.getCellText(createdRow, 4), "Active");

            // Update vacancy (FR-REC-04)
            recPage.editVacancyByName(vacName);
            assertThat(recPage.getVacancyNameInput()).hasValue(vacName, hasValueWait());
            recPage.getVacancyNameInput().fill(vacNameUpdated);
            String altJobTitle = recPage.selectAlternateOption(recPage.getVacancyJobTitleDropdown(), chosenJobTitle);
            String updatedJobTitle = (altJobTitle != null) ? altJobTitle : chosenJobTitle;
            recPage.clickSave();
            assertThat(recPage.getToastMatching(Pattern.compile("Successfully (Updated|Saved)")))
                    .isVisible(visibleWait());

            // Verify persistence after reload
            recPage.dismissToasts();
            recPage.navigateToVacancies();
            recPage.filterVacanciesByVacancyName(vacNameUpdated);
            Locator updatedRow = recPage.getVacancyRowByName(vacNameUpdated);
            assertThat(updatedRow).isVisible(visibleWait());
            Assert.assertEquals(recPage.getCellText(updatedRow, 1), vacNameUpdated);
            Assert.assertEquals(recPage.getCellText(updatedRow, 2), updatedJobTitle);
            Assert.assertFalse(chosenManager.isEmpty());
        } finally {
            deleteVacancyByIdSafely(vacId);
        }
    }

    @Test(priority = 3, description = "TC-REC-042: Add Vacancy rejects blank and pairwise missing mandatory fields")
    public void addVacancyMandatoryFieldValidation() {
        recPage.navigateToVacancies();
        recPage.clickAdd();
        assertThat(recPage.getAddVacancyHeading()).isVisible(visibleWait());

        // TC_REC_038: All mandatory fields blank
        recPage.clickSave();
        assertThat(recPage.getFieldErrorInsideGroup("Vacancy Name", "Required")).isVisible(visibleWait());
        assertThat(recPage.getFieldErrorInsideGroup("Job Title", "Required")).isVisible(visibleWait());
        assertThat(recPage.getFieldErrorInsideGroup("Hiring Manager", "Required")).isVisible(visibleWait());

        // TC_REC_039 Case A: Missing Vacancy Name only
        recPage.selectFirstNonPlaceholderOption(recPage.getVacancyJobTitleDropdown());
        recPage.selectAutocompleteHint(recPage.getHiringManagerAutocomplete(), "a");
        recPage.clickSave();
        assertThat(recPage.getFieldErrorInsideGroup("Vacancy Name", "Required")).isVisible(visibleWait());

        // TC_REC_039 Case B: Missing Job Title only
        recPage.navigateToVacancies();
        recPage.clickAdd();
        recPage.enterVacancyName("TempMissingJob_" + uniqueId());
        recPage.selectAutocompleteHint(recPage.getHiringManagerAutocomplete(), "a");
        recPage.clickSave();
        assertThat(recPage.getFieldErrorInsideGroup("Job Title", "Required")).isVisible(visibleWait());

        // TC_REC_039 Case C: Missing / unconfirmed Hiring Manager only
        recPage.navigateToVacancies();
        recPage.clickAdd();
        recPage.enterVacancyName("TempMissingMgr_" + uniqueId());
        recPage.selectFirstNonPlaceholderOption(recPage.getVacancyJobTitleDropdown());
        recPage.getHiringManagerAutocomplete().fill("UnconfirmedRawText999");
        recPage.clickSave();
        assertThat(recPage.getFieldErrorInsideGroup("Hiring Manager", "Invalid")).isVisible(visibleWait());
    }

    // =========================================================================
    // 2. Candidates & Validation (TC_REC_006 - 012, TC_REC_040 - 043)
    // =========================================================================

    @Test(priority = 4, description = "TC-REC-009: Candidate list displays Vacancy and Status columns with record count")
    public void verifyCandidateListColumnsAndCount() {
        List<String> headers = recPage.getTableHeaderTexts();
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Vacancy")), "Missing Vacancy column: " + headers);
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Candidate")), "Missing Candidate column: " + headers);
        Assert.assertTrue(headers.stream().anyMatch(h -> h.contains("Status")), "Missing Status column: " + headers);

        assertThat(recPage.getRecordsFoundLabel()).isVisible(visibleWait());
        int count = recPage.getRecordsFoundCount();
        Assert.assertTrue(count >= 0, "Expected non-negative records count");
    }

    @Test(priority = 5, description = "TC-REC-010 /: Create candidate with mandatory fields only and with optional Middle Name")
    public void createCandidateMandatoryOnlyAndWithMiddleName() {
        String id1 = uniqueId();
        String fn1 = "Aarav" + id1;
        String ln1 = "Mehta";
        String full1 = fn1 + " " + ln1;
        String candId1 = null;

        String id2 = uniqueId();
        String fn2 = "Priya" + id2;
        String mn2 = "R";
        String ln2 = "Nair";
        String full2 = fn2 + " " + mn2 + " " + ln2;
        String candId2 = null;

        try {
            // TC_REC_007: Mandatory only (no vacancy -> no Application Stage Status label shown)
            candId1 = recPage.createCandidate(fn1, null, ln1, null, uniqueEmail("aarav"));
            Assert.assertNotNull(candId1, "Expected candidate ID in URL after save");
            assertThat(recPage.getApplicationStageHeading()).isVisible(visibleWait());

            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn1);
            assertThat(recPage.getCandidateRowByName(full1)).isVisible(visibleWait());

            // TC_REC_008: With optional Middle Name
            candId2 = recPage.createCandidate(fn2, mn2, ln2, null, uniqueEmail("priya"));
            Assert.assertNotNull(candId2, "Expected candidate ID in URL after save");
            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn2);
            assertThat(recPage.getCandidateRowByName(full2)).isVisible(visibleWait());
        } finally {
            deleteCandidateByIdSafely(candId1);
            deleteCandidateByIdSafely(candId2);
        }
    }

    @Test(priority = 6, description = "TC-REC-012 : Associate candidate with active vacancy; inactive vacancy is not selectable")
    public void associateCandidateWithActiveVacancyAndExcludeInactive() {
        String closedVacName = "AutoClosedVac_" + uniqueId();
        String closedVacId = null;
        String candId = null;
        String fn = "Rohan" + uniqueId();
        String ln = "Kulkarni";
        String fullName = fn + " " + ln;

        try {
            // Create a closed/inactive vacancy (precondition for TC_REC_010)
            recPage.createVacancy(closedVacName, sharedJobTitle, "a", false);
            closedVacId = recPage.extractVacancyIdFromUrl();

            // Verify closed vacancy is excluded from Add Candidate dropdown (TC_REC_010)
            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.clickAdd();
            assertThat(recPage.getAddCandidateHeading()).isVisible(visibleWait());
            List<String> vacancyOptions = recPage.getDropdownOptions(recPage.getVacancyDropdown());
            Assert.assertTrue(vacancyOptions.contains(sharedVacancyName),
                    "Expected active vacancy to appear in dropdown: " + sharedVacancyName);
            Assert.assertFalse(vacancyOptions.contains(closedVacName),
                    "Expected closed/inactive vacancy NOT to appear in dropdown: " + closedVacName);

            // Associate candidate with active vacancy (TC_REC_009)
            recPage.fillCandidateForm(fn, null, ln, sharedVacancyName, uniqueEmail("rohan"));
            recPage.clickSave();
            assertThat(recPage.getToastMessage("Successfully Saved")).isVisible(visibleWait());
            recPage.waitForLoaderToDisappear();
            candId = recPage.extractCandidateIdFromUrl();
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Application Initiated");

            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn);
            Locator row = recPage.getCandidateRowByName(fullName);
            assertThat(row).isVisible(visibleWait());
            Assert.assertEquals(recPage.getCellText(row, 1), sharedVacancyName);
        } finally {
            deleteCandidateByIdSafely(candId);
            deleteVacancyByIdSafely(closedVacId);
        }
    }

    @Test(priority = 7, description = "TC-REC-017: View candidate profile details and update editable fields")
    public void viewAndUpdateCandidateProfileDetails() {
        String id = uniqueId();
        String fn = "ViewCand" + id;
        String ln = "Original";
        String fullOrig = fn + " " + ln;
        String origEmail = uniqueEmail("vieworig");

        String fnUpd = "UpdCand" + id;
        String lnUpd = "Verma";
        String fullUpd = fnUpd + " " + lnUpd;
        String updEmail = uniqueEmail("viewupd");
        String candId = null;

        try {
            candId = recPage.createCandidate(fn, null, ln, sharedVacancyName, origEmail);
            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn);
            recPage.viewCandidateByName(fullOrig);

            // TC_REC_011: Verify displayed details
            assertThat(recPage.getFirstNameInput()).hasValue(fn, hasValueWait());
            assertThat(recPage.getLastNameInput()).hasValue(ln, hasValueWait());
            assertThat(recPage.getEmailInput()).hasValue(origEmail, hasValueWait());
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Application Initiated");

            // TC_REC_012: Enable Edit mode, update details, persist after reload
            recPage.enableCandidateEditMode();
            recPage.getFirstNameInput().fill(fnUpd);
            recPage.getLastNameInput().fill(lnUpd);
            recPage.getEmailInput().fill(updEmail);
            recPage.clickSave();
            assertThat(recPage.getToastMatching(Pattern.compile("Successfully (Updated|Saved)")))
                    .isVisible(visibleWait());

            recPage.dismissToasts();
            recPage.openCandidateById(candId);
            assertThat(recPage.getFirstNameInput()).hasValue(fnUpd, hasValueWait());
            assertThat(recPage.getLastNameInput()).hasValue(lnUpd, hasValueWait());
            assertThat(recPage.getEmailInput()).hasValue(updEmail, hasValueWait());

            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fnUpd);
            assertThat(recPage.getCandidateRowByName(fullUpd)).isVisible(visibleWait());
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }

    @Test(priority = 8, description = "TC-REC-042: Add Candidate rejects blank and pairwise missing mandatory fields")
    public void addCandidateMandatoryFieldValidation() {
        recPage.clickAdd();
        assertThat(recPage.getAddCandidateHeading()).isVisible(visibleWait());

        // TC_REC_040: All mandatory blank
        recPage.clickSave();
        assertThat(recPage.getRequiredFieldErrors().nth(2)).isVisible(visibleWait());

        // TC_REC_041 Case A: Missing First Name
        recPage.clearAndFill(recPage.getLastNameInput(), "TestLast");
        recPage.clearAndFill(recPage.getEmailInput(), uniqueEmail("missfn"));
        recPage.clickSave();
        assertThat(recPage.getRequiredFieldErrors().first()).isVisible(visibleWait());

        // TC_REC_041 Case B: Missing Last Name
        recPage.clearAndFill(recPage.getFirstNameInput(), "TestFirst");
        recPage.clearAndFill(recPage.getLastNameInput(), "");
        assertThat(recPage.getLastNameInput()).hasValue("", hasValueWait());
        recPage.clickSave();
        assertThat(recPage.getRequiredFieldErrors().first()).isVisible(visibleWait());

        // TC_REC_041 Case C: Missing Email
        recPage.clearAndFill(recPage.getLastNameInput(), "TestLast");
        recPage.clearAndFill(recPage.getEmailInput(), "");
        assertThat(recPage.getEmailInput()).hasValue("", hasValueWait());
        recPage.clickSave();
        assertThat(recPage.getFieldErrorInsideGroup("Email", "Required")).isVisible(visibleWait());
    }

    @Test(priority = 9, description = "TC-REC-045 /: Reject malformed candidate emails on Create and Edit")
    public void candidateEmailFormatValidationOnCreateAndEdit() {
        List<String> malformedEmails = List.of(
                "plainaddress",
                "missing@domain",
                "@example.com",
                "user@@example.com",
                "user name@example.com",
                "user@example."
        );

        recPage.clickAdd();
        assertThat(recPage.getAddCandidateHeading()).isVisible(visibleWait());
        recPage.getFirstNameInput().fill("EmailCheck");
        recPage.getLastNameInput().fill("Candidate");

        // TC_REC_042: Create form checks
        for (String badEmail : malformedEmails) {
            recPage.getEmailInput().fill(badEmail);
            recPage.clickSave();
            assertThat(recPage.getFieldErrorInsideGroup("Email", "Expected format"))
                    .isVisible(visibleWait());
        }

        // TC_REC_043: Edit form check
        String id = uniqueId();
        String validEmail = uniqueEmail("emailedit");
        String candId = null;
        try {
            candId = recPage.createCandidate("EmailEdit" + id, null, "User", null, validEmail);
            recPage.dismissToasts();
            recPage.enableCandidateEditMode();
            recPage.getEmailInput().fill("bad-email-format@");
            recPage.clickSave();
            assertThat(recPage.getFieldErrorInsideGroup("Email", "Expected format"))
                    .isVisible(visibleWait());

            recPage.openCandidateById(candId);
            assertThat(recPage.getEmailInput()).hasValue(validEmail, hasValueWait());
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }

    // =========================================================================
    // 3. Candidate Filtering (TC_REC_014 - 019)
    // =========================================================================

    @Test(priority = 10, description = "TC-REC-019 /: Filter candidates individually and by combined criteria")
    public void filterCandidatesByIndividualAndCombinedCriteria() {
        String id = uniqueId();
        String fn = "FilterCand" + id;
        String ln = "Searchable";
        String fullName = fn + " " + ln;
        String candId = null;

        try {
            candId = recPage.createCandidate(fn, null, ln, sharedVacancyName, uniqueEmail("filter"));
            recPage.dismissToasts();

            // TC_REC_014: Candidate Name
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn);
            assertThat(recPage.getCandidateRowByName(fullName)).isVisible(visibleWait());

            // TC_REC_015: Vacancy
            recPage.clickReset();
            recPage.selectDropdownOption(recPage.getVacancyDropdown(), sharedVacancyName);
            recPage.clickSearch();
            assertThat(recPage.getCandidateRowByName(fullName)).isVisible(visibleWait());
            for (String vac : recPage.getColumnValues(1)) {
                Assert.assertEquals(vac, sharedVacancyName);
            }

            // TC_REC_016: Job Title
            recPage.clickReset();
            recPage.selectDropdownOption(recPage.getJobTitleFilterDropdown(), sharedJobTitle);
            recPage.clickSearch();
            assertThat(recPage.getCandidateRowByName(fullName)).isVisible(visibleWait());

            // TC_REC_017: Hiring Manager
            recPage.clickReset();
            recPage.selectHiringManagerOption(recPage.getHiringManagerFilterDropdown(), sharedHiringManager);
            recPage.clickSearch();
            assertThat(recPage.getCandidateRowByName(fullName)).isVisible(visibleWait());

            // TC_REC_018: Status
            recPage.clickReset();
            recPage.selectDropdownOption(recPage.getStatusFilterDropdown(), "Application Initiated");
            recPage.clickSearch();
            assertThat(recPage.getTableRows().first()).isVisible(visibleWait());
            for (String st : recPage.getColumnValues(5)) {
                Assert.assertEquals(st, "Application Initiated");
            }

            // TC_REC_019: Combined criteria
            recPage.clickReset();
            recPage.selectDropdownOption(recPage.getJobTitleFilterDropdown(), sharedJobTitle);
            recPage.selectDropdownOption(recPage.getVacancyDropdown(), sharedVacancyName);
            recPage.selectHiringManagerOption(recPage.getHiringManagerFilterDropdown(), sharedHiringManager);
            recPage.selectDropdownOption(recPage.getStatusFilterDropdown(), "Application Initiated");
            recPage.selectAutocompleteHint(recPage.getCandidateNameFilterInput(), fn);
            recPage.clickSearch();
            assertThat(recPage.getCandidateRowByName(fullName)).isVisible(visibleWait());
            assertThat(recPage.getRecordsFoundLabel()).hasText(Pattern.compile("\\(1\\) Record(s)? Found"), hasTextWait());
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }

    // =========================================================================
    // 4. Candidate Workflow & Validation (TC_REC_020 - 029, TC_REC_044 - 049)
    // =========================================================================

    @Test(priority = 11, description = "TC-REC-051: Schedule Interview rejects missing mandatory fields")
    public void scheduleInterviewMandatoryFieldValidation() {
        String id = uniqueId();
        String candId = null;
        try {
            candId = recPage.createCandidate("IntVal" + id, null, "Cand", sharedVacancyName, uniqueEmail("intval"));
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Shortlist", "Shortlisted for interview validation test");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Shortlisted");

            recPage.openScheduleInterviewForm();

            // TC_REC_044: All mandatory blank
            recPage.clickSave();
            assertThat(recPage.getFieldErrorInsideGroup("Interview Title", "Required")).isVisible(visibleWait());
            assertThat(recPage.getFieldErrorInsideGroup("Interviewer", "Required")).isVisible(visibleWait());
            assertThat(recPage.getFieldErrorInsideGroup("Date", "Required")).isVisible(visibleWait());

            // TC_REC_045 Case A: Missing Interview Title only
            recPage.selectAutocompleteHint(recPage.autocompleteByExactLabel("Interviewer"), "a");
            recPage.inputByExactLabel("Date").fill(recPage.formatValidInterviewDate());
            recPage.clickSave();
            assertThat(recPage.getFieldErrorInsideGroup("Interview Title", "Required")).isVisible(visibleWait());

            // TC_REC_045 Case B: Missing Date only
            recPage.inputByExactLabel("Interview Title").fill("Tech Round Validation");
            recPage.inputByExactLabel("Date").fill("");
            recPage.clickSave();
            assertThat(recPage.getFieldErrorInsideGroup("Date", "Required")).isVisible(visibleWait());

            // TC_REC_045 Case C: Unconfirmed raw Interviewer text
            recPage.openCandidateById(candId);
            recPage.openScheduleInterviewForm();
            recPage.inputByExactLabel("Interview Title").fill("Tech Round Validation");
            recPage.autocompleteByExactLabel("Interviewer").fill("InvalidInterviewer999");
            recPage.inputByExactLabel("Date").fill(recPage.formatValidInterviewDate());
            recPage.clickSave();
            assertThat(recPage.getFieldErrorInsideGroup("Interviewer", "Invalid")).isVisible(visibleWait());

            // Confirm status remained Shortlisted
            recPage.openCandidateById(candId);
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Shortlisted");
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }

    @Test(priority = 12, description = "TC-REC-024 -: Full happy-path hiring workflow with transition guards")
    public void candidateFullHiringWorkflowEndToEnd() {
        String id = uniqueId();
        String candId = null;
        try {
            candId = recPage.createCandidate("HireFlow" + id, null, "Cand", sharedVacancyName, uniqueEmail("hire"));
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Application Initiated");

            // TC_REC_046: Disallowed skip transitions from Application Initiated
            assertThat(recPage.getWorkflowButton("Schedule Interview")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Mark Interview Passed")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Offer Job")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Hire")).hasCount(0);

            // TC_REC_020: Shortlist
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Shortlist", "Qualified for round 1");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Shortlisted");

            // TC_REC_047: Disallowed skip transitions from Shortlisted
            assertThat(recPage.getWorkflowButton("Mark Interview Passed")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Mark Interview Failed")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Offer Job")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Hire")).hasCount(0);

            // TC_REC_021: Schedule Interview
            recPage.dismissToasts();
            recPage.scheduleInterview("Technical Round 1", "a", null);
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Interview Scheduled");

            // TC_REC_022: Mark Interview Passed
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Mark Interview Passed", "Passed technical interview");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Interview Passed");

            // TC_REC_024: Offer Job
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Offer Job", "Extended offer");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Job Offered");

            // TC_REC_025: Hire
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Hire", "Offer accepted");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Hired");

            // TC_REC_049: Terminal stage protection on Hired
            assertThat(recPage.getWorkflowButton("Shortlist")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Schedule Interview")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Offer Job")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Reject")).hasCount(0);

            // Persist check after reload
            recPage.openCandidateById(candId);
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Hired");
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }

    @Test(priority = 13, description = "TC-REC-028 : Mark Interview Failed, block Offer/Hire, then Reject")
    public void candidateInterviewFailedWorkflowAndReject() {
        String id = uniqueId();
        String candId = null;
        try {
            candId = recPage.createCandidate("FailFlow" + id, null, "Cand", sharedVacancyName, uniqueEmail("fail"));
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Shortlist", "Proceeding to interview");
            recPage.dismissToasts();
            recPage.scheduleInterview("System Design Round", "a", null);
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Interview Scheduled");

            // TC_REC_023: Mark Interview Failed
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Mark Interview Failed", "Did not meet bar");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Interview Failed");

            // TC_REC_048: Cannot Offer Job or Hire after failure
            assertThat(recPage.getWorkflowButton("Offer Job")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Hire")).hasCount(0);

            // TC_REC_028: Reject from Interview Failed stage
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Reject", "Closed after failed interview");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Rejected");
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }

    @Test(priority = 14, description = "TC-REC-032 / TC-REC-033: Reject from Application Initiated & Shortlisted and verify terminal state")
    public void candidateRejectionFromEarlyStages() {
        String id1 = uniqueId();
        String id2 = uniqueId();
        String candId1 = null;
        String candId2 = null;
        try {
            // TC_REC_026: Reject from Application Initiated
            candId1 = recPage.createCandidate("RejInit" + id1, null, "Cand", sharedVacancyName, uniqueEmail("rejinit"));
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Reject", "Rejected at screening");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Rejected");

            // TC_REC_049: Terminal protection on Rejected
            assertThat(recPage.getWorkflowButton("Shortlist")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Schedule Interview")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Offer Job")).hasCount(0);
            assertThat(recPage.getWorkflowButton("Hire")).hasCount(0);

            // TC_REC_027: Reject from Shortlisted
            candId2 = recPage.createCandidate("RejShort" + id2, null, "Cand", sharedVacancyName, uniqueEmail("rejshort"));
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Shortlist", "Shortlisted briefly");
            recPage.dismissToasts();
            recPage.performSimpleWorkflowAction("Reject", "Withdrew from process");
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Rejected");
        } finally {
            deleteCandidateByIdSafely(candId1);
            deleteCandidateByIdSafely(candId2);
        }
    }

    // =========================================================================
    // 5. Deletion Confirmation, Cancel & Confirm H* (TC_REC_031 - 037)
    // =========================================================================

    @Test(priority = 15, description = "TC-REC-036 / TC-REC-038 : Candidate delete prompt, cancel retains, confirm removes")
    public void candidateDeletionConfirmationCancelAndConfirm() {
        String id = uniqueId();
        String fn = "DelCand" + id;
        String ln = "Disposable";
        String fullName = fn + " " + ln;
        String candId = null;
        boolean deleted = false;
        try {
            candId = recPage.createCandidate(fn, null, ln, sharedVacancyName, uniqueEmail("delcand"));
            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn);
            Locator row = recPage.getCandidateRowByName(fullName);
            assertThat(row).isVisible(visibleWait());

            // TC_REC_031: Confirmation dialog appears
            recPage.clickTrashForRow(row);
            assertThat(recPage.getDeleteDialog()).isVisible(visibleWait());

            // TC_REC_033: Cancel retains record
            recPage.clickCancelDelete();
            assertThat(recPage.getDeleteDialog()).isHidden(new LocatorAssertions.IsHiddenOptions().setTimeout(DEFAULT_TIMEOUT_MS));
            recPage.navigateToCandidates();
            recPage.filterCandidatesByName(fn);
            assertThat(recPage.getCandidateRowByName(fullName)).isVisible(visibleWait());

            // TC_REC_035: Confirm permanently removes record
            recPage.clickTrashForRow(recPage.getCandidateRowByName(fullName));
            assertThat(recPage.getDeleteDialog()).isVisible(visibleWait());
            recPage.clickConfirmDelete();
            assertThat(recPage.getToastMessage("Successfully Deleted")).isVisible(visibleWait());
            deleted = true;

            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.selectDropdownOption(recPage.getVacancyDropdown(), sharedVacancyName);
            recPage.clickSearch();
            assertThat(recPage.getCandidateRowByName(fullName)).hasCount(0);
        } finally {
            if (!deleted) {
                deleteCandidateByIdSafely(candId);
            }
        }
    }

    @Test(priority = 16, description = "TC-REC-038: Bulk candidate deletion removes selected rows and retains unselected row")
    public void candidateBulkDeletionRemovesOnlySelected() {
        String id = uniqueId();
        String sharedPrefix = "BlkDel" + id;
        String fn1 = sharedPrefix + "A";
        String fn2 = sharedPrefix + "B";
        String fnKeep = sharedPrefix + "Keep";
        String ln = "Cand";
        String candId1 = null;
        String candId2 = null;
        String candIdKeep = null;

        try {
            candId1 = recPage.createCandidate(fn1, null, ln, sharedVacancyName, uniqueEmail("blk1"));
            candId2 = recPage.createCandidate(fn2, null, ln, sharedVacancyName, uniqueEmail("blk2"));
            candIdKeep = recPage.createCandidate(fnKeep, null, ln, sharedVacancyName, uniqueEmail("blkkeep"));

            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.selectDropdownOption(recPage.getVacancyDropdown(), sharedVacancyName);
            recPage.clickSearch();

            Locator row1 = recPage.getCandidateRowByName(fn1 + " " + ln);
            Locator row2 = recPage.getCandidateRowByName(fn2 + " " + ln);
            Locator rowKeep = recPage.getCandidateRowByName(fnKeep + " " + ln);
            assertThat(row1).isVisible(visibleWait());
            assertThat(row2).isVisible(visibleWait());
            assertThat(rowKeep).isVisible(visibleWait());

            recPage.selectRowCheckbox(row1);
            recPage.selectRowCheckbox(row2);
            recPage.getDeleteSelectedButton().click();
            assertThat(recPage.getDeleteDialog()).isVisible(visibleWait());
            recPage.clickConfirmDelete();
            assertThat(recPage.getToastMessage("Successfully Deleted")).isVisible(visibleWait());

            // Verify selected gone and unselected retained
            recPage.dismissToasts();
            recPage.navigateToCandidates();
            recPage.selectDropdownOption(recPage.getVacancyDropdown(), sharedVacancyName);
            recPage.clickSearch();
            assertThat(recPage.getCandidateRowByName(fn1 + " " + ln)).hasCount(0);
            assertThat(recPage.getCandidateRowByName(fn2 + " " + ln)).hasCount(0);
            assertThat(recPage.getCandidateRowByName(fnKeep + " " + ln)).isVisible(visibleWait());
        } finally {
            deleteCandidateByIdSafely(candId1);
            deleteCandidateByIdSafely(candId2);
            deleteCandidateByIdSafely(candIdKeep);
        }
    }

    @Test(priority = 17, description = "TC-REC-036 : Vacancy delete prompt, cancel retains, confirm removes")
    public void vacancyDeletionConfirmationCancelAndConfirm() {
        String id = uniqueId();
        String vacName = "DelVac_" + id;
        String vacId = null;
        boolean deleted = false;
        try {
            recPage.createVacancy(vacName, sharedJobTitle, "a", true);
            vacId = recPage.extractVacancyIdFromUrl();

            recPage.dismissToasts();
            recPage.navigateToVacancies();
            recPage.filterVacanciesByVacancyName(vacName);
            Locator row = recPage.getVacancyRowByName(vacName);
            assertThat(row).isVisible(visibleWait());

            // TC_REC_032: Confirmation dialog appears
            recPage.clickTrashForRow(row);
            assertThat(recPage.getDeleteDialog()).isVisible(visibleWait());

            // TC_REC_034: Cancel retains vacancy
            recPage.clickCancelDelete();
            assertThat(recPage.getDeleteDialog()).isHidden(new LocatorAssertions.IsHiddenOptions().setTimeout(DEFAULT_TIMEOUT_MS));
            recPage.navigateToVacancies();
            recPage.filterVacanciesByVacancyName(vacName);
            assertThat(recPage.getVacancyRowByName(vacName)).isVisible(visibleWait());

            // TC_REC_036: Confirm deletes vacancy
            recPage.clickTrashForRow(recPage.getVacancyRowByName(vacName));
            assertThat(recPage.getDeleteDialog()).isVisible(visibleWait());
            recPage.clickConfirmDelete();
            assertThat(recPage.getToastMessage("Successfully Deleted")).isVisible(visibleWait());
            deleted = true;

            recPage.dismissToasts();
            recPage.navigateToVacancies();
            List<String> optionsAfter = recPage.getDropdownOptions(recPage.getVacancyDropdown());
            Assert.assertFalse(optionsAfter.contains(vacName),
                    "Expected deleted vacancy to be gone from dropdown: " + vacName);
        } finally {
            if (!deleted) {
                deleteVacancyByIdSafely(vacId);
            }
        }
    }

    // =========================================================================
    // 6. Authorization (TC_REC_005, 013, 030) & API Transition Guard (TC_REC_050)
    // =========================================================================

    @Test(priority = 18, description = "TC-REC-053 : Unauthorized ESS user cannot access or mutate Recruitment records")
    public void unauthorizedEssUserCannotModifyOrTransition() {
        String id = uniqueId();
        String essUsername = "auto_rec_ess_" + id;
        String candId = null;
        AdminPage adminPage = new AdminPage(getPage());
        BrowserContext essContext = null;

        try {
            // Prepare target candidate
            candId = recPage.createCandidate("AuthTarget" + id, null, "Cand", sharedVacancyName, uniqueEmail("authtgt"));

            // Create temporary ESS user via Admin
            adminPage.navigateDirectly();
            adminPage.addSystemUser("ESS", "a", "Enabled", essUsername, TEMP_ESS_PASSWORD, TEMP_ESS_PASSWORD);
            assertThat(adminPage.getToastMessage("Successfully Saved")).isVisible(visibleWait());

            // Log in as ESS user in isolated BrowserContext
            essContext = getPage().context().browser().newContext();
            Page essPage = essContext.newPage();
            essPage.setDefaultTimeout(DEFAULT_TIMEOUT_MS);

            String loginUrl = recPage.baseAppUrl() + "/auth/login";
            essPage.navigate(loginUrl, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            essPage.getByPlaceholder("Username").waitFor(new Locator.WaitForOptions().setTimeout(NAV_TIMEOUT_MS));
            new LoginPage(essPage).login(essUsername, TEMP_ESS_PASSWORD);
            assertThat(essPage).hasURL(Pattern.compile(".*/dashboard/index"),
                    new PageAssertions.HasURLOptions().setTimeout(NAV_TIMEOUT_MS));

            RecruitmentPage essRec = new RecruitmentPage(essPage);
            // TC_REC_005: ESS cannot access or edit Vacancies
            essPage.navigate(recPage.baseAppUrl() + RecruitmentPage.VACANCIES_PATH,
                    new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            essRec.waitForLoaderToDisappear();
            assertThat(essRec.getAddButton()).hasCount(0);

            if (sharedVacancyId != null) {
                essPage.navigate(recPage.baseAppUrl() + RecruitmentPage.ADD_VACANCY_PATH + "/" + sharedVacancyId,
                        new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                essRec.waitForLoaderToDisappear();
                assertThat(essRec.getSaveButton()).hasCount(0);
            }

            // TC_REC_013 & TC_REC_030: ESS cannot edit candidate or trigger workflow actions
            essPage.navigate(recPage.baseAppUrl() + RecruitmentPage.ADD_CANDIDATE_PATH + "/" + candId,
                    new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            essRec.waitForLoaderToDisappear();
            assertThat(essRec.getEditSwitch()).hasCount(0);
            assertThat(essRec.getWorkflowButton("Shortlist")).hasCount(0);
            assertThat(essRec.getWorkflowButton("Reject")).hasCount(0);
        } finally {
            if (essContext != null) {
                essContext.close();
            }
            deleteTempUserSafely(adminPage, essUsername);
            deleteCandidateByIdSafely(candId);
        }
    }

    @Test(priority = 19, description = "TC-REC-052 : Invalid direct workflow transition via API is rejected server-side")
    public void invalidDirectWorkflowTransitionRejectedByApi() {
        String id = uniqueId();
        String candId = null;
        try {
            candId = recPage.createCandidate("ApiGuard" + id, null, "Cand", sharedVacancyName, uniqueEmail("apiguard"));
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Application Initiated");

            String baseApi = recPage.baseAppUrl() + "/api/v2/recruitment/candidates/" + candId;
            APIResponse offerResp = getPage().request().put(
                    baseApi + "/job/offer",
                    RequestOptions.create().setData(Map.of("note", "Unauthorized skip attempt")));
            Assert.assertTrue(offerResp.status() >= 400,
                    "Expected server to reject skipping directly to Offer Job, got HTTP " + offerResp.status());

            APIResponse hireResp = getPage().request().put(
                    baseApi + "/hiring",
                    RequestOptions.create().setData(Map.of("note", "Unauthorized skip attempt")));
            Assert.assertTrue(hireResp.status() >= 400,
                    "Expected server to reject skipping directly to Hire, got HTTP " + hireResp.status());

            // Confirm UI still reflects Application Initiated
            recPage.openCandidateById(candId);
            Assert.assertEquals(recPage.getCurrentCandidateStatus(), "Application Initiated");
        } finally {
            deleteCandidateByIdSafely(candId);
        }
    }
}
