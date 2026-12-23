package com.orangehrm.factory;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.options.WaitUntilState;
import com.orangehrm.config.ConfigReader;

/**
 * Thread-safe Playwright factory managing Chromium browser lifecycle per thread.
 */
public final class PlaywrightFactory {

    private static final int MAX_NAV_ATTEMPTS = 2;

    private static final ThreadLocal<Playwright> PLAYWRIGHT_TL = new ThreadLocal<>();
    private static final ThreadLocal<Browser> BROWSER_TL = new ThreadLocal<>();
    private static final ThreadLocal<BrowserContext> CONTEXT_TL = new ThreadLocal<>();
    private static final ThreadLocal<Page> PAGE_TL = new ThreadLocal<>();

    private PlaywrightFactory() {
    }

    public static Page initPage() {
        String browserName = ConfigReader.get("browser", "chromium").toLowerCase();
        if (!"chromium".equals(browserName)) {
            throw new IllegalArgumentException(
                    "Unsupported browser '" + browserName + "'. Only 'chromium' is configured right now.");
        }

        boolean headless = ConfigReader.getBoolean("headless", false);
        double slowMo = ConfigReader.getDouble("slow.mo", 0);
        double timeoutMs = ConfigReader.getDouble("timeout.ms", 30000);
        double navTimeoutMs = ConfigReader.getDouble("navigation.timeout.ms", Math.max(timeoutMs, 120000));
        int width = ConfigReader.getInt("viewport.width", 1920);
        int height = ConfigReader.getInt("viewport.height", 1080);
        String baseUrl = ConfigReader.get("base.url");

        Playwright playwright = Playwright.create();
        PLAYWRIGHT_TL.set(playwright);

        BrowserType.LaunchOptions launchOptions = new BrowserType.LaunchOptions()
                .setHeadless(headless)
                .setSlowMo(slowMo);

        Browser browser = playwright.chromium().launch(launchOptions);
        BROWSER_TL.set(browser);

        Browser.NewContextOptions contextOptions = new Browser.NewContextOptions()
                .setViewportSize(width, height);

        BrowserContext context = browser.newContext(contextOptions);
        context.setDefaultTimeout(timeoutMs);
        context.setDefaultNavigationTimeout(navTimeoutMs);
        CONTEXT_TL.set(context);

        Page page = context.newPage();
        PAGE_TL.set(page);

        Page.NavigateOptions navOptions = new Page.NavigateOptions()
                .setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
                .setTimeout(navTimeoutMs);
        for (int attempt = 1; attempt <= MAX_NAV_ATTEMPTS; attempt++) {
            try {
                page.navigate(baseUrl, navOptions);
                break;
            } catch (TimeoutError e) {
                if (attempt == MAX_NAV_ATTEMPTS) {
                    throw e;
                }
                System.err.println("Initial navigation to " + baseUrl
                        + " timed out (attempt " + attempt + "/" + MAX_NAV_ATTEMPTS
                        + "); retrying...");
            }
        }
        return page;
    }

    public static Page getPage() {
        return PAGE_TL.get();
    }

    public static BrowserContext getContext() {
        return CONTEXT_TL.get();
    }

    public static void close() {
        try {
            Page page = PAGE_TL.get();
            if (page != null && !page.isClosed()) {
                page.close();
            }
            BrowserContext context = CONTEXT_TL.get();
            if (context != null) {
                context.close();
            }
            Browser browser = BROWSER_TL.get();
            if (browser != null) {
                browser.close();
            }
            Playwright playwright = PLAYWRIGHT_TL.get();
            if (playwright != null) {
                playwright.close();
            }
        } finally {
            PAGE_TL.remove();
            CONTEXT_TL.remove();
            BROWSER_TL.remove();
            PLAYWRIGHT_TL.remove();
        }
    }
}
