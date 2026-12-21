package br.com.esteticadeichmann.whatsapp;

/** Digit helpers for clinic WhatsApp numbers, including Felipe's excluded personal number. */
public final class WhatsAppPhones {

    /** Felipe's personal number (DDD 41), with or without country code 55. */
    static final String FELIPE_LOCAL = "41996047556";

    static final String FELIPE_E164 = "5541996047556";

    private WhatsAppPhones() {}

    public static String digits(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return raw.replaceAll("\\D", "");
    }

    /**
     * Canonical clinic form: digits with country code 55 when the value is a Brazilian local number.
     */
    public static String canonical(String raw) {
        String digits = digits(raw);
        if (digits.isBlank()) {
            return "";
        }
        if (digits.startsWith("55") && digits.length() >= 12 && digits.length() <= 13) {
            return digits;
        }
        if (digits.length() >= 10 && digits.length() <= 11) {
            return "55" + digits;
        }
        return digits;
    }

    public static boolean sameNumber(String left, String right) {
        String a = canonical(left);
        String b = canonical(right);
        return !a.isBlank() && a.equals(b);
    }

    public static boolean isFelipeNumber(String raw) {
        String digits = digits(raw);
        if (digits.isBlank()) {
            return false;
        }
        return digits.equals(FELIPE_LOCAL)
                || digits.equals(FELIPE_E164)
                || digits.endsWith(FELIPE_LOCAL);
    }

    /** Usable personal WhatsApp phone: 10–15 digits after stripping JID suffixes. */
    public static boolean isImportablePhone(String canonicalOrRaw) {
        String digits = digits(canonicalOrRaw);
        return digits.length() >= 10 && digits.length() <= 15;
    }

    public static String phoneFromJid(String jid) {
        if (jid == null || jid.isBlank()) {
            return "";
        }
        String value = jid.trim();
        int at = value.indexOf('@');
        if (at >= 0) {
            value = value.substring(0, at);
        }
        int colon = value.indexOf(':');
        if (colon >= 0) {
            value = value.substring(0, colon);
        }
        return canonical(value);
    }

    public static boolean isNonPersonalJid(String jid) {
        if (jid == null || jid.isBlank()) {
            return true;
        }
        String lower = jid.trim().toLowerCase();
        return lower.endsWith("@g.us")
                || lower.endsWith("@broadcast")
                || lower.endsWith("@newsletter")
                || lower.endsWith("@lid")
                || lower.contains("status@broadcast");
    }
}
