package app.security;

public interface CurrentUser {
    String login();
    boolean isAdmin();
}
