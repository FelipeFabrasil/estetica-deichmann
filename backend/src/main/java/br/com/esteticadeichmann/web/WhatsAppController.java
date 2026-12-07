package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.WhatsAppConnectionService;
import br.com.esteticadeichmann.web.dto.WhatsAppDtos;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/whatsapp")
public class WhatsAppController {

    private final WhatsAppConnectionService whatsAppConnectionService;

    public WhatsAppController(WhatsAppConnectionService whatsAppConnectionService) {
        this.whatsAppConnectionService = whatsAppConnectionService;
    }

    @GetMapping("/status")
    public WhatsAppDtos.StatusResponse status() {
        return whatsAppConnectionService.status();
    }

    @PostMapping("/connect")
    public WhatsAppDtos.ConnectResponse connect(@RequestBody(required = false) WhatsAppDtos.ConnectRequest request) {
        return whatsAppConnectionService.connect(request);
    }

    @PostMapping("/logout")
    public WhatsAppDtos.LogoutResponse logout() {
        return whatsAppConnectionService.logout();
    }
}
