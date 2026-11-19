# Estética Deichmann

MVP interno de **agenda, clientes e procedimentos** para a dona da Estética Deichmann, com lembrete WhatsApp 24h antes via Evolution API.

Stack: **Spring Boot + PostgreSQL + Spring Security + Scheduler** · **Next.js (PT-BR)** · Evolution API (stub se env ausente).

## Estrutura

```
backend/          API Spring Boot (Java 21)
frontend/         App Next.js
docker-compose.yml  PostgreSQL
```

## Pré-requisitos

- Java 21+
- Maven 3.8+
- Node.js 20+
- Docker (para Postgres) **ou** PostgreSQL local

## Subir o banco

```bash
docker compose up -d
```

Credenciais padrão: `deichmann` / `deichmann`, database `estetica_deichmann`, porta `5432`.

## Backend

```bash
cd backend
mvn spring-boot:run
```

API em `http://localhost:8080`.

### Seed (ao iniciar)

| Campo | Valor |
|-------|--------|
| E-mail da dona | `dona@esteticadeichmann.com.br` |
| Senha | `deichmann123` |
| Nome | Carol (saudação na Agenda: “Bem-vinda, Carol”) |
| Profissional | Ana Deichmann (seg–sex 09:00–18:00) |

### Variáveis úteis

Ver `backend/.env.example`. Evolution:

```bash
export EVOLUTION_API_URL=https://sua-evolution
export EVOLUTION_API_KEY=...
export EVOLUTION_INSTANCE=...
```

Sem essas variáveis, o envio de WhatsApp **simula sucesso (stub)** e registra log.

## Frontend

```bash
cd frontend
cp .env.example .env.local   # se necessário
npm install
npm run dev
```

App em `http://localhost:3000` → login → Agenda.

Por padrão o frontend chama **same-origin** `/api/*` (rewrite no Next → Spring). Assim login/agenda funcionam no tunnel Cloudflare sem apontar para `localhost` no celular.

```bash
# frontend/.env.local — deixe vazio (ou copie .env.example)
NEXT_PUBLIC_API_URL=
BACKEND_URL=http://127.0.0.1:8080
```

Só defina `NEXT_PUBLIC_API_URL=http://localhost:8080` se quiser falar com a API **direto** (sem proxy).

## Escopo MVP

- Login exclusivo da dona (JWT)
- 1 profissional (recurso da agenda)
- Clientes, procedimentos, agendamentos com conflito
- Registro de atendimento (anotações + recomendação)
- Status de lembrete WhatsApp + tela de falhas / reenvio
- **Sem** financeiro

Telas: `/login`, `/agenda`, `/clientes`, `/procedimentos`, `/profissional`, `/lembretes` (detalhes no doc de telas do projeto).

## API (resumo)

| Método | Rota | Descrição |
|--------|------|-----------|
| POST | `/api/auth/login` | Login |
| GET | `/api/clients` | Lista / busca |
| CRUD | `/api/procedures` | Procedimentos |
| GET/PUT | `/api/professional` | Profissional + horários |
| GET | `/api/appointments/agenda?from=&to=` | Agenda |
| POST/PUT | `/api/appointments` | Criar / remarcar |
| POST | `/api/appointments/{id}/confirm\|complete\|cancel\|no-show` | Status |
| GET | `/api/reminders` | Lembretes WA |
| POST | `/api/reminders/{id}/resend` | Reenviar |

Job Spring (`app.reminder.cron`, default a cada 5 min) envia lembretes com `reminderScheduledFor <= agora`.
