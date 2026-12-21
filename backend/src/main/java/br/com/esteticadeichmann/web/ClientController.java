package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.ClientImportService;
import br.com.esteticadeichmann.service.ClientService;
import br.com.esteticadeichmann.web.dto.ClientDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private final ClientService clientService;
    private final ClientImportService clientImportService;

    public ClientController(ClientService clientService, ClientImportService clientImportService) {
        this.clientService = clientService;
        this.clientImportService = clientImportService;
    }

    @GetMapping("/import-whatsapp")
    public ClientDtos.WhatsAppImportPreviewResponse previewWhatsApp() {
        return clientImportService.previewWhatsAppContacts();
    }

    @PostMapping("/import-whatsapp")
    public ClientDtos.ImportWhatsAppResponse importWhatsApp(
            @Valid @RequestBody ClientDtos.ImportWhatsAppRequest request) {
        return clientImportService.importWhatsAppContacts(request.phones());
    }

    @GetMapping
    public List<ClientDtos.ClientResponse> list(@RequestParam(required = false) String q) {
        return clientService.list(q);
    }

    @GetMapping("/{id}")
    public ClientDtos.ClientDetailResponse get(@PathVariable UUID id) {
        return clientService.get(id);
    }

    @PostMapping
    public ClientDtos.ClientResponse create(@Valid @RequestBody ClientDtos.ClientRequest request) {
        return clientService.create(request);
    }

    @PutMapping("/{id}")
    public ClientDtos.ClientResponse update(
            @PathVariable UUID id, @Valid @RequestBody ClientDtos.ClientRequest request) {
        return clientService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        clientService.delete(id);
    }
}
