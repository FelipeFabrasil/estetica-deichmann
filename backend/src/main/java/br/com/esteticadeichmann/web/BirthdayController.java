package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.BirthdayService;
import br.com.esteticadeichmann.service.MessageTemplateService;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/birthdays")
public class BirthdayController {

    private final BirthdayService birthdayService;
    private final MessageTemplateService messageTemplateService;

    public BirthdayController(BirthdayService birthdayService, MessageTemplateService messageTemplateService) {
        this.birthdayService = birthdayService;
        this.messageTemplateService = messageTemplateService;
    }

    @GetMapping
    public List<MessageDtos.BirthdaySendResponse> list(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "todos") String status) {
        return birthdayService.list(year, status);
    }

    @GetMapping("/template")
    public MessageDtos.TemplateResponse getTemplate() {
        return messageTemplateService.getBirthdayTemplate();
    }

    @PutMapping("/template")
    public MessageDtos.TemplateResponse updateTemplate(@Valid @RequestBody MessageDtos.TemplateUpdateRequest request) {
        return messageTemplateService.updateBirthdayTemplate(request);
    }

    @PostMapping("/{id}/resend")
    public MessageDtos.BirthdaySendResponse resend(@PathVariable UUID id) {
        return birthdayService.resend(id);
    }

    /** Manual trigger — useful in stub/dev to force today's birthday sends. */
    @PostMapping("/run")
    public Map<String, Integer> runNow() {
        return Map.of("processed", birthdayService.processTodaysBirthdays());
    }
}
