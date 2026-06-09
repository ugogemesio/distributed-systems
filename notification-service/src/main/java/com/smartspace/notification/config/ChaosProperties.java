package com.smartspace.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chaos")
public class ChaosProperties {

    private Latency latency = new Latency();
    private Cpu cpu = new Cpu();
    private Kafka kafka = new Kafka();
    private Logs logs = new Logs();
    private Timeout timeout = new Timeout();

    public Latency getLatency() {
        return latency;
    }

    public void setLatency(Latency latency) {
        this.latency = latency;
    }

    public Cpu getCpu() {
        return cpu;
    }

    public void setCpu(Cpu cpu) {
        this.cpu = cpu;
    }

    public Kafka getKafka() {
        return kafka;
    }

    public void setKafka(Kafka kafka) {
        this.kafka = kafka;
    }

    public Logs getLogs() {
        return logs;
    }

    public void setLogs(Logs logs) {
        this.logs = logs;
    }

    public Timeout getTimeout() {
        return timeout;
    }

    public void setTimeout(Timeout timeout) {
        this.timeout = timeout;
    }

    public static class Latency {
        private int minSeconds = 3;
        private int maxSeconds = 10;

        public int getMinSeconds() {
            return minSeconds;
        }

        public void setMinSeconds(int minSeconds) {
            this.minSeconds = minSeconds;
        }

        public int getMaxSeconds() {
            return maxSeconds;
        }

        public void setMaxSeconds(int maxSeconds) {
            this.maxSeconds = maxSeconds;
        }
    }

    public static class Cpu {
        private int durationSeconds = 5;

        public int getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(int durationSeconds) {
            this.durationSeconds = durationSeconds;
        }
    }

    public static class Kafka {
        private int maxAttempts = 3;
        private long backoffMillis = 300;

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

    public static class Logs {
        private int burstSize = 25;

        public int getBurstSize() {
            return burstSize;
        }

        public void setBurstSize(int burstSize) {
            this.burstSize = burstSize;
        }
    }

    public static class Timeout {
        private int durationSeconds = 7;
        private long thresholdMillis = 5000;

        public int getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(int durationSeconds) {
            this.durationSeconds = durationSeconds;
        }

        public long getThresholdMillis() {
            return thresholdMillis;
        }

        public void setThresholdMillis(long thresholdMillis) {
            this.thresholdMillis = thresholdMillis;
        }
    }
}
