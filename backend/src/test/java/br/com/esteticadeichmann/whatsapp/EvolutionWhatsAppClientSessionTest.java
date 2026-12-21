package br.com.esteticadeichmann.whatsapp;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient.InstanceSnapshot;
import org.junit.jupiter.api.Test;

class EvolutionWhatsAppClientSessionTest {

    @Test
    void acceptsOpenSessionWithOwnerNumber() {
        assertDoesNotThrow(() -> EvolutionWhatsAppClient.requireOpenOwnedSession(
                new InstanceSnapshot("carol", "open", "554198051879", true)));
    }

    @Test
    void refusesClosedOrMissingSession() {
        ApiException closed = assertThrows(
                ApiException.class,
                () -> EvolutionWhatsAppClient.requireOpenOwnedSession(
                        new InstanceSnapshot("carol", "close", "554198051879", true)));
        assertEquals("Conecte o WhatsApp da clínica antes de importar os contatos.", closed.getMessage());

        ApiException missing = assertThrows(
                ApiException.class,
                () -> EvolutionWhatsAppClient.requireOpenOwnedSession(
                        new InstanceSnapshot("carol", "missing", null, false)));
        assertEquals("Conecte o WhatsApp da clínica antes de importar os contatos.", missing.getMessage());
    }

    @Test
    void refusesOpenSessionWithoutOwnerNumber() {
        ApiException blank = assertThrows(
                ApiException.class,
                () -> EvolutionWhatsAppClient.requireOpenOwnedSession(
                        new InstanceSnapshot("carol", "open", "  ", true)));
        assertEquals(
                "O WhatsApp conectado não informou o número da sessão. Reconecte antes de importar os contatos.",
                blank.getMessage());

        ApiException missingOwner = assertThrows(
                ApiException.class,
                () -> EvolutionWhatsAppClient.requireOpenOwnedSession(
                        new InstanceSnapshot("carol", "open", null, true)));
        assertEquals(
                "O WhatsApp conectado não informou o número da sessão. Reconecte antes de importar os contatos.",
                missingOwner.getMessage());
    }
}
