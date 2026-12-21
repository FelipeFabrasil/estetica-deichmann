# Estética Deichmann

MVP interno de **agenda, clientes e procedimentos** para a dona da Estética Deichmann, com WhatsApp via Evolution API:

- lembrete de agendamento WhatsApp (dia/horário configuráveis em `/lembretes`)
- felicitações de **aniversário** (job diário)
- **campanhas / ofertas** manuais
- importar contatos do WhatsApp conectado em `/clientes` (cria ou casa pelo telefone; ignora repetidos e o número do Felipe)

Stack: **Spring Boot + PostgreSQL + Spring Security + Scheduler** · **Next.js (PT-BR)** · Evolution API (stub se env ausente).

## Estrutura

```
backend/          API Spring Boot (Java 21) + Dockerfile + fly.toml
frontend/         App Next.js + Dockerfile + fly.toml
docs/             Guias (WhatsApp / Evolution / Fly / Render / Hostinger)
docker-compose.yml  PostgreSQL local (+ Evolution opcional, profile evolution)
docker-compose.prod.yml  Stack VPS (API + web + Postgres + Evolution + Caddy)
.env.example        Chaves EVOLUTION_* alinhadas ao compose
.env.production.example  Modelo de segredos para VPS / Hostinger
deploy/Caddyfile    HTTPS (Let’s Encrypt) para produção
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

### Evolution API (Docker, opcional)

Por padrão o compose sobe **só o Postgres**. Para WhatsApp real:

```bash
cp .env.example .env   # ajuste EVOLUTION_API_KEY
docker compose --profile evolution up -d
```

Evolution fica em `http://127.0.0.1:8081` (Spring continua em `:8080`), com Postgres da Evolution em `:5433` e Redis em `:6380` (bridge + portas publicadas — ok no Docker Desktop Windows). Guia completo (criar instância, QR, env do Spring, testes, troubleshooting): **[docs/guia-whatsapp-evolution.md](./docs/guia-whatsapp-evolution.md)**.

## Backend

```bash
cd backend
mvn spring-boot:run
```

API em `http://localhost:8080`.

### Seed (ao iniciar)

| Campo | Valor |
|-------|--------|
| Usuário da dona | `carol` |
| Senha (Carol) | **Carol cria no primeiro acesso** (não use mais `deichmann123` como caminho normal) |
| Código de convite | `carol-primeira-senha` (env `OWNER_INVITE_CODE`) |
| Nome | Carol (saudação na home: “Bem-vinda, Carol”) |
| Usuário de teste | `felipe` / senha `teste123` (env `SEED_TEST_OWNER_*`) |
| E-mail (opcional) | `dona@esteticadeichmann.com.br` — secundário; login é por usuário |
| Profissional | Carolina Deichmann (seg–sex 09:00–18:00) |
| Template aniversário | PT-BR com Carol / Estética Deichmann (`{nome}`) |

#### Primeiro acesso da Carol (criar senha)

1. Abra o app → tela de login → usuário `carol` → **Continuar**.
2. No primeiro acesso aparece **Criar senha**: código de convite + nova senha + confirmação.
3. Felipe passa o código (padrão de desenvolvimento): **`carol-primeira-senha`**.
4. Depois disso o login é só usuário + a senha que ela escolheu. A saudação continua “Bem-vinda, Carol”.

#### Login de teste (Felipe)

Usuário `felipe` / senha `teste123` — pronto para demos (pode trocar depois).

Em produção, defina um código forte: `OWNER_INVITE_CODE=...` (veja `backend/.env.example`). Bancos antigos que ainda tinham a senha seed `deichmann123` são migrados automaticamente para o fluxo de criar senha na próxima subida da API. O seed também preenche a coluna `username` em linhas antigas (encontradas pelo e-mail legado).

#### Esqueci minha senha

O app **não tem mailer** (SMTP). A redefinição **não exige e-mail**:

1. Login → **Esqueci minha senha** → informe o usuário.
2. Se o usuário ainda não criou senha, o fluxo volta para o primeiro acesso.
3. Se `felipe` (ou outro usuário) **não tem e-mail**, a tela avisa isso com clareza e pede o código administrativo.
4. Se `carol` tem e-mail, a tela também avisa que o envio de e-mail não está configurado e pede o mesmo código.
5. Código + nova senha + confirmação → entra no sistema. A senha nova **nunca** é devolvida pela API.

Código usado no reset:

- Se `OWNER_PASSWORD_RESET_CODE` estiver definido, só esse código vale.
- Se estiver vazio, o reset usa `OWNER_INVITE_CODE` (mesmo do primeiro acesso).

**Felipe deve configurar na VPS** (`.env`, nunca no Git):

1. `OWNER_INVITE_CODE` forte (já obrigatório no compose).
2. Recomendado: `OWNER_PASSWORD_RESET_CODE` **diferente** do convite, para o código do primeiro acesso da Carol não continuar servindo de reset. Passe o valor no compose da API (`OWNER_PASSWORD_RESET_CODE` em `docker-compose.vps.yml` / `docker-compose.prod.yml`) e recrie o container.

Hash da senha na API: **BCrypt** (`BCryptPasswordEncoder` do Spring Security, força padrão 10). A coluna é `owner_users.password_hash`.

Se `mvn spring-boot:run` falhar após o PR de primeiro acesso com erro em `must_change_password` / `owner_users` (volume Postgres já existente), puxe a correção que adiciona a coluna como **nullable** (segura para linhas existentes) e suba de novo. Alternativa rápida: `docker compose down -v && docker compose up -d` (apaga o volume local).

Ao reiniciar a API, o seed renomeia automaticamente `Ana Deichmann` → `Carolina Deichmann` se ainda existir no banco. Se você cadastrou profissionais extras pela UX multi (PR #16), a agenda usa só o primeiro; para limpar de vez: `docker compose down -v && docker compose up -d` e suba a API de novo.

### Evolution API (WhatsApp)

Configure no ambiente ou em `backend/.env.example` (espelhe as chaves de `.env` na raiz se usou o profile `evolution`):

| Variável | Descrição |
|----------|-----------|
| `EVOLUTION_API_URL` | Base URL da Evolution (local: `http://127.0.0.1:8081`) |
| `EVOLUTION_API_KEY` | API key (`apikey` header; mesma do compose) |
| `EVOLUTION_INSTANCE` | Nome da instância WhatsApp (ex.: `estetica-deichmann`) |

Comportamento:

- **Todas preenchidas** → envio real via `POST /message/sendText/{instance}`.
- **Qualquer uma vazia** → **modo stub**: loga a mensagem, marca envio como sucesso e grava nota `stub: Evolution API não configurada` (lembretes, aniversários e campanhas).

Passo a passo (Docker, QR, testes): [docs/guia-whatsapp-evolution.md](./docs/guia-whatsapp-evolution.md).

Cron opcional:

| Variável | Default | Uso |
|----------|---------|-----|
| `REMINDER_CRON` | `0 */5 * * * *` | Poller de lembretes de agendamento (a cada 5 min) |
| `BIRTHDAY_CRON` | `0 0 9 * * *` | Aniversários (09:00 America/Sao_Paulo) |

### Testar em stub mode

1. Deixe `EVOLUTION_*` vazias (padrão).
2. Suba API + frontend.
3. **Lembretes de agendamento**: em `/lembretes` defina dia/horário (padrão: 1 dia antes às 09:00); crie agendamento à frente o bastante; aguarde o job ou acompanhe a fila.
4. **Aniversários**: cadastre cliente com `birthDate` = hoje → em `/lembretes` aba Aniversários clique **Rodar agora (hoje)** (ou espere o cron) → status `enviado` + nota stub.
5. **Campanhas**: `/campanhas/nova` → escreva mensagem, escolha todas/selecionadas → envio imediato; detalhe mostra resultados/falhas (no stub, sucesso simulado).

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

O proxy `/api` roda em runtime (`src/app/api/[...path]/route.ts`) lendo `BACKEND_URL` — funciona no `next dev` e na imagem Docker/Fly sem rebuild ao mudar o host da API.

## Deploy no Fly.io

Produção recomendada: **Fly Postgres** + app **API** + app **frontend** (sem secrets no Git).

| App | Config | Porta interna |
|-----|--------|---------------|
| `estetica-deichmann-api` | `backend/fly.toml` + `backend/Dockerfile` | `8080` |
| `estetica-deichmann-web` | `frontend/fly.toml` + `frontend/Dockerfile` | `3000` |

Segredos via CLI (exemplos — valores reais só na sua máquina):

```bash
# API (após fly postgres attach, que já define DATABASE_URL)
fly secrets set JWT_SECRET="..." OWNER_INVITE_CODE="..." \
  CORS_ORIGINS="https://estetica-deichmann-web.fly.dev" \
  -a estetica-deichmann-api

# Frontend → API na rede privada Fly
fly secrets set BACKEND_URL="http://estetica-deichmann-api.internal:8080" \
  -a estetica-deichmann-web
```

Passo a passo completo (`fly auth`, `fly launch`, Postgres, deploy, health): **[docs/deploy-fly.md](./docs/deploy-fly.md)**.

## Deploy no Render.com

Alternativa ao Fly / OCI: Blueprint na raiz (`render.yaml`) — Postgres free + API Docker + frontend Docker (proxy `/api` via `BACKEND_URL`).

Passo a passo (GitHub → Blueprint → secrets → URL): **[docs/deploy-render.md](./docs/deploy-render.md)**.

Free tier dorme após idle; Java pode OOM em 512 MB — use plano `1c-2g` na API se precisar. Postgres free expira ~30 dias — migração recomendada: **Hostinger VPS** abaixo.

## Deploy na Hostinger (VPS)

Caminho recomendado para produção estável: VPS Ubuntu com Docker Compose + Caddy (HTTPS).

- **DB já em `/opt/estetica-db`** (caso atual, nginx multi-tenant): `docker-compose.vps.yml` + `.env.vps.example` + `deploy/nginx-estetica.conf` (sem Caddy; web em `127.0.0.1:3091`)
- VPS vazia (sobe Postgres + Evolution + Caddy): `docker-compose.prod.yml` + `.env.production.example`

Passo a passo: **[docs/deploy-hostinger.md](./docs/deploy-hostinger.md)**. Requer **VPS com SSH** (não hospedagem compartilhada).

## Escopo MVP

- Login exclusivo da dona (JWT); primeiro acesso com código de convite para criar senha; “Esqueci minha senha” com código administrativo (sem e-mail)
- 1 profissional da agenda (Carol / Carolina Deichmann — horários e bloqueios)
- Clientes, procedimentos, agendamentos com conflito
- Registro de atendimento (anotações + recomendação)
- Lembrete WhatsApp de agendamento (dia/horário configuráveis) + tela de falhas / reenvio
- Aniversário WhatsApp diário + template editável
- Campanhas / ofertas manuais (público total ou selecionado)
- **Sem** financeiro

Telas: `/login`, `/agenda`, `/clientes`, `/procedimentos`, `/profissional`, `/lembretes` (agendamentos + aniversários), `/campanhas`.

## API (resumo)

| Método | Rota | Descrição |
|--------|------|-----------|
| POST | `/api/auth/login` | Login com usuário + senha (após senha criada) |
| GET | `/api/auth/status?username=` | Se precisa criar senha no primeiro acesso |
| POST | `/api/auth/setup-password` | Criar senha com usuário + código de convite |
| POST | `/api/auth/forgot-password` | Inicia redefinição (mensagem; sem mailer) |
| POST | `/api/auth/reset-password` | Redefinir senha com usuário + código administrativo |
| GET | `/api/clients` | Lista / busca |
| CRUD | `/api/procedures` | Procedimentos |
| GET/PUT | `/api/professional` | Profissional único + horários / bloqueios |
| GET | `/api/appointments/agenda?from=&to=` | Agenda |
| POST/PUT | `/api/appointments` | Criar / remarcar |
| POST | `/api/appointments/{id}/confirm\|complete\|cancel\|no-show` | Status |
| GET | `/api/reminders` | Fila de lembretes WA de agendamento |
| GET/PUT | `/api/reminders/settings` | Dia/horário do lembrete (política da clínica) |
| POST | `/api/reminders/{id}/resend` | Reenviar lembrete |
| GET/PUT | `/api/birthdays/template` | Template aniversário |
| GET | `/api/birthdays` | Envios de aniversário |
| POST | `/api/birthdays/run` | Disparar job de hoje |
| POST | `/api/birthdays/{id}/resend` | Reenviar aniversário |
| GET/POST | `/api/campaigns` | Listar / criar+enviar campanha |
| GET | `/api/campaigns/{id}` | Detalhe + destinatárias |

Jobs Spring: `app.reminder.cron` (poller de agendamentos) e `app.birthday.cron` (aniversários). A política dia/horário do lembrete fica em `reminder_settings` (API `/api/reminders/settings`).
