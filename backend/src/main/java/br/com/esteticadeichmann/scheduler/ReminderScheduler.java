package br.com.esteticadeichmann.scheduler;

import br.com.esteticadeichmann.service.ReminderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReminderScheduler {

    private final ReminderService reminderService;

    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    /** Every 5 minutes in America/Sao_Paulo (clinic local time; matches reminder_settings). */
    @Scheduled(cron = "${app.reminder.cron:0 */5 * * * *}", zone = "America/Sao_Paulo")
    public void sendDueReminders() {
        reminderService.processDueReminders();
    }
}
