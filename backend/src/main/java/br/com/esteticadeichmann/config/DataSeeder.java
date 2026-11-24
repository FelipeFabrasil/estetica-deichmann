package br.com.esteticadeichmann.config;

import br.com.esteticadeichmann.domain.MessageTemplate;
import br.com.esteticadeichmann.domain.OwnerUser;
import br.com.esteticadeichmann.domain.PackageTemplate;
import br.com.esteticadeichmann.domain.Professional;
import br.com.esteticadeichmann.domain.WorkHours;
import br.com.esteticadeichmann.repository.MessageTemplateRepository;
import br.com.esteticadeichmann.repository.OwnerUserRepository;
import br.com.esteticadeichmann.repository.PackageTemplateRepository;
import br.com.esteticadeichmann.repository.ProfessionalRepository;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import java.time.LocalTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final OwnerUserRepository ownerUserRepository;
    private final ProfessionalRepository professionalRepository;
    private final MessageTemplateRepository messageTemplateRepository;
    private final PackageTemplateRepository packageTemplateRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public DataSeeder(
            OwnerUserRepository ownerUserRepository,
            ProfessionalRepository professionalRepository,
            MessageTemplateRepository messageTemplateRepository,
            PackageTemplateRepository packageTemplateRepository,
            PasswordEncoder passwordEncoder,
            AppProperties properties) {
        this.ownerUserRepository = ownerUserRepository;
        this.professionalRepository = professionalRepository;
        this.messageTemplateRepository = messageTemplateRepository;
        this.packageTemplateRepository = packageTemplateRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedOwner();
        seedProfessional();
        seedBirthdayTemplate();
        seedPackageTemplates();
    }

    private void seedBirthdayTemplate() {
        if (messageTemplateRepository.findByCodeIgnoreCase(MessageDtos.BIRTHDAY_TEMPLATE_CODE).isPresent()) {
            return;
        }
        MessageTemplate template = new MessageTemplate();
        template.setCode(MessageDtos.BIRTHDAY_TEMPLATE_CODE);
        template.setBody(MessageDtos.DEFAULT_BIRTHDAY_BODY);
        messageTemplateRepository.save(template);
        log.info("Template de aniversário WhatsApp criado");
    }

    private void seedOwner() {
        String email = properties.getSeed().getOwnerEmail();
        String desiredName = properties.getSeed().getOwnerName();
        var existing = ownerUserRepository.findByEmailIgnoreCase(email);
        if (existing.isPresent()) {
            OwnerUser owner = existing.get();
            if (desiredName != null && !desiredName.equals(owner.getName())) {
                owner.setName(desiredName);
                ownerUserRepository.save(owner);
                log.info("Nome da dona seed atualizado para: {}", desiredName);
            }
            return;
        }
        OwnerUser owner = new OwnerUser();
        owner.setEmail(email);
        owner.setName(desiredName);
        owner.setPasswordHash(passwordEncoder.encode(properties.getSeed().getOwnerPassword()));
        ownerUserRepository.save(owner);
        log.info("Usuário dona seed criado: {} ({})", email, desiredName);
    }

    private void seedPackageTemplates() {
        if (packageTemplateRepository.count() > 0) {
            return;
        }
        PackageTemplate weekly8 = new PackageTemplate();
        weekly8.setName("Pacote 8 sessões (semanal)");
        weekly8.setSessionCount(8);
        weekly8.setNotes("Sessões semanais ≈ 2 meses. Pausável pela Carol.");
        weekly8.setActive(true);
        packageTemplateRepository.save(weekly8);

        PackageTemplate monthly4 = new PackageTemplate();
        monthly4.setName("Pacote 4 sessões");
        monthly4.setSessionCount(4);
        monthly4.setNotes("Pacote curto — frequência combinada com a cliente.");
        monthly4.setActive(true);
        packageTemplateRepository.save(monthly4);
        log.info("Modelos de pacote seed criados");
    }

    private void seedProfessional() {
        String desiredName = properties.getSeed().getProfessionalName();
        // Rename legacy seed ("Ana Deichmann") without wiping the DB volume.
        for (Professional existing : professionalRepository.findAll()) {
            if ("Ana Deichmann".equalsIgnoreCase(existing.getName())
                    && desiredName != null
                    && !desiredName.equals(existing.getName())) {
                existing.setName(desiredName);
                professionalRepository.save(existing);
                log.info("Profissional seed renomeado: Ana Deichmann → {}", desiredName);
            }
        }
        if (professionalRepository.count() > 0) {
            return;
        }
        Professional professional = new Professional();
        professional.setName(desiredName);
        professional.setActive(true);
        for (int day = 1; day <= 5; day++) {
            WorkHours hours = new WorkHours();
            hours.setProfessional(professional);
            hours.setDayOfWeek(day);
            hours.setStartTime(LocalTime.of(9, 0));
            hours.setEndTime(LocalTime.of(18, 0));
            hours.setActive(true);
            professional.getWorkHours().add(hours);
        }
        professionalRepository.save(professional);
        log.info("Profissional seed criado: {}", professional.getName());
    }
}
