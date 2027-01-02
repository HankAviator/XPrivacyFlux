package eu.faircode.xlua.utilities;

import java.util.Locale;

/** Case normalization for identifiers and the queries used to find them. */
public final class IdentifierCase {
    private IdentifierCase() {}

    public static String fold(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    /** Match a search field against an already Locale.ROOT-folded query. */
    public static boolean containsFolded(String value, String foldedQuery) {
        return value != null && foldedQuery != null && fold(value).contains(foldedQuery);
    }

    public static boolean inCollection(String identifier, String collection) {
        return identifier != null && collection != null
                && fold(identifier).startsWith(fold(collection) + ".");
    }

    public static boolean isInterceptGroup(String group) {
        return group != null && fold(group).startsWith("intercept.");
    }

    public static String groupResourceSuffix(String group) {
        return fold(group).replaceAll("[^a-z]", "_");
    }
}
