package br.com.esteticadeichmann.whatsapp;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.web.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class EvolutionWhatsAppClient {

    private static final Logger log = LoggerFactory.getLogger(EvolutionWhatsAppClient.class);

    private final AppProperties properties;
    private final RestClient.Builder restClientBuilder;

    public EvolutionWhatsAppClient(AppProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClientBuilder = restClientBuilder;
    }

    public SendResult sendText(String phone, String message) {
        AppProperties.Evolution evo = properties.getEvolution();
        if (!evo.isConfigured()) {
            log.info("[STUB Evolution] WhatsApp para {}: {}", phone, message);
            return SendResult.stubOk();
        }

        try {
            String number = normalizePhone(phone);
            Map<String, Object> body = new HashMap<>();
            body.put("number", number);
            body.put("text", message);

            RestClient client = client();

            client.post()
                    .uri("/message/sendText/{instance}", evo.getInstance())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();

            return SendResult.ok();
        } catch (Exception ex) {
            log.warn("Falha ao enviar WhatsApp via Evolution: {}", ex.getMessage());
            return SendResult.fail(ex.getMessage());
        }
    }

    public boolean isConfigured() {
        return properties.getEvolution().isConfigured();
    }

    public String instanceName() {
        return properties.getEvolution().getInstance();
    }

    /**
     * Raw Evolution connection state: open | connecting | close | missing | unknown.
     */
    public InstanceSnapshot fetchInstanceSnapshot() {
        requireConfigured();
        String instance = instanceName();
        try {
            JsonNode body = client()
                    .get()
                    .uri("/instance/connectionState/{instance}", instance)
                    .retrieve()
                    .body(JsonNode.class);
            String state = extractState(body);
            String phone = findPhoneFromFetch(instance).orElse(null);
            return new InstanceSnapshot(instance, state, phone, true);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404 || isMissingInstanceMessage(ex.getResponseBodyAsString())) {
                return new InstanceSnapshot(instance, "missing", null, false);
            }
            throw evolutionError("consultar status", ex);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY, "Falha ao consultar status do WhatsApp: " + safeMessage(ex));
        }
    }

    /**
     * Ensures the configured instance exists, then starts/resumes QR pairing.
     * Returns base64 QR when pairing is needed; empty QR when already connected.
     */
    public ConnectSnapshot connectWithQr() {
        requireConfigured();
        ensureInstanceExists();

        InstanceSnapshot current = fetchInstanceSnapshot();
        if ("open".equalsIgnoreCase(current.state())) {
            return new ConnectSnapshot(current.instanceName(), "open", null, current.phoneNumber());
        }

        try {
            JsonNode body = client()
                    .get()
                    .uri("/instance/connect/{instance}", instanceName())
                    .retrieve()
                    .body(JsonNode.class);

            if (body != null && body.path("instance").path("state").asText("").equalsIgnoreCase("open")) {
                String phone = findPhoneFromFetch(instanceName()).orElse(current.phoneNumber());
                return new ConnectSnapshot(instanceName(), "open", null, phone);
            }

            String qr = extractQrBase64(body);
            String state = extractState(body);
            if (state == null || state.isBlank() || "unknown".equals(state)) {
                state = qr != null ? "connecting" : "close";
            }
            return new ConnectSnapshot(instanceName(), state, qr, current.phoneNumber());
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404 || isMissingInstanceMessage(ex.getResponseBodyAsString())) {
                ensureInstanceExists();
                return connectWithQrAfterCreate();
            }
            throw evolutionError("gerar QR", ex);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY, "Falha ao gerar QR do WhatsApp: " + safeMessage(ex));
        }
    }

    public void logout() {
        requireConfigured();
        try {
            client()
                    .delete()
                    .uri("/instance/logout/{instance}", instanceName())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            String body = ex.getResponseBodyAsString();
            if (ex.getStatusCode().value() == 400 && body != null && body.toLowerCase().contains("not connected")) {
                return;
            }
            if (ex.getStatusCode().value() == 404 || isMissingInstanceMessage(body)) {
                return;
            }
            throw evolutionError("desconectar", ex);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY, "Falha ao desconectar o WhatsApp: " + safeMessage(ex));
        }
    }

    private ConnectSnapshot connectWithQrAfterCreate() {
        try {
            JsonNode body = client()
                    .get()
                    .uri("/instance/connect/{instance}", instanceName())
                    .retrieve()
                    .body(JsonNode.class);
            String qr = extractQrBase64(body);
            String state = extractState(body);
            if (state == null || state.isBlank() || "unknown".equals(state)) {
                state = qr != null ? "connecting" : "close";
            }
            return new ConnectSnapshot(instanceName(), state, qr, null);
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY, "Falha ao gerar QR após criar instância: " + safeMessage(ex));
        }
    }

    private void ensureInstanceExists() {
        InstanceSnapshot snapshot = fetchInstanceSnapshot();
        if (snapshot.exists()) {
            return;
        }
        createInstance();
    }

    private void createInstance() {
        String instance = instanceName();
        Map<String, Object> body = new HashMap<>();
        body.put("instanceName", instance);
        body.put("qrcode", true);
        body.put("integration", "WHATSAPP-BAILEYS");
        try {
            client()
                    .post()
                    .uri("/instance/create")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Instância Evolution '{}' criada", instance);
        } catch (RestClientResponseException ex) {
            String response = ex.getResponseBodyAsString();
            if (ex.getStatusCode().value() == 403
                    || (response != null && response.toLowerCase().contains("already"))) {
                log.info("Instância Evolution '{}' já existia", instance);
                return;
            }
            throw evolutionError("criar instância", ex);
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY, "Falha ao criar instância WhatsApp: " + safeMessage(ex));
        }
    }

    private Optional<String> findPhoneFromFetch(String instance) {
        try {
            JsonNode body = client()
                    .get()
                    .uri("/instance/fetchInstances")
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null) {
                return Optional.empty();
            }
            if (body.isArray()) {
                for (JsonNode node : body) {
                    Optional<String> phone = phoneFromInstanceNode(node, instance);
                    if (phone.isPresent()) {
                        return phone;
                    }
                }
            } else {
                return phoneFromInstanceNode(body, instance);
            }
        } catch (Exception ex) {
            log.debug("Não foi possível obter número via fetchInstances: {}", ex.getMessage());
        }
        return Optional.empty();
    }

    private Optional<String> phoneFromInstanceNode(JsonNode node, String instance) {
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

    private static String extractState(JsonNode body) {
        if (body == null || body.isNull()) {
            return "unknown";
        }
        String state = firstText(body.path("instance"), "state", "connectionStatus", "status");
        if (state == null) {
            state = firstText(body, "state", "connectionStatus", "status");
        }
        return state == null ? "unknown" : state;
    }

    private static String extractQrBase64(JsonNode body) {
        if (body == null || body.isNull()) {
            return null;
        }
        String direct = firstText(body, "base64");
        if (direct != null) {
            return normalizeQrDataUrl(direct);
        }
        JsonNode qrcode = body.get("qrcode");
        if (qrcode != null && !qrcode.isNull()) {
            String nested = firstText(qrcode, "base64");
            if (nested != null) {
                return normalizeQrDataUrl(nested);
            }
        }
        // Walk shallow children for base64 (Evolution response variants)
        Iterator<Map.Entry<String, JsonNode>> fields = body.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            if ("base64".equals(entry.getKey()) && entry.getValue().isTextual()) {
                return normalizeQrDataUrl(entry.getValue().asText());
            }
            if (entry.getValue().isObject()) {
                String nested = firstText(entry.getValue(), "base64");
                if (nested != null) {
                    return normalizeQrDataUrl(nested);
                }
            }
        }
        return null;
    }

    private static String normalizeQrDataUrl(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("data:")) {
            return trimmed;
        }
        return "data:image/png;base64," + trimmed;
    }

    private static String formatPhoneDisplay(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isBlank()) {
            return null;
        }
        return digits;
    }

    private static String firstText(JsonNode node, String... fields) {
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

    private static boolean isMissingInstanceMessage(String body) {
        if (body == null || body.isBlank()) {
            return false;
        }
        String lower = body.toLowerCase();
        return lower.contains("does not exist")
                || lower.contains("not found")
                || lower.contains("não exist")
                || lower.contains("instance not");
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw ApiException.badRequest(
                    "WhatsApp ainda não está configurado no servidor (EVOLUTION_API_URL / KEY / INSTANCE).");
        }
    }

    private RestClient client() {
        AppProperties.Evolution evo = properties.getEvolution();
        return restClientBuilder
                .baseUrl(evo.getBaseUrl().replaceAll("/$", ""))
                .defaultHeader("apikey", evo.getApiKey())
                .build();
    }

    private static ApiException evolutionError(String action, RestClientResponseException ex) {
        log.warn("Evolution {} falhou ({}): {}", action, ex.getStatusCode().value(), ex.getResponseBodyAsString());
        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Evolution API falhou ao " + action + " (" + ex.getStatusCode().value() + ")");
    }

    private static String safeMessage(Exception ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message;
    }

    private String normalizePhone(String phone) {
        String digits = phone.replaceAll("\\D", "");
        if (!digits.startsWith("55") && digits.length() <= 11) {
            digits = "55" + digits;
        }
        return digits;
    }

    public record SendResult(boolean success, boolean stubbed, String error) {
        public static SendResult ok() {
            return new SendResult(true, false, null);
        }

        public static SendResult stubOk() {
            return new SendResult(true, true, null);
        }

        public static SendResult fail(String error) {
            return new SendResult(false, false, error);
        }
    }

    public record InstanceSnapshot(String instanceName, String state, String phoneNumber, boolean exists) {}

    public record ConnectSnapshot(String instanceName, String state, String qrBase64, String phoneNumber) {}
}
