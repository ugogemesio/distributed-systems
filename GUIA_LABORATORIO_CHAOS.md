# Guia de Utilização — Laboratório de Chaos Engineering

## Visão Geral

Este laboratório simula falhas controladas em um sistema de microserviços composto por:

- **checkin-service** (porta 8082) — CRUD de check-ins, integração com MongoDB, Kafka e AI via gRPC
- **notification-service** (porta 8085) — consome eventos Kafka e expõe endpoints de chaos engineering
- **ai-service** (porta 8086 / gRPC 9091) — gera recomendações para cada check-in criado
- **Prometheus** (porta 9090) — coleta métricas dos três serviços a cada 15 segundos
- **Grafana** (porta 3000) — interface principal de observabilidade

A cada `POST /api/checkins`, o sistema executa três ações em paralelo:
1. Salva o check-in no MongoDB
2. Publica um evento no Kafka → consumido pelo notification-service
3. Chama o **ai-service via gRPC** (síncrono) para gerar uma recomendação

---

## Pré-requisitos

Com todos os containers rodando:

```bash
docker compose up --build
```

Verifique se todos estão saudáveis:

```bash
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```

---

## Passo 1 — Abra as interfaces

Abra as três abas no browser:

| Interface | URL |
|---|---|
| Grafana | http://localhost:3000 |
| Swagger checkin-service | http://localhost:8082/swagger-ui.html |
| Swagger notification-service | http://localhost:8085/swagger-ui.html |

**No Grafana:**
- Login: `admin` / `admin`
- Navegue até **Dashboards → Chaos Lab – Notification Service**
- Configure o range para **Last 15 minutes**
- Confirme que o auto-refresh está em **10s** (já vem configurado)

---

## Passo 2 — Estabeleça o baseline (estado normal)

No Swagger do **checkin-service**, dispare `POST /api/checkins` algumas vezes:

```json
{
  "userId": "alice",
  "location": "Sala-101"
}
```

```json
{
  "userId": "bob",
  "location": "Lab-A"
}
```

**O que acontece internamente:**
- checkin-service salva no MongoDB, publica no Kafka e chama o ai-service via gRPC
- notification-service consome o evento do Kafka
- A recomendação do AI aparece nos logs do checkin-service

**No Grafana:** todos os contadores de chaos ficam em **0 (verde)**. Este é o seu baseline — estado saudável do sistema.

Confirme que o AI está respondendo:

```bash
docker logs trabalho2-checkin-service-1 2>&1 | grep "AI recommendation"
```

---

## Passo 3 — Cenário: Latência

**Objetivo:** injetar delay aleatório (3–10s) e observar o impacto nos percentis.

1. No Swagger do **notification-service**, clique em `GET /chaos/latency` → **Try it out** → **Execute**
2. Enquanto aguarda a resposta (leva até 10 segundos), crie um novo check-in no Swagger do checkin-service

**No Grafana, observe:**
- **"Latência Injetada – Percentis"** — linhas p50/p95/p99 sobem
- **"Latência Máxima Recente"** — gauge muda de verde para amarelo (≥3s) ou vermelho (≥8s)

**Verifique o AI:**

```bash
docker logs trabalho2-checkin-service-1 2>&1 | grep -E "AI recommendation|Erro ao consultar AI"
```

> A latência no notification-service não bloqueia o AI — são caminhos independentes.

---

## Passo 4 — Cenário: CPU Spike

**Objetivo:** saturar CPU com cálculos intensivos e observar concorrência.

1. No Swagger do **notification-service**, dispare `GET /chaos/cpu` — sem esperar a resposta, abra outra aba e dispare mais 2 vezes
2. Imediatamente crie 3 check-ins seguidos no Swagger do checkin-service

**No Grafana, observe:**
- **"CPU Spikes Ativos (concorrência)"** — contador sobe para 2 ou 3 (amarelo ≥2, vermelho ≥5)
- **"Duração do CPU Spike – p50/p95"** — curvas de duração dos spikes

**Verifique o AI:**

```bash
docker logs trabalho2-checkin-service-1 2>&1 | grep -E "AI recommendation|Erro ao consultar AI"
```

> Com CPU estressada no notification-service, o ai-service (processo separado) ainda responde normalmente, pois está em um container diferente.

---

## Passo 5 — Cenário: Falha no Kafka

**Objetivo:** simular falhas de entrega de mensagens Kafka com retries.

1. No Swagger do **notification-service**, dispare `GET /chaos/kafka`
2. Enquanto o endpoint processa (3 tentativas × 300ms), crie um check-in no checkin-service

**No Grafana, observe:**
- **"Kafka – Tentativas vs Falhas (rate/min)"** — linha de falhas sobe
- **"Taxa de Falha Kafka (%)"** — sobe para 100% durante o cenário (vermelho ≥50%)

> O AI usa gRPC, não Kafka. A falha de Kafka é completamente transparente para o ai-service.

---

## Passo 6 — Cenário: Timeout (mais crítico)

**Objetivo:** simular um sleep de 7 segundos acima do threshold de 5 segundos, gerando HTTP 504.

1. No Swagger do **notification-service**, dispare `GET /chaos/timeout`
2. Observe o Grafana enquanto aguarda a resposta

**No Grafana, observe:**
- **"Duração do Timeout Simulado – p50/p95"** — linha cruza a faixa de threshold (linha vermelha tracejada em 5s)
- **"Taxa de Timeouts (eventos/min)"** — linha vermelha sobe
- **"Timeouts (total)"** no topo — muda de verde para **laranja**

**Verifique os logs:**

```bash
docker logs trabalho2-notification-service-1 2>&1 | grep -i "timeout\|ChaosTimeout"
```

---

## Passo 7 — Cenário: Burst de Logs + Erro HTTP 500

**Objetivo:** sobrecarregar o sistema de logs e injetar erros HTTP.

1. No Swagger do **notification-service**, dispare `GET /chaos/logs` (gera 25 logs de erro em sequência)
2. Logo após, dispare `GET /chaos/error`

**No Grafana, observe:**
- **"Eventos de Log de Erro Gerados"** — spike brusco (25 eventos de uma vez)
- **"Taxa de Erros HTTP 500 Injetados"** — linha vermelha
- **"Erros Injetados (total)"** no topo — muda para **vermelho**

---

## Passo 8 — Estresse completo no AI

**Objetivo:** criar múltiplos check-ins simultâneos enquanto o chaos está ativo e observar o comportamento do ai-service.

Com o chaos ativo (CPU spike ou latência injetada), execute no terminal:

```bash
for i in {1..10}; do
  curl -s -X POST http://localhost:8082/api/checkins \
    -H "Content-Type: application/json" \
    -d "{\"userId\":\"user$i\",\"location\":\"Sala-$i\"}" &
done
wait
```

**Verifique quantas recomendações chegaram:**

```bash
docker logs trabalho2-checkin-service-1 2>&1 | grep -c "AI recommendation"
docker logs trabalho2-checkin-service-1 2>&1 | grep -c "Erro ao consultar AI"
```

> O `onErrorResume` no checkin-service absorve falhas do AI silenciosamente — o check-in é criado mesmo se o AI falhar. Os logs revelam o comportamento real.

---

## Referência rápida — Endpoints de Chaos

Todos em `http://localhost:8085` — suportam o header opcional `X-Correlation-ID` para rastreamento nos logs.

| Endpoint | Comportamento | Config |
|---|---|---|
| `GET /chaos/error` | Lança exceção → HTTP 500 imediato | — |
| `GET /chaos/latency` | Delay aleatório antes de responder | 3–10 segundos |
| `GET /chaos/cpu` | Loop matemático intensivo | 5 segundos |
| `GET /chaos/kafka` | 3 tentativas de entrega Kafka falhando | 300ms backoff |
| `GET /chaos/logs` | Gera erros em sequência no log | 25 logs |
| `GET /chaos/timeout` | Dorme acima do threshold → HTTP 504 | 7s / threshold 5s |

---

## Referência rápida — Painéis do Grafana

| Painel | Métrica observada | Threshold de alerta |
|---|---|---|
| Erros Injetados (total) | `chaos_error_total` | Vermelho ≥1 |
| Timeouts (total) | `chaos_timeout_total` | Laranja ≥1 |
| CPU Spikes Ativos | `chaos_cpu_spike_active` | Amarelo ≥1, Vermelho ≥3 |
| Falhas Kafka (total) | `chaos_kafka_delivery_failures_total` | Vermelho ≥1 |
| Log Bursts (total) | `chaos_logs_error_burst_total` | Laranja ≥1 |
| Latência Injetada p50/p95/p99 | `chaos_latency_duration_seconds_bucket` | — |
| Latência Máxima Recente | `chaos_latency_duration_seconds_max` | Amarelo ≥3s, Vermelho ≥8s |
| CPU Spike Duração p50/p95 | `chaos_cpu_spike_duration_seconds_bucket` | — |
| CPU Spikes Concorrentes | `chaos_cpu_spike_active` | Amarelo ≥2, Vermelho ≥5 |
| Kafka Tentativas vs Falhas | `chaos_kafka_delivery_attempts_total` / `failures` | — |
| Taxa de Falha Kafka (%) | ratio attempts/failures | Amarelo ≥20%, Vermelho ≥50% |
| Log Burst rate/min | `chaos_logs_error_burst_total` rate | — |
| Timeout Duração p50/p95 | `chaos_timeout_duration_seconds` | Threshold fixo em 5s |
| Taxa de Timeouts/min | `chaos_timeout_total` rate | — |
| Taxa de Erros 500/min | `chaos_error_total` rate | — |

---

## Impacto do Chaos no AI — Resumo

| Cenário Chaos | Grafana mostra | AI é afetado? |
|---|---|---|
| Latência | Percentis sobem | Não — caminho independente |
| CPU spike | Concorrência ativa | Indiretamente se o host saturar |
| Kafka failure | Taxa de falha 100% | Não — AI usa gRPC, não Kafka |
| Timeout 504 | Linha cruza threshold de 5s | Não diretamente |
| Error 500 | Contador vermelho | Não |
| 10 checkins simultâneos | Todos os painéis acumulados | Sim — gRPC bloqueante pode atrasar |
