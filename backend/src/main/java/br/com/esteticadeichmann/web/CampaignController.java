package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.CampaignService;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/campaigns")
public class CampaignController {

    private final CampaignService campaignService;

    public CampaignController(CampaignService campaignService) {
        this.campaignService = campaignService;
    }

    @GetMapping
    public List<MessageDtos.CampaignSummaryResponse> list() {
        return campaignService.list();
    }

    @GetMapping("/{id}")
    public MessageDtos.CampaignDetailResponse get(@PathVariable UUID id) {
        return campaignService.get(id);
    }

    @PostMapping
    public MessageDtos.CampaignDetailResponse create(@Valid @RequestBody MessageDtos.CampaignCreateRequest request) {
        return campaignService.createAndSend(request);
    }
}
