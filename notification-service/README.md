# Notification Service

## Visão geral

O `notification-service` é um microsserviço reativo projetado para consumir eventos Kafka publicados pelo `checkin-service` e executar ações assíncronas de notificação.

Ele foi construído com:
- Java 21
- Spring Boot 3
- Spring WebFlux
- Apache Kafka
- Reactor (Flux / Mono)
- Resilience4j / Circuit Breaker
- Observabilidade com Actuator e Prometheus

## Padrão arquitetural

- Event-driven, desacoplado e preparado para escalabilidade horizontal
- Consumidor Kafka reativo usando `reactor-kafka`
- Propagação de `traceId` para logs estruturados
- Preparado para Kubernetes com probes, readiness/liveness e métricas
- Preparado para DLQ e retry

## Estrutura de pacotes

- `com.smartspace.notification.config`
- `com.smartspace.notification.consumer`
- `com.smartspace.notification.service`
- `com.smartspace.notification.dto`
- `com.smartspace.notification.client`
- `com.smartspace.notification.exception`
- `com.smartspace.notification.util`
- `com.smartspace.notification.health`
- `src/main/resources`

## Endpoints de observabilidade

- `/actuator/health`
- `/actuator/info`
- `/actuator/prometheus`

## Payload de evento Kafka esperado

```json
{
  "eventType": "CHECKIN_CREATED",
  "timestamp": "2026-05-16T10:00:00Z",
  "traceId": "abc-123",
  "payload": {
    "userId": "10",
    "location": "Academia Centro",
    "status": "CHECKED_IN"
  }
}
```

## Executando localmente

1. Inicie o Kafka e o Zookeeper:

```bash
docker compose up -d
```

2. Construa o projeto:

```bash
./gradlew clean bootJar
```

3. Inicie o serviço:

```bash
docker compose up --build notification-service
```

## Decisões arquiteturais

- **Reativo**: o serviço consome eventos Kafka usando `reactor-kafka` e processa cada evento com `Mono`/`Flux`.
- **Desacoplamento**: Kafka isola `checkin-service` e `notification-service` para permitir deploy independente.
- **Escalabilidade**: múltiplas réplicas Kubernetes podem consumir o mesmo tópico com diferentes `group.id`.
- **Observabilidade**: Actuator e Prometheus permitem monitorar liveness, readiness e métricas.
- **Logs estruturados**: `traceId` é propagado via MDC e exibido nos logs.

## Como o serviço escala no Kubernetes

- O serviço é stateless e pode ser replicado horizontalmente.
- O `group.id` Kafka garante que várias instâncias compartilhem o processamento dos tópicos.
- Health checks permitem o controlador do Kubernetes gerenciar readiness e liveness.

## Como o Kafka desacopla os microsserviços

- O `checkin-service` publica eventos em tópicos Kafka.
- O `notification-service` consome esses eventos de forma assíncrona.
- Não há dependência direta entre os serviços: apenas contratos de evento.

## Observabilidade e preparação para produção

- Exposição de métricas Prometheus
- Actuator para saúde e informações do aplicativo
- Probes HTTP prontas para integração com Kubernetes
- Configuração de retry e circuit breaker pronta para expansão
