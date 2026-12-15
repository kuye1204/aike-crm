package com.aike.crm.b2b;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Conservative normalization for duplicate candidate hints only.
 * It never triggers an automatic merge.
 */
public final class B2bNormalizer {

    private static final Pattern PUNCTUATION = Pattern.compile("[\\p{Punct}\\s]+");
    private static final Pattern LEGAL_SUFFIX = Pattern.compile(
            "(?i)\\b(incorporated|inc|llc|ltd|limited|corp|corporation|company|co|gmbh|ag|plc|pty|bv|nv|sarl|srl|sa|oy|ab)\\b\\.?$");
    private static final Pattern CN_LEGAL_SUFFIX = Pattern.compile("(有限责任公司|股份有限公司|有限公司|集团|公司)$");

    private B2bNormalizer() {
    }

    public static String email(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public static String emailDomain(String value) {
        String email = email(value);
        if (email == null) {
            return null;
        }
        int at = email.lastIndexOf('@');
        return at < 0 || at == email.length() - 1 ? null : email.substring(at + 1);
    }

    public static String company(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replace("&", " and ");
        normalized = PUNCTUATION.matcher(normalized).replaceAll(" ").trim();
        normalized = LEGAL_SUFFIX.matcher(normalized).replaceAll("").trim();
        normalized = CN_LEGAL_SUFFIX.matcher(normalized).replaceAll("").trim();
        normalized = normalized.replaceAll("\\s+", " ").trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
