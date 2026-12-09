package com.plainledger.accounts.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * An email address in its normalized form (spec 002, FR-1): surrounding spaces removed, lower case.
 * Every instance is normalized and well-formed, so two addresses that differ only in letter case or
 * surrounding spaces are equal.
 *
 * <p>Well-formed means {@code local@domain}: exactly one {@code @}, no spaces, at most {@value
 * #MAX_LENGTH} characters. Error messages never repeat the input, and {@link #toString()} hides the
 * address, so personal data does not leak into logs.
 */
public record EmailAddress(String value) {

    public static final int MAX_LENGTH = 254;

    private static final Pattern LOCAL_AT_DOMAIN = Pattern.compile("[^@\\s]+@[^@\\s]+");

    /** Only accepts a value that is already normalized and well-formed; use {@link #parse}. */
    public EmailAddress {
        if (value == null || !value.equals(normalize(value)) || !isWellFormed(value)) {
            throw new IllegalArgumentException("Not a normalized, well-formed email address");
        }
    }

    /** Normalizes and validates what a user typed. */
    public static EmailAddress parse(String raw) {
        if (!isValid(raw)) {
            throw new IllegalArgumentException("Not a valid email address");
        }
        return new EmailAddress(normalize(raw));
    }

    /** Whether {@link #parse} would accept what a user typed. */
    public static boolean isValid(String raw) {
        return raw != null && isWellFormed(normalize(raw));
    }

    /** {@link Locale#ROOT}: in a Turkish locale, {@code "I".toLowerCase()} would give a dotless "ı". */
    private static String normalize(String raw) {
        return raw.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean isWellFormed(String normalized) {
        return normalized.length() <= MAX_LENGTH
                && LOCAL_AT_DOMAIN.matcher(normalized).matches();
    }

    @Override
    public String toString() {
        return "EmailAddress[redacted]";
    }
}
