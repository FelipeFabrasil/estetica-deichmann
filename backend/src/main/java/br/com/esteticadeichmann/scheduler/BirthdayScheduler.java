package br.com.esteticadeichmann.scheduler;

import br.com.esteticadeichmann.service.BirthdayService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BirthdayScheduler {

    private final BirthdayService birthdayService;

    public BirthdayScheduler(BirthdayService birthdayService) {
        this.birthdayService = birthdayService;
    }

    /** Daily at 09:00 America/Sao_Paulo (cron uses app timezone via JVM / spring). */
    @Scheduled(cron = "${app.birthday.cron:0 0 9 * * *}", zone = "America/Sao_Paulo")
    public void sendBirthdayMessages() {
        birthdayService.processTodaysBirthdays();
    }
}
