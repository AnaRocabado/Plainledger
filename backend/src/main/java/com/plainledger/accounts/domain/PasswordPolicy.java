package com.plainledger.accounts.domain;

/**
 * The password rule (spec 002, FR-1, Q3): 12 to 128 characters, with no composition rules, because
 * length protects more than forced character classes.
 *
 * <p>Length is counted in Unicode code points, so an emoji such as 😀 counts as one character even
 * though {@link String#length()} counts it as two.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {}

    public static boolean isValid(String password) {
        if (password == null) {
            return false;
        }
        int length = password.codePointCount(0, password.length());
        return length >= MIN_LENGTH && length <= MAX_LENGTH;
    }
}
