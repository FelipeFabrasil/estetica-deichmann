package br.com.esteticadeichmann.whatsapp;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.web.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class EvolutionWhatsAppClient {

    private static final Logger log = LoggerFactory.getLogger(EvolutionWhatsAppClient.class);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    /** Create/connect may wait a few seconds while Baileys generates the QR. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(45);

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

            client()
                    .post()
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

    /**
     * Contacts of the open WhatsApp session on {@code EVOLUTION_INSTANCE} only.
     * Refuses when that instance is missing, not open, or has no owner number.
     * Does not query any other Evolution instance.
     */
    public List<EvolutionResponseParser.WhatsAppContact> findContacts() {
        requireConfigured();
        InstanceSnapshot snapshot = fetchInstanceSnapshot();
        requireOpenOwnedSession(snapshot);
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("where", Map.of());
            JsonNode response = client()
                    .post()
                    .uri("/chat/findContacts/{instance}", instanceName())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (EvolutionResponseParser.isErrorPayload(response)) {
                throw badGateway("listar contatos", EvolutionResponseParser.errorMessage(response));
            }
            return EvolutionResponseParser.parseContacts(response);
        } catch (ApiException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            throw evolutionError("listar contatos", ex);
        } catch (RestClientException ex) {
            throw unreachable("listar contatos", ex);
        } catch (Exception ex) {
            throw badGateway("listar contatos", safeMessage(ex));
        }
    }

    public String instanceName() {
        return properties.getEvolution().getInstance();
    }

    /**
     * Import may run only against the configured instance while it is open and reports an owner number.
     */
    static void requireOpenOwnedSession(InstanceSnapshot snapshot) {
        if (snapshot == null
                || !snapshot.exists()
                || snapshot.state() == null
                || !"open".equalsIgnoreCase(snapshot.state())) {
            throw ApiException.badRequest("Conecte o WhatsApp da clínica antes de importar os contatos.");
        }
        if (snapshot.phoneNumber() == null || WhatsAppPhones.digits(snapshot.phoneNumber()).isBlank()) {
            throw ApiException.badRequest(
                    "O WhatsApp conectado não informou o número da sessão. Reconecte antes de importar os contatos.");
        }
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

            if (EvolutionResponseParser.isErrorPayload(body)) {
                String msg = EvolutionResponseParser.errorMessage(body);
                if (EvolutionResponseParser.isMissingInstanceMessage(msg)) {
                    return new InstanceSnapshot(instance, "missing", null, false);
                }
                throw badGateway("consultar status", msg);
            }

            String state = EvolutionResponseParser.extractState(body);
            if ("unknown".equals(state) && body != null && body.isNull()) {
                return new InstanceSnapshot(instance, "missing", null, false);
            }
            String phone = findPhoneFromFetch(instance).orElse(null);
            return new InstanceSnapshot(instance, state, phone, true);
        } catch (RestClientResponseException ex) {
            if (isMissingInstance(ex)) {
                return new InstanceSnapshot(instance, "missing", null, false);
            }
            throw evolutionError("consultar status", ex);
        } catch (ApiException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw unreachable("consultar status", ex);
        } catch (Exception ex) {
            throw badGateway("consultar status", safeMessage(ex));
        }
    }

    /**
     * Ensures the configured instance exists, then starts/resumes QR pairing.
     * Returns base64 QR when pairing is needed; empty QR when already connected.
     */
    public ConnectSnapshot connectWithQr() {
        return connectInternal(null);
    }

    /**
     * Pairing-code flow: GET /instance/connect/{instance}?number=DDI+DDD+number.
     * Number must already be digits only (typically starting with 55).
     */
    public ConnectSnapshot connectWithPairingCode(String number) {
        if (number == null || number.isBlank()) {
            throw ApiException.badRequest("Informe o número do WhatsApp para o código de pareamento.");
        }
        return connectInternal(number.trim());
    }

    private ConnectSnapshot connectInternal(String pairingNumber) {
        requireConfigured();
        String action = pairingNumber == null ? "gerar QR" : "gerar código de pareamento";
        try {
            InstanceSnapshot current = fetchInstanceSnapshot();
            if ("open".equalsIgnoreCase(current.state())) {
                return new ConnectSnapshot(
                        current.instanceName(), "open", null, null, current.phoneNumber());
            }

            if (!current.exists()) {
                ConnectSnapshot created = createInstance();
                if (pairingNumber == null
                        && created.qrBase64() != null
                        && !created.qrBase64().isBlank()) {
                    return created;
                }
                return requestConnect(pairingNumber, created.phoneNumber() != null ? created.phoneNumber() : pairingNumber);
            }

            return requestConnect(pairingNumber, current.phoneNumber() != null ? current.phoneNumber() : pairingNumber);
        } catch (ApiException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            if (isMissingInstance(ex)) {
                ConnectSnapshot created = createInstance();
                if (pairingNumber == null
                        && created.qrBase64() != null
                        && !created.qrBase64().isBlank()) {
                    return created;
                }
                return requestConnect(pairingNumber, pairingNumber);
            }
            throw evolutionError(action, ex);
        } catch (RestClientException ex) {
            throw unreachable(action, ex);
        } catch (Exception ex) {
            throw badGateway(action, safeMessage(ex));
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
            if (isMissingInstance(ex)) {
                return;
            }
            throw evolutionError("desconectar", ex);
        } catch (ApiException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw unreachable("desconectar", ex);
        } catch (Exception ex) {
            throw badGateway("desconectar", safeMessage(ex));
        }
    }

    private ConnectSnapshot requestConnect(String pairingNumber, String knownPhone) {
        String instance = instanceName();
        String action = pairingNumber == null ? "gerar QR" : "gerar código de pareamento";
        try {
            JsonNode body = client()
                    .get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path("/instance/connect/{instance}");
                        if (pairingNumber != null && !pairingNumber.isBlank()) {
                            builder.queryParam("number", pairingNumber);
                        }
                        return builder.build(instance);
                    })
                    .retrieve()
                    .body(JsonNode.class);

            if (EvolutionResponseParser.isErrorPayload(body)) {
                String msg = EvolutionResponseParser.errorMessage(body);
                if (EvolutionResponseParser.isMissingInstanceMessage(msg)) {
                    ConnectSnapshot created = createInstance();
                    if (pairingNumber == null
                            && created.qrBase64() != null
                            && !created.qrBase64().isBlank()) {
                        return created;
                    }
                    throw badGateway(
                            action,
                            "Instância criada, mas a Evolution ainda não devolveu o pareamento. Tente de novo em alguns segundos.");
                }
                throw badGateway(action, msg);
            }

            if (body != null && body.path("instance").path("state").asText("").equalsIgnoreCase("open")) {
                String phone = findPhoneFromFetch(instance).orElse(knownPhone);
                return new ConnectSnapshot(instance, "open", null, null, phone);
            }

            String qr = EvolutionResponseParser.extractQrBase64(body);
            String pairingCode = EvolutionResponseParser.extractPairingCode(body);
            String state = EvolutionResponseParser.extractState(body);
            if (state == null || state.isBlank() || "unknown".equals(state)) {
                state = (qr != null || pairingCode != null) ? "connecting" : "close";
            }
            return new ConnectSnapshot(instance, state, qr, pairingCode, knownPhone);
        } catch (RestClientResponseException ex) {
            if (isMissingInstance(ex)) {
                ConnectSnapshot created = createInstance();
                if (pairingNumber == null
                        && created.qrBase64() != null
                        && !created.qrBase64().isBlank()) {
                    return created;
                }
                throw badGateway(
                        action,
                        "Instância criada, mas a Evolution ainda não devolveu o pareamento. Tente de novo em alguns segundos.");
            }
            throw evolutionError(action, ex);
        }
    }

    /**
     * Creates the configured instance with qrcode=true and WHATSAPP-BAILEYS.
     * Prefers the QR from the create response (Evolution v2 waits briefly to populate it).
     */
    private ConnectSnapshot createInstance() {
        String instance = instanceName();
        Map<String, Object> body = new HashMap<>();
        body.put("instanceName", instance);
        body.put("qrcode", true);
        body.put("integration", "WHATSAPP-BAILEYS");
        try {
            JsonNode response = client()
                    .post()
                    .uri("/instance/create")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (EvolutionResponseParser.isErrorPayload(response)) {
                String msg = EvolutionResponseParser.errorMessage(response);
                if (isAlreadyExistsMessage(msg)) {
                    log.info("Instância Evolution '{}' já existia", instance);
                    return new ConnectSnapshot(instance, "close", null, null, null);
                }
                throw badGateway("criar instância", msg);
            }

            String qr = EvolutionResponseParser.extractQrBase64(response);
            String pairingCode = EvolutionResponseParser.extractPairingCode(response);
            String state = EvolutionResponseParser.extractState(response);
            if (state == null || state.isBlank() || "unknown".equals(state)) {
                state = (qr != null || pairingCode != null) ? "connecting" : "close";
            }
            log.info("Instância Evolution '{}' criada (qr={}, pairing={})", instance, qr != null, pairingCode != null);
            return new ConnectSnapshot(instance, state, qr, pairingCode, null);
        } catch (RestClientResponseException ex) {
            String response = ex.getResponseBodyAsString();
            if (ex.getStatusCode().value() == 403
                    || ex.getStatusCode().value() == 409
                    || isAlreadyExistsMessage(response)) {
                log.info("Instância Evolution '{}' já existia", instance);
                return new ConnectSnapshot(instance, "close", null, null, null);
            }
            throw evolutionError("criar instância", ex);
        } catch (ApiException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw unreachable("criar instância", ex);
        } catch (Exception ex) {
            throw badGateway("criar instância", safeMessage(ex));
        }
    }

    private Optional<String> findPhoneFromFetch(String instance) {
        try {
            JsonNode body = client()
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/instance/fetchInstances")
                            .queryParam("instanceName", instance)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null) {
                return Optional.empty();
            }
            if (body.isArray()) {
                for (JsonNode node : body) {
                    Optional<String> phone = EvolutionResponseParser.phoneFromInstanceNode(node, instance);
                    if (phone.isPresent()) {
                        return phone;
                    }
                }
            } else {
                return EvolutionResponseParser.phoneFromInstanceNode(body, instance);
            }
        } catch (Exception ex) {
            log.debug("Não foi possível obter número via fetchInstances: {}", ex.getMessage());
        }
        return Optional.empty();
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw ApiException.badRequest(
                    "WhatsApp ainda não está configurado no servidor (EVOLUTION_API_URL / KEY / INSTANCE).");
        }
    }

    private RestClient client() {
        AppProperties.Evolution evo = properties.getEvolution();
        String baseUrl = evo.getBaseUrl().replaceAll("/$", "");
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        // Clone so concurrent requests do not mutate a shared builder (avoids races → 500).
        return restClientBuilder
                .clone()
                .baseUrl(baseUrl)
                .defaultHeader("apikey", evo.getApiKey())
                .requestFactory(requestFactory)
                .build();
    }

    private static boolean isMissingInstance(RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        if (status == 404) {
            return true;
        }
        return EvolutionResponseParser.isMissingInstanceMessage(ex.getResponseBodyAsString());
    }

    private static boolean isAlreadyExistsMessage(String body) {
        if (body == null || body.isBlank()) {
            return false;
        }
        String lower = body.toLowerCase();
        return lower.contains("already")
                || lower.contains("já exist")
                || lower.contains("ja exist")
                || lower.contains("in use");
    }

    private static ApiException evolutionError(String action, RestClientResponseException ex) {
        String raw = EvolutionResponseParser.truncate(ex.getResponseBodyAsString(), 240);
        log.warn("Evolution {} falhou ({}): {}", action, ex.getStatusCode().value(), raw);
        String detail = raw.isBlank() ? ex.getStatusCode().toString() : raw;
        int status = ex.getStatusCode().value();
        if (status == 401 || status == 403) {
            return new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Evolution recusou a API key ao "
                            + action
                            + " (HTTP "
                            + status
                            + "). Confira EVOLUTION_API_KEY no servidor.");
        }
        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Evolution falhou ao " + action + " (HTTP " + status + "): " + detail);
    }

    private static ApiException unreachable(String action, RestClientException ex) {
        log.warn("Evolution inacessível ao {}: {}", action, ex.getMessage());
        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Não foi possível alcançar a Evolution ao "
                        + action
                        + ". Confira EVOLUTION_API_URL e se a VPS/API está no ar. Detalhe: "
                        + safeMessage(ex));
    }

    private static ApiException badGateway(String action, String detail) {
        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Falha ao " + action + " no WhatsApp: " + EvolutionResponseParser.truncate(detail, 300));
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

    public record ConnectSnapshot(
            String instanceName, String state, String qrBase64, String pairingCode, String phoneNumber) {}
}
