package utils;

import models.AppUser;

public class Session {

    private static AppUser currentUser;

    public static void setCurrentUser(AppUser user) {
        currentUser = user;
    }

    public static AppUser getCurrentUser() {
        return currentUser;
    }

    public static int getUserId() {
        return currentUser == null ? 0 : currentUser.getId();
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static boolean isAdmin() {
        return currentUser != null && currentUser.isAdmin();
    }

    public static void clear() {
        currentUser = null;
    }
}