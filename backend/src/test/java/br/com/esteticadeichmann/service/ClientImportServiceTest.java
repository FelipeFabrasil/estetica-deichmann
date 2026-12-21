package br.com.esteticadeichmann.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.ClientDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionResponseParser.WhatsAppContact;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ClientImportServiceTest {

    private ClientRepository clientRepository;
    private EvolutionWhatsAppClient whatsAppClient;
    private ClientImportService service;

    @BeforeEach
    void setUp() {
        clientRepository = mock(ClientRepository.class);
        whatsAppClient = mock(EvolutionWhatsAppClient.class);
        service = new ClientImportService(clientRepository, whatsAppClient);
        when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void previewListsOnlyImportableContacts() {
        Client existing = new Client();
        existing.setId(UUID.randomUUID());
        existing.setName("Camila Ferreira");
        existing.setWhatsapp("11991001003");
        existing.setActive(true);
        when(clientRepository.findAll()).thenReturn(List.of(existing));
        when(whatsAppClient.findContacts())
                .thenReturn(List.of(
                        new WhatsAppContact("5511991001003@s.whatsapp.net", "Camila", false),
                        new WhatsAppContact("5511988887777@s.whatsapp.net", "Ana Nova", false),
                        new WhatsAppContact("5511988887777@s.whatsapp.net", "Ana duplicada", false),
                        new WhatsAppContact("5541996047556@s.whatsapp.net", "Felipe", false),
                        new WhatsAppContact("41996047556@s.whatsapp.net", "Felipe local", false),
                        new WhatsAppContact("5511977776666@s.whatsapp.net", "  ", false),
                        new WhatsAppContact("1203630123@g.us", "Grupo da clínica", true),
                        new WhatsAppContact("status@broadcast", "Status", false)));

        ClientDtos.WhatsAppImportPreviewResponse preview = service.previewWhatsAppContacts();

        assertEquals(2, preview.contacts().size());
        assertEquals("5511977776666", preview.contacts().get(0).name());
        assertEquals("5511977776666", preview.contacts().get(0).phone());
        assertEquals("Ana Nova", preview.contacts().get(1).name());
        assertEquals("5511988887777", preview.contacts().get(1).phone());
    }

    @Test
    void importCreatesOnlySelectedContacts() {
        Client existing = new Client();
        existing.setId(UUID.randomUUID());
        existing.setName("Camila Ferreira");
        existing.setWhatsapp("11991001003");
        existing.setActive(true);
        when(clientRepository.findAll()).thenReturn(List.of(existing));
        when(whatsAppClient.findContacts())
                .thenReturn(List.of(
                        new WhatsAppContact("5511991001003@s.whatsapp.net", "Camila", false),
                        new WhatsAppContact("5511988887777@s.whatsapp.net", "Ana Nova", false),
                        new WhatsAppContact("5511977776666@s.whatsapp.net", "Beatriz Mock", false),
                        new WhatsAppContact("5511988887777@s.whatsapp.net", "Ana duplicada", false),
                        new WhatsAppContact("5541996047556@s.whatsapp.net", "Felipe", false),
                        new WhatsAppContact("1203630123@g.us", "Grupo da clínica", true),
                        new WhatsAppContact("status@broadcast", "Status", false)));

        ClientDtos.ImportWhatsAppResponse result =
                service.importWhatsAppContacts(List.of("5511988887777", "5541996047556", "11991001003"));

        assertEquals(1, result.created());
        assertEquals(1, result.matched());
        assertEquals(1, result.skippedDuplicate());
        assertEquals(1, result.skippedFelipe());
        assertEquals(0, result.skippedInvalid());

        ArgumentCaptor<Client> saved = ArgumentCaptor.forClass(Client.class);
        verify(clientRepository, times(1)).save(saved.capture());
        assertEquals("Ana Nova", saved.getValue().getName());
        assertEquals("5511988887777", saved.getValue().getWhatsapp());
        verify(clientRepository, never()).save(existing);
    }

    @Test
    void importIgnoresUnselectedContacts() {
        when(clientRepository.findAll()).thenReturn(List.of());
        when(whatsAppClient.findContacts())
                .thenReturn(List.of(
                        new WhatsAppContact("5511988887777@s.whatsapp.net", "Ana Nova", false),
                        new WhatsAppContact("5511977776666@s.whatsapp.net", "Beatriz Mock", false)));

        ClientDtos.ImportWhatsAppResponse result = service.importWhatsAppContacts(List.of("11 97777-6666"));

        assertEquals(1, result.created());
        ArgumentCaptor<Client> saved = ArgumentCaptor.forClass(Client.class);
        verify(clientRepository, times(1)).save(saved.capture());
        assertEquals("Beatriz Mock", saved.getValue().getName());
        assertEquals("5511977776666", saved.getValue().getWhatsapp());
    }

    @Test
    void importRequiresAtLeastOneSelectedPhone() {
        ApiException error = assertThrows(ApiException.class, () -> service.importWhatsAppContacts(List.of()));
        assertEquals("Selecione ao menos um contato para importar.", error.getMessage());
        verify(whatsAppClient, never()).findContacts();
        verify(clientRepository, never()).save(any());
    }

    @Test
    void previewRefusesWhenWhatsAppSessionIsNotImportable() {
        when(whatsAppClient.findContacts())
                .thenThrow(ApiException.badRequest("Conecte o WhatsApp da clínica antes de importar os contatos."));

        ApiException error = assertThrows(ApiException.class, () -> service.previewWhatsAppContacts());
        assertEquals("Conecte o WhatsApp da clínica antes de importar os contatos.", error.getMessage());
        verify(clientRepository, never()).findAll();
        verify(clientRepository, never()).save(any());
    }

    @Test
    void importRefusesWhenConnectedSessionHasNoOwnerNumber() {
        when(whatsAppClient.findContacts())
                .thenThrow(ApiException.badRequest(
                        "O WhatsApp conectado não informou o número da sessão. Reconecte antes de importar os contatos."));

        ApiException error =
                assertThrows(ApiException.class, () -> service.importWhatsAppContacts(List.of("5511988887777")));
        assertEquals(
                "O WhatsApp conectado não informou o número da sessão. Reconecte antes de importar os contatos.",
                error.getMessage());
        verify(clientRepository, never()).save(any());
    }

    @Test
    void importReactivatesSoftDeletedClientWithSamePhone() {
        Client inactive = new Client();
        inactive.setId(UUID.randomUUID());
        inactive.setName("Ana Importada");
        inactive.setWhatsapp("5511988887777");
        inactive.setActive(false);
        when(clientRepository.findAll()).thenReturn(List.of(inactive));
        when(whatsAppClient.findContacts())
                .thenReturn(List.of(new WhatsAppContact("5511988887777@s.whatsapp.net", "Ana Nova", false)));

        ClientDtos.WhatsAppImportPreviewResponse preview = service.previewWhatsAppContacts();
        assertEquals(1, preview.contacts().size());
        assertEquals("5511988887777", preview.contacts().get(0).phone());

        ClientDtos.ImportWhatsAppResponse result = service.importWhatsAppContacts(List.of("5511988887777"));

        assertEquals(1, result.created());
        assertEquals(0, result.matched());
        assertTrue(inactive.isActive());
        assertEquals("Ana Importada", inactive.getName());
        verify(clientRepository).save(inactive);
    }

    @Test
    void importUsesPhoneWhenContactHasNoName() {
        when(clientRepository.findAll()).thenReturn(List.of());
        when(whatsAppClient.findContacts())
                .thenReturn(List.of(new WhatsAppContact("5511977776666@s.whatsapp.net", "  ", false)));

        service.importWhatsAppContacts(List.of("5511977776666"));

        ArgumentCaptor<Client> saved = ArgumentCaptor.forClass(Client.class);
        verify(clientRepository).save(saved.capture());
        assertEquals("5511977776666", saved.getValue().getName());
    }
}
