package org.bisag.metadata.utils;

public final class AppUtils {
    private AppUtils() {}

    public static boolean isNullOrEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }
}
