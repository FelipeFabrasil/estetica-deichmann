package br.com.esteticadeichmann.whatsapp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class EvolutionResponseParserTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void extractQr_fromConnectFlatBase64() throws Exception {
        JsonNode body = mapper.readTree("""
                {"pairingCode":null,"code":"2@x","base64":"iVBORw0KGgo=","count":1}
                """);
        assertEquals("data:image/png;base64,iVBORw0KGgo=", EvolutionResponseParser.extractQrBase64(body));
    }

    @Test
    void extractQr_fromCreateNestedQrcode() throws Exception {
        JsonNode body = mapper.readTree("""
                {
                  "instance": {"instanceName":"carol","status":"connecting"},
                  "qrcode": {"base64":"data:image/png;base64,abc123","count":1}
                }
                """);
        assertEquals("data:image/png;base64,abc123", EvolutionResponseParser.extractQrBase64(body));
        assertEquals("connecting", EvolutionResponseParser.extractState(body));
    }

    @Test
    void errorPayload_http200Style() throws Exception {
        JsonNode body = mapper.readTree("""
                {"error":true,"message":"The \\"carol\\" instance does not exist"}
                """);
        assertTrue(EvolutionResponseParser.isErrorPayload(body));
        assertTrue(EvolutionResponseParser.isMissingInstanceMessage(EvolutionResponseParser.errorMessage(body)));
    }

    @Test
    void missingInstance_portugueseVariants() {
        assertTrue(EvolutionResponseParser.isMissingInstanceMessage("Instância não encontrada"));
        assertTrue(EvolutionResponseParser.isMissingInstanceMessage("instance not found"));
        assertFalse(EvolutionResponseParser.isMissingInstanceMessage("unauthorized"));
    }

    @Test
    void extractState_nestedConnectionStatusObject() throws Exception {
        JsonNode body = mapper.readTree("""
                {"instance":{"instanceName":"carol","connectionStatus":{"state":"open"}}}
                """);
        assertEquals("open", EvolutionResponseParser.extractState(body));
    }

    @Test
    void extractPairingCode_fromConnectWithNumber() throws Exception {
        JsonNode body = mapper.readTree("""
                {"pairingCode":"ab-cd 1234","code":"2@x","base64":null,"count":1}
                """);
        assertEquals("ABCD1234", EvolutionResponseParser.extractPairingCode(body));
    }
}
