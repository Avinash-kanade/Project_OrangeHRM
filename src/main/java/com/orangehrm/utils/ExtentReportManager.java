package com.orangehrm.utils;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import com.orangehrm.config.ConfigReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Thread-safe manager for ExtentReports (Spark HTML report).
 */
public final class ExtentReportManager {

    private static ExtentReports extentReports;
    private static final ThreadLocal<ExtentTest> TEST_TL = new ThreadLocal<>();

    private ExtentReportManager() {
    }

    public static synchronized ExtentReports getInstance() {
        if (extentReports == null) {
            String reportPathStr = ConfigReader.get("report.path", "reports/ExtentReport.html");
            Path reportPath = Path.of(reportPathStr);
            try {
                if (reportPath.getParent() != null) {
                    Files.createDirectories(reportPath.getParent());
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create report directory: " + reportPath.getParent(), e);
            }

            ExtentSparkReporter spark = new ExtentSparkReporter(reportPath.toFile());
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

    public static synchronized void flush() {
        if (extentReports != null) {
            extentReports.flush();
        }
    }
}
