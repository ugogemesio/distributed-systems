# Projeto de Microserviços - Checkin, AI e Notificação

Este repositório contém três microsserviços integrados em uma arquitetura reativa e orientada a eventos:

- `checkin-service` -> responsável pelo fluxo de check-in/check-out e publicação de eventos Kafka
- `notification-service` -> consome eventos Kafka e trata notificações assíncronas
- `ai-service` -> serviço de apoio para recomendações via gRPC

O ponto de entrada do fluxo operacional começa em `checkin-service/src/main/java/uff/gemesio/ugo/checkin_service/controller/CheckinController.java`.

## Visão geral do fluxo

1. Um cliente faz uma requisição HTTP para o `checkin-service`.
2. O `CheckinController` expõe os endpoints REST em `/api/checkins`.
3. O controller delega a lógica para `CheckinServiceImpl`.
4. O serviço salva os dados reativos no MongoDB.
5. No caso de um check-in, o `checkin-service` publica um evento Kafka em `checkin-created`.
6. Também aciona o `ai-service` para obter recomendações complementares.
7. O `notification-service` consome os eventos Kafka e aciona notificações (e-mail, push, webhook, etc.).

## Serviços

### checkin-service

- Porta HTTP principal: `8082`
- Porta Actuator: `8083`
- Endpoints principais:
  - `POST /api/checkins`
  - `POST /api/checkins/checkout`
  - `GET /api/checkins/user/{userId}`
  - `GET /api/checkins/occupancy/{location}`
  - `GET /api/checkins/history/{location}`
- Fluxo chave: `CheckinController` -> `CheckinServiceImpl`
- Eventos Kafka:
  - `checkin-created`
  - `checkout-created`
  - `occupancy-updated`
- Persistência: MongoDB reativo

### notification-service

- Porta HTTP principal: `8085`
- Consome eventos Kafka publicados pelo `checkin-service`
- Preparado para escalabilidade horizontal e resiliência
- Documentação adicional em `notification-service/README.md`

### ai-service

- Porta HTTP principal: `8086`
- Porta gRPC: `9091`
- Fornece recomendações para o fluxo de check-in
- Integrado ao `checkin-service` via gRPC

## Infraestrutura e orquestração

O arquivo `docker-compose.yml` na raiz define os serviços:

- `mongo`
- `zookeeper`
- `kafka`
- `checkin-service`
- `notification-service`
- `ai-service`

## Como executar localmente

No diretório raiz:

```bash
docker compose up --build
```

Isso inicializa MongoDB, Zookeeper, Kafka e os três microsserviços.

## Configuração importante

Variáveis usadas pelo `checkin-service`:

- `MONGODB_URI`
- `KAFKA_BOOTSTRAP_SERVERS`
- `SPRING_APPLICATION_NAME`

### Tópicos Kafka configurados em `checkin-service`

- `spring.kafka.topic.checkin-created`
- `spring.kafka.topic.checkout-created`
- `spring.kafka.topic.occupancy-updated`

## Principais tecnologias

- Java 21
- Spring Boot 3
- Spring WebFlux
- Reactive MongoDB
- Apache Kafka
- Docker / Docker Compose
- gRPC
- Spring Actuator

## Observabilidade

Os serviços expõem endpoints Actuator para monitoração e saúde.

- `checkin-service`: `/actuator/health`, `/actuator/info`, `/actuator/prometheus`
- `notification-service`: `/actuator/health`, `/actuator/info`, `/actuator/prometheus`

## Estrutura do repositório

- `ai-service/`
- `checkin-service/`
- `notification-service/`
- `docker-compose.yml`

## Notas finais

O fluxo de negócio principal começa no controller do `checkin-service`. A partir dele, os dados são salvos no MongoDB, um evento Kafka é publicado e outras partes do sistema, como notificações e recomendações AI, são acionadas de forma assíncrona.
<img width="1998" height="1732" alt="image" src="https://github.com/user-attachments/assets/bb6007c7-c883-4495-a312-d899e57f81de" />

<img width="2377" height="304" alt="image" src="https://github.com/user-attachments/assets/de8227ec-9ed5-4f61-ba80-429919d6b2f1" />

<img width="2826" height="421" alt="image" src="https://github.com/user-attachments/assets/17667e92-f6e8-4ef9-8213-9954eaa59b00" />

<img width="2845" height="684" alt="image" src="https://github.com/user-attachments/assets/ec565911-e10a-4603-a185-4730bdf11913" />


<img width="3822" height="1654" alt="image" src="https://github.com/user-attachments/assets/2bfaee09-c398-4847-be02-62a7da4b18b3" />

