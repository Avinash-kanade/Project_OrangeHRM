package com.orangehrm.base;

import com.microsoft.playwright.Page;
import com.orangehrm.factory.PlaywrightFactory;
import com.orangehrm.listeners.TestListener;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;

/**
 * Base class for all TestNG tests.
 * Manages per-test Playwright Chromium lifecycle and attaches {@link TestListener} for ExtentReports.
 */
@Listeners(TestListener.class)
public abstract class BaseTest {

    @BeforeMethod(alwaysRun = true)
    public void setUp() {
        PlaywrightFactory.initPage();
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        PlaywrightFactory.close();
    }

    protected Page getPage() {
        return PlaywrightFactory.getPage();
    }
}
