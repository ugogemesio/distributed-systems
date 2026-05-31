package com.smartspace.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "notification")
public class NotificationProperties {

    private Topics topics = new Topics();
    private Retry retry = new Retry();
    private Webhook webhook = new Webhook();

    public Topics getTopics() {
        return topics;
    }

    public void setTopics(Topics topics) {
        this.topics = topics;
    }

    public Retry getRetry() {
        return retry;
    }

    public void setRetry(Retry retry) {
        this.retry = retry;
    }

    public Webhook getWebhook() {
        return webhook;
    }

    public void setWebhook(Webhook webhook) {
        this.webhook = webhook;
    }

    public static class Topics {
        private String checkinCreated;
        private String checkoutCreated;
        private String dlq;

        public String getCheckinCreated() {
            return checkinCreated;
        }

        public void setCheckinCreated(String checkinCreated) {
            this.checkinCreated = checkinCreated;
        }

        public String getCheckoutCreated() {
            return checkoutCreated;
        }

        public void setCheckoutCreated(String checkoutCreated) {
            this.checkoutCreated = checkoutCreated;
        }

        public String getDlq() {
            return dlq;
        }

        public void setDlq(String dlq) {
            this.dlq = dlq;
        }
    }

    public static class Retry {
        private int maxAttempts = 3;
        private long backoffMillis = 500;

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public long getBackoffMillis() {
            return backoffMillis;
        }

        public void setBackoffMillis(long backoffMillis) {
            this.backoffMillis = backoffMillis;
        }
    }

    public static class Webhook {
        private String url;

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }
    }
}
