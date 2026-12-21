package br.com.esteticadeichmann.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Jwt jwt = new Jwt();
    private final Cors cors = new Cors();
    private final Seed seed = new Seed();
    private final Evolution evolution = new Evolution();
    private final Reminder reminder = new Reminder();
    private final Birthday birthday = new Birthday();
    private final Packages packages = new Packages();

    public Jwt getJwt() {
        return jwt;
    }

    public Cors getCors() {
        return cors;
    }

    public Seed getSeed() {
        return seed;
    }

    public Evolution getEvolution() {
        return evolution;
    }

    public Reminder getReminder() {
        return reminder;
    }

    public Birthday getBirthday() {
        return birthday;
    }

    public Packages getPackages() {
        return packages;
    }

    public static class Jwt {
        private String secret;
        private long expirationMs = 86400000;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }
    }

    public static class Cors {
        private String allowedOrigins = "http://localhost:3000";

        public String getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(String allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class Seed {
        private String ownerUsername;
        private String ownerEmail;
        private String ownerPassword;
        private String ownerInviteCode;
        /**
         * Admin secret for forgot-password. Empty falls back to {@link #ownerInviteCode}.
         * Prefer a distinct strong value in production so the first-access invite is not a
         * standing reset secret after Carol already knows it.
         */
        private String ownerPasswordResetCode;
        private String ownerName;
        private String testOwnerUsername;
        private String testOwnerPassword;
        private String testOwnerName;
        private String professionalName;

        public String getOwnerUsername() {
            return ownerUsername;
        }

        public void setOwnerUsername(String ownerUsername) {
            this.ownerUsername = ownerUsername;
        }

        public String getOwnerEmail() {
            return ownerEmail;
        }

        public void setOwnerEmail(String ownerEmail) {
            this.ownerEmail = ownerEmail;
        }

        public String getOwnerPassword() {
            return ownerPassword;
        }

        public void setOwnerPassword(String ownerPassword) {
            this.ownerPassword = ownerPassword;
        }

        public String getOwnerInviteCode() {
            return ownerInviteCode;
        }

        public void setOwnerInviteCode(String ownerInviteCode) {
            this.ownerInviteCode = ownerInviteCode;
        }

        public String getOwnerPasswordResetCode() {
            return ownerPasswordResetCode;
        }

        public void setOwnerPasswordResetCode(String ownerPasswordResetCode) {
            this.ownerPasswordResetCode = ownerPasswordResetCode;
        }

        public String getOwnerName() {
            return ownerName;
        }

        public void setOwnerName(String ownerName) {
            this.ownerName = ownerName;
        }

        public String getTestOwnerUsername() {
            return testOwnerUsername;
        }

        public void setTestOwnerUsername(String testOwnerUsername) {
            this.testOwnerUsername = testOwnerUsername;
        }

        public String getTestOwnerPassword() {
            return testOwnerPassword;
        }

        public void setTestOwnerPassword(String testOwnerPassword) {
            this.testOwnerPassword = testOwnerPassword;
        }

        public String getTestOwnerName() {
            return testOwnerName;
        }

        public void setTestOwnerName(String testOwnerName) {
            this.testOwnerName = testOwnerName;
        }

        public String getProfessionalName() {
            return professionalName;
        }

        public void setProfessionalName(String professionalName) {
            this.professionalName = professionalName;
        }
    }

    public static class Evolution {
        private String baseUrl;
        private String apiKey;
        private String instance;

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getInstance() {
            return instance;
        }

        public void setInstance(String instance) {
            this.instance = instance;
        }

        public boolean isConfigured() {
            return baseUrl != null && !baseUrl.isBlank()
                    && apiKey != null && !apiKey.isBlank()
                    && instance != null && !instance.isBlank();
        }
    }

    public static class Reminder {
        private String cron = "0 */5 * * * *";
        private int lookAheadHours = 24;

        public String getCron() {
            return cron;
        }

        public void setCron(String cron) {
            this.cron = cron;
        }

        public int getLookAheadHours() {
            return lookAheadHours;
        }

        public void setLookAheadHours(int lookAheadHours) {
            this.lookAheadHours = lookAheadHours;
        }
    }

    public static class Birthday {
        private String cron = "0 0 9 * * *";

        public String getCron() {
            return cron;
        }

        public void setCron(String cron) {
            this.cron = cron;
        }
    }

    public static class Packages {
        /** Days paused before a package appears in Carol's follow-up queue (default ~1.5 months). */
        private int pausedFollowUpDays = 45;

        public int getPausedFollowUpDays() {
            return pausedFollowUpDays;
        }

        public void setPausedFollowUpDays(int pausedFollowUpDays) {
            this.pausedFollowUpDays = pausedFollowUpDays;
        }
    }
}
