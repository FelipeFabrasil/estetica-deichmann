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

    @Scheduled(cron = "${app.reminder.cron:0 */5 * * * *}")
    public void sendDueReminders() {
        reminderService.processDueReminders();
    }
}
