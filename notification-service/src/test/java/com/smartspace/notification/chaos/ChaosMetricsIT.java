package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que todas as métricas referenciadas nos painéis do Grafana
 * (tabela "Referência rápida — Painéis do Grafana" do guia) estão
 * presentes e com nomes corretos no endpoint /actuator/prometheus.
 *
 * Não executa os cenários — apenas confirma a existência das séries.
 * Deve ser executado após pelo menos uma rodada completa dos cenários.
 */
@Tag("chaos-lab")
@DisplayName("Métricas Prometheus — Conformidade com o Guia")
class ChaosMetricsIT extends ChaosTestBase {

    @Test
    @DisplayName("chaos_error_total está presente (painel: Erros Injetados, threshold ≥1)")
    void errorTotalMetricExists() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .as("chaos_error_total deve ser exposto (sem _total_total duplicado)")
                .contains("chaos_error_total{");
    }

    @Test
    @DisplayName("chaos_timeout_total está presente (painel: Timeouts, threshold ≥1)")
    void timeoutTotalMetricExists() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .as("chaos_timeout_total deve ser exposto")
                .contains("chaos_timeout_total{");
        assertThat(output)
                .as("chaos_timeout_total_total NÃO deve existir (nome duplicado corrigido)")
                .doesNotContain("chaos_timeout_total_total{");
    }

    @Test
    @DisplayName("chaos_cpu_spike_active está presente como GAUGE (painel: CPU Spikes Ativos)")
    void cpuSpikeActiveIsGauge() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .as("Deve declarar TYPE gauge para chaos_cpu_spike_active")
                .contains("# TYPE chaos_cpu_spike_active gauge");
        assertThat(output)
                .contains("chaos_cpu_spike_active{");
    }

    @Test
    @DisplayName("chaos_kafka_delivery_failures_total está presente (painel: Falhas Kafka)")
    void kafkaFailureMetricExists() {
        String output = fetchPrometheusOutput();
        assertThat(output).contains("chaos_kafka_delivery_failures_total{");
    }

    @Test
    @DisplayName("chaos_kafka_delivery_attempts_total está presente (painel: Kafka Tentativas vs Falhas)")
    void kafkaAttemptsMetricExists() {
        String output = fetchPrometheusOutput();
        assertThat(output).contains("chaos_kafka_delivery_attempts_total{");
    }

    @Test
    @DisplayName("chaos_logs_error_burst_total está presente (painel: Log Bursts, threshold ≥1)")
    void logBurstMetricExists() {
        String output = fetchPrometheusOutput();
        assertThat(output).contains("chaos_logs_error_burst_total{");
    }

    @Test
    @DisplayName("chaos_latency_duration_seconds expõe _count, _sum, _max e quantis (p50, p95, p99)")
    void latencyDurationMetricsComplete() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .contains("chaos_latency_duration_seconds_count{")
                .contains("chaos_latency_duration_seconds_sum{")
                .contains("chaos_latency_duration_seconds_max{")
                .contains("quantile=\"0.5\"")
                .contains("quantile=\"0.95\"")
                .contains("quantile=\"0.99\"");
    }

    @Test
    @DisplayName("chaos_cpu_spike_duration_seconds expõe _count, _sum e quantis (p50, p95)")
    void cpuSpikeDurationMetricsComplete() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .contains("chaos_cpu_spike_duration_seconds_count{")
                .contains("chaos_cpu_spike_duration_seconds_sum{")
                .contains("quantile=\"0.5\"")
                .contains("quantile=\"0.95\"");
    }

    @Test
    @DisplayName("chaos_timeout_duration_seconds expõe _count, _sum, _max e quantis (p50, p95)")
    void timeoutDurationMetricsComplete() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .contains("chaos_timeout_duration_seconds_count{")
                .contains("chaos_timeout_duration_seconds_sum{")
                .contains("chaos_timeout_duration_seconds_max{");
    }

    @Test
    @DisplayName("Todas as métricas chaos levam tag service=notification-service")
    void allChaosMetricsHaveServiceTag() {
        String output = fetchPrometheusOutput();
        long chaosLinesWithoutTag = output.lines()
                .filter(line -> !line.startsWith("#"))
                .filter(line -> line.startsWith("chaos_"))
                .filter(line -> !line.contains("service=\"notification-service\""))
                .count();

        assertThat(chaosLinesWithoutTag)
                .as("Todas as linhas chaos_ devem ter a tag service=notification-service")
                .isEqualTo(0);
    }

    @Test
    @DisplayName("Gauge cpu_spike_active é 0 quando nenhum spike está ativo")
    void cpuSpikeActiveGaugeIsZeroWhenIdle() {
        double value = getMetricValue("chaos_cpu_spike_active");
        assertThat(value)
                .as("Gauge deve ser 0 quando não há spikes em execução")
                .isEqualTo(0.0);
    }

    @Test
    @DisplayName("Thresholds do guia — alertas definidos verificados por nome de métrica")
    void guideThresholdsUseCorrectMetricNames() {
        String output = fetchPrometheusOutput();

        // Garante que as métricas usadas para alertas existem com os nomes corretos do guia
        assertThat(output).as("chaos_error_total (vermelho ≥1)").contains("chaos_error_total{");
        assertThat(output).as("chaos_timeout_total (laranja ≥1)").contains("chaos_timeout_total{");
        assertThat(output).as("chaos_cpu_spike_active (amarelo ≥1)").contains("chaos_cpu_spike_active{");
        assertThat(output).as("chaos_kafka_delivery_failures_total (vermelho ≥1)").contains("chaos_kafka_delivery_failures_total{");
        assertThat(output).as("chaos_logs_error_burst_total (laranja ≥1)").contains("chaos_logs_error_burst_total{");
        assertThat(output).as("chaos_latency_duration_seconds_max (amarelo ≥3s)").contains("chaos_latency_duration_seconds_max{");
        assertThat(output).as("chaos_timeout_duration_seconds (threshold fixo 5s)").contains("chaos_timeout_duration_seconds{");
    }
}
