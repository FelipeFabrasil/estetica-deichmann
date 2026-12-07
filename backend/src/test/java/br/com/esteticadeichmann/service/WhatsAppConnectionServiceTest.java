package br.com.esteticadeichmann.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.WhatsAppDtos;
import br.com.esteticadeichmann.web.dto.WhatsAppDtos.ConnectionStatus;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient.ConnectSnapshot;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient.InstanceSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WhatsAppConnectionServiceTest {

    private EvolutionWhatsAppClient whatsAppClient;
    private WhatsAppConnectionService service;

    @BeforeEach
    void setUp() {
        whatsAppClient = mock(EvolutionWhatsAppClient.class);
        service = new WhatsAppConnectionService(whatsAppClient);
    }

    @Test
    void status_whenNotConfigured_returnsNaoConfigurado() {
        when(whatsAppClient.isConfigured()).thenReturn(false);

        WhatsAppDtos.StatusResponse response = service.status();

        assertEquals(ConnectionStatus.nao_configurado, response.status());
        assertFalse(response.configured());
        assertNull(response.phoneNumber());
        assertTrue(response.message().contains("EVOLUTION"));
    }

    @Test
    void status_whenOpen_returnsConectadoWithPhone() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.fetchInstanceSnapshot())
                .thenReturn(new InstanceSnapshot("estetica-deichmann", "open", "5511999887766", true));

        WhatsAppDtos.StatusResponse response = service.status();

        assertEquals(ConnectionStatus.conectado, response.status());
        assertEquals("5511999887766", response.phoneNumber());
        assertEquals("estetica-deichmann", response.instanceName());
        assertTrue(response.configured());
    }

    @Test
    void status_whenConnecting_returnsAguardandoQr() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.fetchInstanceSnapshot())
                .thenReturn(new InstanceSnapshot("estetica-deichmann", "connecting", null, true));

        assertEquals(ConnectionStatus.aguardando_qr, service.status().status());
    }

    @Test
    void status_whenMissingInstance_returnsDesconectado() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.fetchInstanceSnapshot())
                .thenReturn(new InstanceSnapshot("estetica-deichmann", "missing", null, false));

        WhatsAppDtos.StatusResponse response = service.status();

        assertEquals(ConnectionStatus.desconectado, response.status());
        assertTrue(response.message().toLowerCase().contains("conectar"));
    }

    @Test
    void connect_returnsQrWhenPairing() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.connectWithQr())
                .thenReturn(new ConnectSnapshot(
                        "estetica-deichmann",
                        "connecting",
                        "data:image/png;base64,abc",
                        null));

        WhatsAppDtos.ConnectResponse response = service.connect();

        assertEquals(ConnectionStatus.aguardando_qr, response.status());
        assertEquals("data:image/png;base64,abc", response.qrBase64());
    }

    @Test
    void connect_whenAlreadyOpen_returnsConectadoWithoutQr() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.connectWithQr())
                .thenReturn(new ConnectSnapshot("estetica-deichmann", "open", null, "5511988776655"));

        WhatsAppDtos.ConnectResponse response = service.connect();

        assertEquals(ConnectionStatus.conectado, response.status());
        assertNull(response.qrBase64());
        assertEquals("5511988776655", response.phoneNumber());
    }

    @Test
    void connect_whenQrMissing_throwsBadRequest() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.connectWithQr())
                .thenReturn(new ConnectSnapshot("estetica-deichmann", "close", null, null));

        ApiException ex = assertThrows(ApiException.class, () -> service.connect());
        assertTrue(ex.getMessage().toLowerCase().contains("qr"));
    }

    @Test
    void connect_whenNotConfigured_throws() {
        when(whatsAppClient.isConfigured()).thenReturn(false);
        assertThrows(ApiException.class, () -> service.connect());
    }

    @Test
    void logout_callsClientAndReturnsDesconectado() {
        when(whatsAppClient.isConfigured()).thenReturn(true);
        when(whatsAppClient.instanceName()).thenReturn("estetica-deichmann");

        WhatsAppDtos.LogoutResponse response = service.logout();

        verify(whatsAppClient).logout();
        assertEquals(ConnectionStatus.desconectado, response.status());
        assertEquals("estetica-deichmann", response.instanceName());
    }

    @Test
    void mapState_coversEvolutionVariants() {
        assertEquals(ConnectionStatus.conectado, WhatsAppConnectionService.mapState("open", true));
        assertEquals(ConnectionStatus.conectado, WhatsAppConnectionService.mapState("CONNECTED", true));
        assertEquals(ConnectionStatus.aguardando_qr, WhatsAppConnectionService.mapState("connecting", true));
        assertEquals(ConnectionStatus.desconectado, WhatsAppConnectionService.mapState("close", true));
        assertEquals(ConnectionStatus.desconectado, WhatsAppConnectionService.mapState("missing", false));
    }
}
