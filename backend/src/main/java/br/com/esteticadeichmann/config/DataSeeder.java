package br.com.esteticadeichmann.config;

import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.domain.ClientPackage;
import br.com.esteticadeichmann.domain.ClientPackageStatus;
import br.com.esteticadeichmann.domain.MessageTemplate;
import br.com.esteticadeichmann.domain.OwnerUser;
import br.com.esteticadeichmann.domain.PackageTemplate;
import br.com.esteticadeichmann.domain.Professional;
import br.com.esteticadeichmann.domain.ReminderSettings;
import br.com.esteticadeichmann.domain.WorkHours;
import br.com.esteticadeichmann.repository.ClientPackageRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.repository.MessageTemplateRepository;
import br.com.esteticadeichmann.repository.OwnerUserRepository;
import br.com.esteticadeichmann.repository.PackageTemplateRepository;
import br.com.esteticadeichmann.repository.ProfessionalRepository;
import br.com.esteticadeichmann.repository.ReminderSettingsRepository;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

    static final String WEEKLY_8_NAME = "Pacote 8 sessões (semanal)";
    static final String SHORT_4_NAME = "Pacote 4 sessões";
    /** Marker in ClientPackage.notes — keeps demo seed idempotent. */
    static final String DEMO_SEED_NOTE = "seed-demo-pacote";

    private final OwnerUserRepository ownerUserRepository;
    private final ProfessionalRepository professionalRepository;
    private final MessageTemplateRepository messageTemplateRepository;
    private final ReminderSettingsRepository reminderSettingsRepository;
    private final PackageTemplateRepository packageTemplateRepository;
    private final ClientRepository clientRepository;
    private final ClientPackageRepository clientPackageRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final Clock clock;

    public DataSeeder(
            OwnerUserRepository ownerUserRepository,
            ProfessionalRepository professionalRepository,
            MessageTemplateRepository messageTemplateRepository,
            ReminderSettingsRepository reminderSettingsRepository,
            PackageTemplateRepository packageTemplateRepository,
            ClientRepository clientRepository,
            ClientPackageRepository clientPackageRepository,
            PasswordEncoder passwordEncoder,
            AppProperties properties,
            Clock clock) {
        this.ownerUserRepository = ownerUserRepository;
        this.professionalRepository = professionalRepository;
        this.messageTemplateRepository = messageTemplateRepository;
        this.reminderSettingsRepository = reminderSettingsRepository;
        this.packageTemplateRepository = packageTemplateRepository;
        this.clientRepository = clientRepository;
        this.clientPackageRepository = clientPackageRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedCarolOwner();
        seedTestOwner();
        seedProfessional();
        seedBirthdayTemplate();
        seedReminderSettings();
        PackageTemplate weekly8 = seedPackageTemplates();
        seedDemoClientPackages(weekly8);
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

    private void seedReminderSettings() {
        if (reminderSettingsRepository.findSingleton().isPresent()) {
            return;
        }
        ReminderSettings settings = new ReminderSettings();
        settings.setDaysBefore(ReminderSettings.DEFAULT_DAYS_BEFORE);
        settings.setSendTime(ReminderSettings.DEFAULT_SEND_TIME);
        reminderSettingsRepository.save(settings);
        log.info(
                "Política de lembrete WhatsApp criada: {} dia(s) antes às {}",
                ReminderSettings.DEFAULT_DAYS_BEFORE,
                ReminderSettings.DEFAULT_SEND_TIME);
    }

    /**
     * Carol — login by username; first access still uses OWNER_INVITE_CODE.
     * Existing rows (pre-username) are found by legacy email and get username filled in.
     */
    private void seedCarolOwner() {
        String username = normalizeLogin(properties.getSeed().getOwnerUsername());
        String email = blankToNull(properties.getSeed().getOwnerEmail());
        String desiredName = properties.getSeed().getOwnerName();
        String seedPassword = properties.getSeed().getOwnerPassword();

        var existing = ownerUserRepository
                .findByUsernameIgnoreCase(username)
                .or(() -> email != null ? ownerUserRepository.findByEmailIgnoreCase(email) : java.util.Optional.empty());

        if (existing.isPresent()) {
            OwnerUser owner = existing.get();
            boolean changed = false;
            if (owner.getUsername() == null || !username.equalsIgnoreCase(owner.getUsername())) {
                owner.setUsername(username);
                changed = true;
                log.info("Username da dona seed definido: {}", username);
            }
            if (email != null && (owner.getEmail() == null || !email.equalsIgnoreCase(owner.getEmail()))) {
                owner.setEmail(email);
                changed = true;
            }
            if (desiredName != null && !desiredName.equals(owner.getName())) {
                owner.setName(desiredName);
                changed = true;
                log.info("Nome da dona seed atualizado para: {}", desiredName);
            }
            // Legacy seed password → first-access invite setup (Carol creates her own).
            if (owner.getPasswordHash() != null
                    && seedPassword != null
                    && !seedPassword.isBlank()
                    && passwordEncoder.matches(seedPassword, owner.getPasswordHash())) {
                owner.setPasswordHash(null);
                owner.setMustChangePassword(true);
                changed = true;
                log.info(
                        "Senha seed removida; {} deve criar senha com o código de convite (OWNER_INVITE_CODE)",
                        username);
            }
            if (changed) {
                ownerUserRepository.save(owner);
            }
            return;
        }

        OwnerUser owner = new OwnerUser();
        owner.setUsername(username);
        owner.setEmail(email);
        owner.setName(desiredName);
        owner.setPasswordHash(null);
        owner.setMustChangePassword(true);
        ownerUserRepository.save(owner);
        log.info(
                "Usuário dona seed criado sem senha (primeiro acesso com convite): {} ({})",
                username,
                desiredName);
    }

    /** Felipe / demo — ready password for local demos (does not overwrite a custom password). */
    private void seedTestOwner() {
        String username = normalizeLogin(properties.getSeed().getTestOwnerUsername());
        if (username == null || username.isBlank()) {
            return;
        }
        String desiredName = properties.getSeed().getTestOwnerName();
        String password = properties.getSeed().getTestOwnerPassword();
        if (password == null || password.isBlank()) {
            log.warn("SEED_TEST_OWNER_PASSWORD vazio — usuário de teste {} não criado", username);
            return;
        }

        var existing = ownerUserRepository.findByUsernameIgnoreCase(username);
        if (existing.isPresent()) {
            OwnerUser owner = existing.get();
            boolean changed = false;
            if (desiredName != null && !desiredName.equals(owner.getName())) {
                owner.setName(desiredName);
                changed = true;
            }
            // Only set password if missing (first-access leftover) — never overwrite a real password.
            if (owner.needsPasswordSetup()) {
                owner.setPasswordHash(passwordEncoder.encode(password));
                owner.setMustChangePassword(false);
                changed = true;
                log.info("Senha do usuário de teste {} definida (estava pendente)", username);
            }
            if (changed) {
                ownerUserRepository.save(owner);
            }
            return;
        }

        OwnerUser owner = new OwnerUser();
        owner.setUsername(username);
        owner.setEmail(null);
        owner.setName(desiredName != null ? desiredName : "Felipe");
        owner.setPasswordHash(passwordEncoder.encode(password));
        owner.setMustChangePassword(false);
        ownerUserRepository.save(owner);
        log.info("Usuário de teste seed criado: {} ({})", username, owner.getName());
    }

    private static String normalizeLogin(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        return value.trim().toLowerCase();
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private PackageTemplate seedPackageTemplates() {
        PackageTemplate weekly8 = packageTemplateRepository
                .findByNameIgnoreCase(WEEKLY_8_NAME)
                .orElseGet(() -> {
                    PackageTemplate t = new PackageTemplate();
                    t.setName(WEEKLY_8_NAME);
                    t.setSessionCount(8);
                    t.setNotes("Sessões semanais ≈ 2 meses. Pausável pela Carol.");
                    t.setActive(true);
                    return packageTemplateRepository.save(t);
                });

        if (packageTemplateRepository.findByNameIgnoreCase(SHORT_4_NAME).isEmpty()) {
            PackageTemplate monthly4 = new PackageTemplate();
            monthly4.setName(SHORT_4_NAME);
            monthly4.setSessionCount(4);
            monthly4.setNotes("Pacote curto — frequência combinada com a cliente.");
            monthly4.setActive(true);
            packageTemplateRepository.save(monthly4);
        }
        return weekly8;
    }

    private void seedDemoClientPackages(PackageTemplate weekly8) {
        int threshold = Math.max(1, properties.getPackages().getPausedFollowUpDays());
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);

        // ACTIVE — day-to-day list
        ensureDemoContract(
                "Marina Oliveira",
                "11991001001",
                weekly8,
                ClientPackageStatus.ACTIVE,
                today.minusWeeks(3),
                null,
                2);
        ensureDemoContract(
                "Beatriz Santos",
                "11991001002",
                weekly8,
                ClientPackageStatus.ACTIVE,
                today.minusWeeks(5),
                null,
                4);

        // PAUSED past follow-up threshold → bell / Retorno
        ensureDemoContract(
                "Camila Ferreira",
                "11991001003",
                weekly8,
                ClientPackageStatus.PAUSED,
                today.minusMonths(3),
                now.minusDays(threshold + 12),
                3);
        ensureDemoContract(
                "Juliana Costa",
                "11991001004",
                weekly8,
                ClientPackageStatus.PAUSED,
                today.minusMonths(4),
                now.minusDays(threshold + 25),
                1);
        ensureDemoContract(
                "Patrícia Almeida",
                "11991001005",
                weekly8,
                ClientPackageStatus.PAUSED,
                today.minusMonths(2),
                now.minusDays(threshold + 5),
                5);

        // PAUSED recently — appears in Pausado, not in follow-up/bell
        ensureDemoContract(
                "Larissa Mendes",
                "11991001006",
                weekly8,
                ClientPackageStatus.PAUSED,
                today.minusWeeks(6),
                now.minusDays(Math.max(1, threshold / 3)),
                2);

        log.info("Demo de pacotes de cliente verificada (idempotente)");
    }

    private void ensureDemoContract(
            String name,
            String whatsapp,
            PackageTemplate template,
            ClientPackageStatus status,
            LocalDate startedAt,
            LocalDateTime pausedAt,
            int sessionsUsed) {
        Client client = clientRepository
                .findByWhatsapp(whatsapp)
                .orElseGet(() -> {
                    Client c = new Client();
                    c.setName(name);
                    c.setWhatsapp(whatsapp);
                    c.setNotes("Cliente demo (seed) — pode editar ou apagar");
                    return clientRepository.save(c);
                });

        if (clientPackageRepository.existsByClientIdAndNotes(client.getId(), DEMO_SEED_NOTE)) {
            return;
        }

        ClientPackage contract = new ClientPackage();
        contract.setClient(client);
        contract.setPackageTemplate(template);
        contract.setStatus(status);
        contract.setStartedAt(startedAt);
        contract.setPausedAt(status == ClientPackageStatus.PAUSED ? pausedAt : null);
        contract.setSessionsTotal(template.getSessionCount());
        contract.setSessionsUsed(Math.min(sessionsUsed, template.getSessionCount()));
        contract.setNotes(DEMO_SEED_NOTE);
        clientPackageRepository.save(contract);
        log.info("Pacote demo criado: {} ({})", name, status);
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
