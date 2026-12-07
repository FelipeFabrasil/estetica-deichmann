# Deploy Estética Deichmann — Render.com

Stack no Render (Blueprint `render.yaml` na raiz):

| Recurso | Nome Blueprint | Runtime | Porta / health |
|---------|----------------|---------|----------------|
| Postgres | `estetica-deichmann-db` | managed (free) | interno |
| API Spring | `estetica-deichmann-api` | Docker (`backend/Dockerfile`) | `PORT` → Spring; health `GET /api/health` |
| Next.js | `estetica-deichmann-web` | Docker (`frontend/Dockerfile`) | `PORT` → Node; health `GET /` |

Segredos **nunca** vão no Git: use o Dashboard (Environment) ou o prompt do Blueprint (`sync: false`).

Este caminho é paralelo ao retry OCI — não mexe na VM Oracle.

---

## Limites do free tier (leia antes)

1. **Spin-down**: web services free dormem após ~15 min sem tráfego. O primeiro hit depois disso demora (cold start). A API Java costuma demorar mais que o Next.
2. **RAM Java**: free = **512 MB**. Spring Boot + JRE pode tomar **OOM** no boot ou sob carga. Se o deploy falhar ou reiniciar em loop, no Dashboard → API → **Instance Type** → **`1c-2g` (Standard / 2 GB)** e redeploy.
3. **Postgres free**: 1 GB disco, sem retenção longa — ok para MVP; faça backup/upgrade antes de dados reais da clínica.
4. **Região**: Blueprint usa `oregon` (Render não tem São Paulo).
5. **Rede privada no free**: free web services **não recebem** tráfego privado. Por isso o Blueprint aponta `BACKEND_URL` para a URL **pública** da API (`RENDER_EXTERNAL_URL`), não para `hostport`.

---

## Fix imediato (502 no `/api` — já está no ar)

Se `https://…-web.onrender.com/api/health` devolve `502` / `API indisponível: fetch failed` mas a API pública responde `200`:

1. Dashboard → serviço **estetica-deichmann-web** → **Environment**
2. Edite / adicione **`BACKEND_URL`** = `https://estetica-deichmann-api.onrender.com`  
   (sem barra no final; use o hostname real da API se for diferente)
3. **Save Changes** → **Manual Deploy** → **Deploy latest commit** (ou “Clear build cache & deploy” se o env não aplicar)
4. Teste de novo: `https://estetica-deichmann-web.onrender.com/api/health` → `{"status":"ok"}`

Depois do merge deste fix no Blueprint, um **Blueprint sync** (ou redeploy) realinha `BACKEND_URL` via `fromService` → `RENDER_EXTERNAL_URL` e você pode deixar o valor gerenciado pelo Blueprint.

---

## Caminho rápido (Blueprint + GitHub)

### 1. Conta e repo

1. Abra [dashboard.render.com](https://dashboard.render.com) → **Get Started** / sign up.
2. Conecte a conta **GitHub** e autorize o repo `estetica-deichmann` (ou o fork que você usa).
3. Faça merge do PR com `render.yaml` + este doc na branch `main` (ou aponte o Blueprint para a branch do PR só para testar).

### 2. New → Blueprint

1. **New** → **Blueprint**.
2. Selecione o repositório e a branch (`main`).
3. Render detecta `render.yaml` na raiz.
4. Confirme os três recursos: DB + `estetica-deichmann-api` + `estetica-deichmann-web`.
5. No prompt de **OWNER_INVITE_CODE**, cole um código forte (Carol usa no primeiro login). **Não** reutilize o default de desenvolvimento.
6. Apply / Create Blueprint e aguarde o primeiro build (API Maven + Next demoram vários minutos).

### 3. Conferir env / secrets

No serviço **API** → **Environment**:

| Variável | Origem | Notas |
|----------|--------|--------|
| `DATABASE_URL` | `fromDatabase` → `connectionString` | `postgres://…` (ou `postgresql://…`). O `docker-entrypoint.sh` converte para JDBC e preenche `DATABASE_USER` / `DATABASE_PASSWORD`. |
| `JWT_SECRET` | `generateValue` | Gerado pelo Render; pode rotacionar no Dashboard. |
| `OWNER_INVITE_CODE` | você (sync: false) | Convite do primeiro acesso da Carol. |
| `CORS_ORIGINS` | URL pública do web (`RENDER_EXTERNAL_URL`) | Útil se o browser falar com a API pública; com proxy same-origin `/api` quase não precisa. |
| `JAVA_OPTS` | Blueprint | Heap conservador no free; ajuste se subir o plano. |
| `EVOLUTION_API_URL` | você (sync: false) | Base URL pública da Evolution na VPS (ex.: `https://evo.seudominio.com`). Sem barra final. A API no Render **precisa alcançar** esse host (firewall/DNS). |
| `EVOLUTION_API_KEY` | você (sync: false) | Mesma `AUTHENTICATION_API_KEY` da Evolution. |
| `EVOLUTION_INSTANCE` | você (sync: false) | Nome exato da instância (ex.: `carol` ou `estetica-deichmann`). Se não existir, o app cria com `qrcode: true` + `WHATSAPP-BAILEYS`. |

Se **qualquer** `EVOLUTION_*` faltar, o card WhatsApp mostra “Não configurado” e os envios ficam em stub.

Opcional (nativo / debug, **não** obrigatório com o entrypoint):

- `SPRING_DATASOURCE_URL` = JDBC já convertido  
- `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD`

No serviço **web** → **Environment**:

| Variável | Origem | Notas |
|----------|--------|--------|
| `BACKEND_URL` | `fromService` → `RENDER_EXTERNAL_URL` da API | Ex.: `https://estetica-deichmann-api.onrender.com`. Lida em **runtime** pelo proxy Next (`src/app/api/[...path]/route.ts`). Em planos pagos (API recebe rede privada) dá para usar `hostport` (`svc:10000`); no free **não**. |
| `NEXT_PUBLIC_API_URL` | vazio | Browser usa same-origin `/api`. |

### 4. Health e URL

1. API: `https://estetica-deichmann-api.onrender.com/api/health` → `{"status":"ok"}` (hostname real no Dashboard).
2. Web: abra a URL do serviço **estetica-deichmann-web** → tela de login.
3. Primeiro acesso: e-mail seed (`dona@esteticadeichmann.com.br` salvo se não mudou) + **OWNER_INVITE_CODE** → criar senha.

### 5. Atualizações depois do merge

Push em `main` (com auto-deploy ligado) redeploya. Ou Dashboard → serviço → **Manual Deploy**.

---

## Alternativa: serviços manuais (sem Blueprint)

1. **New** → **PostgreSQL** → plan Free → anote/internal connection string.
2. **New** → **Web Service** → repo → **Docker** → Root/Dockerfile = `backend/` → health `/api/health`.
   - Env: cole `DATABASE_URL` do Postgres; `JWT_SECRET`; `OWNER_INVITE_CODE`; `CORS_ORIGINS` = URL do frontend (pode criar depois e editar).
3. **New** → **Web Service** → Docker → `frontend/` → health `/`.
   - Env: `BACKEND_URL` = `https://…-api.onrender.com` (URL pública da API). No free tier **não** use o endereço privado/`hostport`.
4. Abra a URL do frontend.

---

## Troubleshooting

| Sintoma | O que checar |
|---------|----------------|
| API crash / OOM | Instance type → `1c-2g`; logs JVM; `JAVA_OPTS` |
| API unhealthy | Logs JDBC/SSL; `DATABASE_URL` presente; hit `/api/health` |
| Frontend 502 em `/api` | `BACKEND_URL` deve ser a URL **pública** `https://…-api.onrender.com` no free; confirme no Environment do web; API acordada (wake free tier) |
| CORS no browser | Só se `NEXT_PUBLIC_API_URL` aponta pra API pública; ajuste `CORS_ORIGINS` |
| Cold start lento | Normal no free; upgrade ou ping periódico (fora do escopo) |
| Convite / JWT | Só no Dashboard; nunca commit |

WhatsApp / Evolution: defina as três `EVOLUTION_*` **no serviço `estetica-deichmann-api`** (não no web). Depois de salvar, faça **Manual Deploy** da API. Em `/lembretes` → card WhatsApp, Carol conecta pelo QR. Se `POST /api/whatsapp/connect` falhar, a API deve responder **400/502 com `message` JSON clara** (não 500 genérico); confira URL/key/nome da instância e se a VPS Evolution (ex. v2.3.8) está acessível a partir do Render (Oregon).

Deploy Fly / OCI: ver `docs/deploy-fly.md` e `docs/deploy-oracle-cloud.md` (caminhos separados).

**Migração para Hostinger VPS** (quando o Postgres free expirar ou quiser Evolution 24/7): ver `docs/deploy-hostinger.md`.
