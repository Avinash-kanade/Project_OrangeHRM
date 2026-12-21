package com.orangehrm.pages;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

public class LoginPage {
    private final Page tab;

    public LoginPage(Page tab) {
        this.tab = tab;
    }

    public void signIn(String user, String pass) {
        tab.getByPlaceholder("Username").fill(user);
        tab.getByPlaceholder("Password").fill(pass);
        tab.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login")).click();
    }
}
