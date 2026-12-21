package com.orangehrm.base;

import com.microsoft.playwright.*;
import org.testng.annotations.*;

public class BaseTest {
    protected Playwright pwEngine;
    protected Browser hrmBrowser;
    protected BrowserContext sessionCtx;
    protected Page activeTab;

    @BeforeMethod
    public void initSession() {
        pwEngine = Playwright.create();
        hrmBrowser = pwEngine.chromium().launch(new BrowserType.LaunchOptions().setHeadless(false));
        sessionCtx = hrmBrowser.newContext();
        activeTab = sessionCtx.newPage();
        activeTab.navigate("https://opensource-demo.orangehrmlive.com/");
    }

    @AfterMethod
    public void tearDownSession() {
        if (sessionCtx != null) sessionCtx.close();
        if (hrmBrowser != null) hrmBrowser.close();
        if (pwEngine != null) pwEngine.close();
    }
}
