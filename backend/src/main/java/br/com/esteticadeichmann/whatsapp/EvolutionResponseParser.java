package br.com.esteticadeichmann.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Tolerant parsing of Evolution API v2.x JSON shapes (connect / create / state). */
public final class EvolutionResponseParser {

    private EvolutionResponseParser() {}

    static boolean isErrorPayload(JsonNode body) {
        if (body == null || body.isNull() || !body.isObject()) {
            return false;
        }
        if (body.path("error").asBoolean(false)) {
            return true;
        }
        if (body.path("success").isBoolean() && !body.path("success").asBoolean(true)) {
            return true;
        }
        return false;
    }

    static String errorMessage(JsonNode body) {
        if (body == null || body.isNull()) {
            return "resposta vazia da Evolution";
        }
        String nested = firstText(body.path("error"), "message", "msg");
        if (nested != null) {
            return nested;
        }
        String direct = firstText(body, "message", "msg", "error");
        if (direct != null && !"true".equalsIgnoreCase(direct) && !"false".equalsIgnoreCase(direct)) {
            return direct;
        }
        return body.toString();
    }

    static String extractState(JsonNode body) {
        if (body == null || body.isNull()) {
            return "unknown";
        }
        JsonNode instance = body.path("instance");
        String state = firstText(instance, "state", "connectionStatus", "status");
        if (state == null && instance.isObject()) {
            JsonNode nestedStatus = instance.get("connectionStatus");
            if (nestedStatus != null && nestedStatus.isObject()) {
                state = firstText(nestedStatus, "state", "status");
            }
        }
        if (state == null) {
            state = firstText(body, "state", "connectionStatus", "status");
        }
        return state == null ? "unknown" : state;
    }

    static String extractQrBase64(JsonNode body) {
        if (body == null || body.isNull()) {
            return null;
        }
        String direct = firstText(body, "base64");
        if (direct != null) {
            return normalizeQrDataUrl(direct);
        }
        JsonNode qrcode = body.get("qrcode");
        if (qrcode != null && !qrcode.isNull()) {
            if (qrcode.isTextual()) {
                return normalizeQrDataUrl(qrcode.asText());
            }
            String nested = firstText(qrcode, "base64");
            if (nested != null) {
                return normalizeQrDataUrl(nested);
            }
        }
        Iterator<Map.Entry<String, JsonNode>> fields = body.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            if ("base64".equals(entry.getKey()) && entry.getValue().isTextual()) {
                return normalizeQrDataUrl(entry.getValue().asText());
            }
            if (entry.getValue() != null && entry.getValue().isObject()) {
                String nested = firstText(entry.getValue(), "base64");
                if (nested != null) {
                    return normalizeQrDataUrl(nested);
                }
            }
        }
        return null;
    }

    /** Evolution pairing code (typically 8 chars) when connect is called with ?number=. */
    static String extractPairingCode(JsonNode body) {
        if (body == null || body.isNull()) {
            return null;
        }
        String direct = firstText(body, "pairingCode", "pairing_code");
        if (direct != null) {
            return normalizePairingCode(direct);
        }
        JsonNode qrcode = body.get("qrcode");
        if (qrcode != null && qrcode.isObject()) {
            String nested = firstText(qrcode, "pairingCode", "pairing_code");
            if (nested != null) {
                return normalizePairingCode(nested);
            }
        }
        return null;
    }

    static String normalizePairingCode(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String cleaned = value.trim().replaceAll("[\\s-]+", "").toUpperCase();
        return cleaned.isBlank() ? null : cleaned;
    }

    static Optional<String> phoneFromInstanceNode(JsonNode node, String instance) {
        if (node == null || node.isNull()) {
            return Optional.empty();
        }
        JsonNode target = node.has("instance") ? node.get("instance") : node;
        String name = firstText(target, "instanceName", "name");
        if (name == null) {
            name = firstText(node, "instanceName", "name");
        }
        if (name != null && !name.isBlank() && !name.equalsIgnoreCase(instance)) {
            return Optional.empty();
        }
        String raw = firstText(target, "ownerJid", "owner", "number", "wuid", "phone");
        if (raw == null) {
            raw = firstText(node, "ownerJid", "owner", "number", "wuid", "phone");
        }
        return Optional.ofNullable(formatPhoneDisplay(raw));
    }

    public static List<WhatsAppContact> parseContacts(JsonNode body) {
        List<WhatsAppContact> contacts = new ArrayList<>();
        JsonNode array = contactArray(body);
        if (array == null || !array.isArray()) {
            return contacts;
        }
        for (JsonNode node : array) {
            if (node == null || node.isNull() || !node.isObject()) {
                continue;
            }
            String jid = firstText(node, "remoteJid", "jid", "id", "wid");
            boolean groupFlag = node.path("isGroup").asBoolean(false) || node.path("isCommunity").asBoolean(false);
            String name = firstText(node, "name", "pushName", "notify", "verifiedName", "shortName");
            contacts.add(new WhatsAppContact(jid, name, groupFlag));
        }
        return contacts;
    }

    static JsonNode contactArray(JsonNode body) {
        if (body == null || body.isNull()) {
            return null;
        }
        if (body.isArray()) {
            return body;
        }
        if (!body.isObject()) {
            return null;
        }
        for (String field : List.of("contacts", "records", "data", "response")) {
            JsonNode nested = body.get(field);
            if (nested != null && nested.isArray()) {
                return nested;
            }
            if (nested != null && nested.isObject()) {
                JsonNode deeper = contactArray(nested);
                if (deeper != null) {
                    return deeper;
                }
            }
        }
        return null;
    }

    public record WhatsAppContact(String jid, String name, boolean group) {}

    static boolean isMissingInstanceMessage(String body) {
        if (body == null || body.isBlank()) {
            return false;
        }
        String lower = body.toLowerCase();
        return lower.contains("does not exist")
                || lower.contains("not found")
                || lower.contains("não exist")
                || lower.contains("nao exist")
                || lower.contains("instance not")
                || lower.contains("instância não")
                || lower.contains("instancia nao");
    }

    static String normalizeQrDataUrl(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("data:")) {
            return trimmed;
        }
        return "data:image/png;base64," + trimmed;
    }

    static String formatPhoneDisplay(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isBlank()) {
            return null;
        }
        return digits;
    }

    static String firstText(JsonNode node, String... fields) {
        if (node == null || node.isNull()) {
            return null;
        }
        for (String field : fields) {
            JsonNode child = node.get(field);
            if (child != null && child.isTextual()) {
                String text = child.asText();
                if (text != null && !text.isBlank()) {
                    return text;
                }
            }
        }
        return null;
    }

    static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() <= max) {
            return trimmed;
        }
        return trimmed.substring(0, max) + "…";
    }
}
