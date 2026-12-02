package br.com.esteticadeichmann.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.PackageDtos;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClientServiceTest {

    private ClientRepository clientRepository;
    private AppointmentRepository appointmentRepository;
    private ClientPackageService clientPackageService;
    private AppointmentService appointmentService;
    private ClientService service;
    private Client client;

    @BeforeEach
    void setUp() {
        clientRepository = mock(ClientRepository.class);
        appointmentRepository = mock(AppointmentRepository.class);
        clientPackageService = mock(ClientPackageService.class);
        appointmentService = mock(AppointmentService.class);
        service = new ClientService(
                clientRepository, appointmentRepository, clientPackageService, appointmentService);

        client = new Client();
        client.setId(UUID.randomUUID());
        client.setName("Maria Silva");
        client.setWhatsapp("11988887777");
        client.setActive(true);

        when(clientRepository.findById(client.getId())).thenReturn(Optional.of(client));
        when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void deleteSoftDeletesAndHandlesRelatedData() {
        UUID pkgId = UUID.randomUUID();
        when(clientPackageService.list(client.getId(), "ativo"))
                .thenReturn(List.of(activePackage(pkgId)));
        when(appointmentService.cancelUpcomingForClient(eq(client.getId()), any()))
                .thenReturn(2);

        service.delete(client.getId());

        assertFalse(client.isActive());
        verify(appointmentService).cancelUpcomingForClient(client.getId(), "Cliente excluído");
        verify(clientPackageService).pause(pkgId);
        verify(clientRepository).save(client);
    }

    @Test
    void deleteIsIdempotentWhenAlreadyInactive() {
        client.setActive(false);

        service.delete(client.getId());

        verify(appointmentService, never()).cancelUpcomingForClient(any(), any());
        verify(clientPackageService, never()).list(any(), any());
        verify(clientRepository, never()).save(any());
    }

    @Test
    void getRejectsInactiveClient() {
        client.setActive(false);

        ApiException ex = assertThrows(ApiException.class, () -> service.get(client.getId()));
        assertTrue(ex.getMessage().contains("não encontrado"));
    }

    private static PackageDtos.ClientPackageResponse activePackage(UUID id) {
        return new PackageDtos.ClientPackageResponse(
                id,
                UUID.randomUUID(),
                "Maria",
                "11988887777",
                UUID.randomUUID(),
                "Pacote facial",
                null,
                null,
                "ativo",
                LocalDate.now(),
                null,
                4,
                1,
                null,
                null);
    }
}
