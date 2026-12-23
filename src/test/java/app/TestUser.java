package app;

import app.security.CurrentUser;

public record TestUser(String login, boolean isAdmin) implements CurrentUser {
    public static final TestUser ADMIN = new TestUser("admin", true);
}
