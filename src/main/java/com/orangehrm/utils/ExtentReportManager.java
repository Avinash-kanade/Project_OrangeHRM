package com.orangehrm.utils;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import com.orangehrm.config.ConfigReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Thread-safe manager for ExtentReports (Spark HTML report).
 */
public final class ExtentReportManager {

    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private static ExtentReports extentReports;
    private static Path currentReportPath;
    private static final ThreadLocal<ExtentTest> TEST_TL = new ThreadLocal<>();

    private ExtentReportManager() {
    }

    private static Path buildTimestampedReportPath(String configuredPath) {
        Path basePath = Path.of(configuredPath);
        String fileName = basePath.getFileName().toString();
        String timestamp = LocalDateTime.now().format(TIMESTAMP_FORMAT);
        int dotIndex = fileName.lastIndexOf('.');
        String stampedName = (dotIndex > 0)
                ? fileName.substring(0, dotIndex) + "_" + timestamp + fileName.substring(dotIndex)
                : fileName + "_" + timestamp + ".html";
        return basePath.getParent() != null
                ? basePath.getParent().resolve(stampedName)
                : Path.of(stampedName);
    }

    public static synchronized ExtentReports getInstance() {
        if (extentReports == null) {
            String reportPathStr = ConfigReader.get("report.path", "reports/ExtentReport.html");
            currentReportPath = buildTimestampedReportPath(reportPathStr);
            try {
                if (currentReportPath.getParent() != null) {
                    Files.createDirectories(currentReportPath.getParent());
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create report directory: " + currentReportPath.getParent(), e);
            }

            ExtentSparkReporter spark = new ExtentSparkReporter(currentReportPath.toFile());
            spark.config().setTheme(Theme.STANDARD);
            spark.config().setDocumentTitle("OrangeHRM Automation Report");
            spark.config().setReportName("Playwright + Java + TestNG Results");
            spark.config().setEncoding("UTF-8");

            extentReports = new ExtentReports();
            extentReports.attachReporter(spark);
            extentReports.setSystemInfo("Application", "OrangeHRM Demo");
            extentReports.setSystemInfo("Base URL", ConfigReader.get("base.url"));
            extentReports.setSystemInfo("Browser", ConfigReader.get("browser", "chromium"));
            extentReports.setSystemInfo("Headless", ConfigReader.get("headless", "false"));
            extentReports.setSystemInfo("Java Version", System.getProperty("java.version"));
            extentReports.setSystemInfo("OS", System.getProperty("os.name"));
        }
        return extentReports;
    }

    public static ExtentTest createTest(String name, String description) {
        ExtentTest test = getInstance().createTest(name, description);
        TEST_TL.set(test);
        return test;
    }

    public static ExtentTest getTest() {
        return TEST_TL.get();
    }

    public static void removeTest() {
        TEST_TL.remove();
    }

    public static synchronized Path getReportPath() {
        return currentReportPath;
    }

    public static synchronized void flush() {
        if (extentReports != null) {
            extentReports.flush();
            if (currentReportPath != null) {
                System.out.println("ExtentReport saved to: " + currentReportPath.toAbsolutePath());
            }
        }
    }
}
