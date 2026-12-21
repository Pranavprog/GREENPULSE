package com.greenpulse.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "greenpulse")
public class GreenPulseProperties {

    private Security security = new Security();
    private Integrations integrations = new Integrations();
    private Carbon carbon = new Carbon();

    public Security getSecurity() { return security; }
    public void setSecurity(Security security) { this.security = security; }
    public Integrations getIntegrations() { return integrations; }
    public void setIntegrations(Integrations integrations) { this.integrations = integrations; }
    public Carbon getCarbon() { return carbon; }
    public void setCarbon(Carbon carbon) { this.carbon = carbon; }

    public static class Security {
        private String jwtSecret;
        private long jwtExpirationMs = 86400000L;

        public String getJwtSecret() { return jwtSecret; }
        public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
        public long getJwtExpirationMs() { return jwtExpirationMs; }
        public void setJwtExpirationMs(long jwtExpirationMs) { this.jwtExpirationMs = jwtExpirationMs; }
    }

    public static class Integrations {
        private Docker docker = new Docker();
        private Jenkins jenkins = new Jenkins();
        private Slack slack = new Slack();
        private Terraform terraform = new Terraform();

        public Docker getDocker() { return docker; }
        public void setDocker(Docker docker) { this.docker = docker; }
        public Jenkins getJenkins() { return jenkins; }
        public void setJenkins(Jenkins jenkins) { this.jenkins = jenkins; }
        public Slack getSlack() { return slack; }
        public void setSlack(Slack slack) { this.slack = slack; }
        public Terraform getTerraform() { return terraform; }
        public void setTerraform(Terraform terraform) { this.terraform = terraform; }
    }

    public static class Docker {
        private String host = "http://localhost:2375";
        private boolean enabled = true;

        public String getHost() { return host; }
        public void setHost(String host) { this.host = host; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class Jenkins {
        private String url = "http://localhost:8085";
        private String username = "admin";
        private String apiToken = "";

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getApiToken() { return apiToken; }
        public void setApiToken(String apiToken) { this.apiToken = apiToken; }
    }

    public static class Slack {
        private String webhookUrl = "";
        private String channel = "#greenpulse-alerts";

        public String getWebhookUrl() { return webhookUrl; }
        public void setWebhookUrl(String webhookUrl) { this.webhookUrl = webhookUrl; }
        public String getChannel() { return channel; }
        public void setChannel(String channel) { this.channel = channel; }
    }

    public static class Terraform {
        private String workingDir = "../terraform";
        private String binary = "terraform";

        public String getWorkingDir() { return workingDir; }
        public void setWorkingDir(String workingDir) { this.workingDir = workingDir; }
        public String getBinary() { return binary; }
        public void setBinary(String binary) { this.binary = binary; }
    }

    public static class Carbon {
        private String defaultRegion = "IN-SOUTH";
        private double defaultIntensity = 708.0;
        private double defaultPue = 1.58;

        public String getDefaultRegion() { return defaultRegion; }
        public void setDefaultRegion(String defaultRegion) { this.defaultRegion = defaultRegion; }
        public double getDefaultIntensity() { return defaultIntensity; }
        public void setDefaultIntensity(double defaultIntensity) { this.defaultIntensity = defaultIntensity; }
        public double getDefaultPue() { return defaultPue; }
        public void setDefaultPue(double defaultPue) { this.defaultPue = defaultPue; }
    }
}
