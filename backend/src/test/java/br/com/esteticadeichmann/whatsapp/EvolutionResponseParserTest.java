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
    void phoneFromInstanceNode_readsOnlyTheRequestedInstance() throws Exception {
        JsonNode carol = mapper.readTree("""
                {"name":"carol","ownerJid":"554198051879@s.whatsapp.net","connectionStatus":"open"}
                """);
        JsonNode other = mapper.readTree("""
                {"name":"teste-felipe","ownerJid":"554196047556@s.whatsapp.net","connectionStatus":"close"}
                """);
        assertEquals("554198051879", EvolutionResponseParser.phoneFromInstanceNode(carol, "carol").orElseThrow());
        assertTrue(EvolutionResponseParser.phoneFromInstanceNode(other, "carol").isEmpty());
    }

    @Test
    void parseContacts_fromArrayAndWrappedPayload() throws Exception {
        JsonNode array = mapper.readTree("""
                [
                  {"remoteJid":"5511988887777@s.whatsapp.net","pushName":"Ana"},
                  {"id":"1203630@g.us","name":"Grupo","isGroup":true}
                ]
                """);
        var fromArray = EvolutionResponseParser.parseContacts(array);
        assertEquals(2, fromArray.size());
        assertEquals("Ana", fromArray.get(0).name());
        assertTrue(fromArray.get(1).group());

        JsonNode wrapped = mapper.readTree("""
                {"contacts":[{"jid":"5511977776666@s.whatsapp.net","name":"Bia"}]}
                """);
        var fromWrapped = EvolutionResponseParser.parseContacts(wrapped);
        assertEquals(1, fromWrapped.size());
        assertEquals("5511977776666@s.whatsapp.net", fromWrapped.get(0).jid());
    }

    @Test
    void extractPairingCode_fromConnectWithNumber() throws Exception {
        JsonNode body = mapper.readTree("""
                {"pairingCode":"ab-cd 1234","code":"2@x","base64":null,"count":1}
                """);
        assertEquals("ABCD1234", EvolutionResponseParser.extractPairingCode(body));
    }
}
