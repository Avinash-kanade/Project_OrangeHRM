package com.orangehrm.utils;

import com.microsoft.playwright.Page;
import com.orangehrm.config.ConfigReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

/**
 * Utility for capturing Playwright screenshots as files or Base64 strings for ExtentReports.
 */
public final class ScreenshotUtil {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private ScreenshotUtil() {
    }

    public static String captureToFile(Page page, String testName) {
        String dir = ConfigReader.get("screenshot.dir", "screenshots");
        String safeName = testName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String fileName = safeName + "_" + LocalDateTime.now().format(TIMESTAMP_FORMAT) + ".png";
        Path outputPath = Path.of(dir, fileName);

        try {
            Files.createDirectories(outputPath.getParent());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create screenshot directory: " + outputPath.getParent(), e);
        }

        page.screenshot(new Page.ScreenshotOptions()
                .setPath(outputPath)
                .setFullPage(true));

        return outputPath.toAbsolutePath().toString();
    }

    public static String captureBase64(Page page) {
        byte[] bytes = page.screenshot(new Page.ScreenshotOptions().setFullPage(true));
        return Base64.getEncoder().encodeToString(bytes);
    }
}
