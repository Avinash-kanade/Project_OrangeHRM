package com.orangehrm.listeners;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.MediaEntityBuilder;
import com.aventstack.extentreports.Status;
import com.microsoft.playwright.Page;
import com.orangehrm.factory.PlaywrightFactory;
import com.orangehrm.utils.ExtentReportManager;
import com.orangehrm.utils.ScreenshotUtil;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

/**
 * TestNG listener that integrates ExtentReports logging and failure screenshot capture.
 */
public class TestListener implements ITestListener {

    @Override
    public void onStart(ITestContext context) {
        ExtentReportManager.getInstance();
    }

    @Override
    public void onTestStart(ITestResult result) {
        String testName = result.getMethod().getMethodName();
        String description = result.getMethod().getDescription();
        ExtentTest test = ExtentReportManager.createTest(
                testName,
                description == null ? "" : description
        );
        test.assignCategory(result.getTestClass().getRealClass().getSimpleName());
        test.log(Status.INFO, "Starting test: " + testName);
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        ExtentTest test = ExtentReportManager.getTest();
        if (test != null) {
            test.log(Status.PASS, "Test passed: " + result.getMethod().getMethodName());
        }
        ExtentReportManager.removeTest();
    }

    @Override
    public void onTestFailure(ITestResult result) {
        ExtentTest test = ExtentReportManager.getTest();
        if (test != null) {
            test.log(Status.FAIL, "Test failed: " + result.getMethod().getMethodName());
            if (result.getThrowable() != null) {
                test.fail(result.getThrowable());
            }

            Page page = PlaywrightFactory.getPage();
            if (page != null && !page.isClosed()) {
                try {
                    String savedPath = ScreenshotUtil.captureToFile(page, result.getMethod().getMethodName());
                    String base64 = Base64.getEncoder().encodeToString(Files.readAllBytes(Path.of(savedPath)));
                    test.fail(
                            "Failure screenshot (saved at: " + savedPath + ")",
                            MediaEntityBuilder.createScreenCaptureFromBase64String(base64).build()
                    );
                } catch (Exception e) {
                    test.log(Status.WARNING, "Could not capture failure screenshot: " + e.getMessage());
                }
            }
        }
        ExtentReportManager.removeTest();
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        ExtentTest test = ExtentReportManager.getTest();
        if (test == null) {
            test = ExtentReportManager.createTest(
                    result.getMethod().getMethodName(),
                    result.getMethod().getDescription() == null ? "" : result.getMethod().getDescription()
            );
        }
        test.log(Status.SKIP, "Test skipped: " + result.getMethod().getMethodName());
        if (result.getThrowable() != null) {
            test.skip(result.getThrowable());
        }
        ExtentReportManager.removeTest();
    }

    @Override
    public void onFinish(ITestContext context) {
        ExtentReportManager.flush();
    }
}
