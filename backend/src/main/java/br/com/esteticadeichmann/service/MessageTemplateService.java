package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.MessageTemplate;
import br.com.esteticadeichmann.repository.MessageTemplateRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageTemplateService {

    private final MessageTemplateRepository messageTemplateRepository;

    public MessageTemplateService(MessageTemplateRepository messageTemplateRepository) {
        this.messageTemplateRepository = messageTemplateRepository;
    }

    @Transactional(readOnly = true)
    public MessageDtos.TemplateResponse getBirthdayTemplate() {
        MessageTemplate template = requireBirthday();
        return toResponse(template);
    }

    @Transactional
    public MessageDtos.TemplateResponse updateBirthdayTemplate(MessageDtos.TemplateUpdateRequest request) {
        MessageTemplate template = requireBirthday();
        String body = request.body().trim();
        if (body.isBlank()) {
            throw ApiException.badRequest("Texto do template não pode ser vazio");
        }
        if (body.length() > 2000) {
            throw ApiException.badRequest("Texto do template muito longo (máx. 2000)");
        }
        template.setBody(body);
        return toResponse(messageTemplateRepository.save(template));
    }

    @Transactional(readOnly = true)
    public String resolveBirthdayBody() {
        return requireBirthday().getBody();
    }

    public static String personalize(String template, String clientName, String procedureName) {
        String out = template == null ? "" : template;
        out = out.replace("{nome}", clientName == null ? "" : clientName);
        if (procedureName != null) {
            out = out.replace("{procedimento}", procedureName);
        } else {
            out = out.replace("{procedimento}", "");
        }
        return out;
    }

    private MessageTemplate requireBirthday() {
        return messageTemplateRepository
                .findByCodeIgnoreCase(MessageDtos.BIRTHDAY_TEMPLATE_CODE)
                .orElseThrow(() -> ApiException.notFound("Template de aniversário não encontrado"));
    }

    private MessageDtos.TemplateResponse toResponse(MessageTemplate template) {
        return new MessageDtos.TemplateResponse(
                template.getCode(),
                template.getBody(),
                template.getUpdatedAt() == null ? null : template.getUpdatedAt().toString());
    }
}
