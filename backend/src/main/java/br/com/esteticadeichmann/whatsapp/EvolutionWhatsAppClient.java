package br.com.esteticadeichmann.whatsapp;

import br.com.esteticadeichmann.config.AppProperties;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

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

            RestClient client = restClientBuilder
                    .baseUrl(evo.getBaseUrl().replaceAll("/$", ""))
                    .defaultHeader("apikey", evo.getApiKey())
                    .build();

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
}
