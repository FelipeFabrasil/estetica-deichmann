# Deploy Estética Deichmann — Fly.io

Dois apps + Postgres gerenciado pela Fly:

| App | Pasta | URL típica |
|-----|-------|------------|
| API Spring | `backend/` | `https://estetica-deichmann-api.fly.dev` |
| Next.js | `frontend/` | `https://estetica-deichmann-web.fly.dev` |
| Postgres | Fly Postgres (attach na API) | só rede interna |

Segredos **nunca** vão no Git: use `fly secrets set`.

Pré-requisito no seu PC: [flyctl](https://fly.io/docs/hands-on/install-flyctl/) + conta (browser).

```powershell
# Windows (PowerShell) — instalar flyctl se ainda não tiver
powershell -Command "iwr https://fly.io/install.ps1 -useb | iex"
```

```bash
# macOS / Linux
curl -L https://fly.io/install.sh | sh
```

---

## 1. Login / signup (precisa de browser)

```bash
fly auth signup
# ou, se já tem conta:
fly auth login
```

Confirme com:

```bash
fly auth whoami
```

---

## 2. Criar Postgres e a API

Na raiz do repo (após `git pull` do PR de deploy):

```bash
cd backend
fly launch --no-deploy --copy-config --name estetica-deichmann-api --region gru
```

Se o CLI perguntar sobre Postgres, pode pular e criar depois. Depois:

```bash
# Postgres clássico (unmanaged cluster) — opção simples e barata para MVP
fly postgres create --name estetica-deichmann-db --region gru --vm-size shared-cpu-1x --volume-size 3

# Anexa DATABASE_URL (postgres://...) como secret na API
fly postgres attach estetica-deichmann-db -a estetica-deichmann-api
```

Alternativa Managed Postgres (se a org usar MPG):

```bash
fly mpg create --name estetica-deichmann-db --region gru
fly mpg attach <cluster-id> -a estetica-deichmann-api
```

Segredos da API (gere valores fortes; **não** cole no chat/PR):

```bash
# Gere um JWT longo (ex.: 48+ chars aleatórios)
fly secrets set \
  JWT_SECRET="cole-aqui-um-segredo-longo" \
  OWNER_INVITE_CODE="cole-aqui-codigo-forte-para-carol" \
  CORS_ORIGINS="https://estetica-deichmann-web.fly.dev" \
  -a estetica-deichmann-api
```

Deploy da API:

```bash
fly deploy -a estetica-deichmann-api
fly status -a estetica-deichmann-api
fly logs -a estetica-deichmann-api
```

Health: `https://estetica-deichmann-api.fly.dev/api/health` → `{"status":"ok"}`.

O entrypoint do container converte `DATABASE_URL` `postgres://…` → JDBC automaticamente.

---

## 3. Frontend

```bash
cd ../frontend
fly launch --no-deploy --copy-config --name estetica-deichmann-web --region gru
```

Aponte o proxy `/api` para a API na rede privada Fly:

```bash
fly secrets set \
  BACKEND_URL="http://estetica-deichmann-api.internal:8080" \
  -a estetica-deichmann-web
```

Deixe `NEXT_PUBLIC_API_URL` vazio (já é o padrão da imagem) para o browser usar same-origin `/api`.

```bash
fly deploy -a estetica-deichmann-web
fly status -a estetica-deichmann-web
```

Abra `https://estetica-deichmann-web.fly.dev` → login da Carol com usuário `carol` (primeiro acesso com o `OWNER_INVITE_CODE`). Demo: `felipe` / `teste123`.

---

## 4. Atualizações depois do merge

```bash
cd backend && fly deploy
cd ../frontend && fly deploy
```

---

## 5. Evolution / WhatsApp (opcional, depois)

Não faz parte deste deploy mínimo. Quando for, suba Evolution em outro host/VPS e:

```bash
fly secrets set \
  EVOLUTION_API_URL="https://sua-evolution..." \
  EVOLUTION_API_KEY="..." \
  EVOLUTION_INSTANCE="estetica-deichmann" \
  -a estetica-deichmann-api
```

Sem essas variáveis a API continua em **modo stub**.

---

## Troubleshooting

| Sintoma | O que checar |
|---------|----------------|
| API não sobe / JDBC | `fly secrets list -a estetica-deichmann-api` — precisa de `DATABASE_URL` (attach) |
| Frontend 502 em `/api` | `BACKEND_URL` = `http://estetica-deichmann-api.internal:8080` e API healthy |
| CORS no browser | Só se usar API pública direto; com proxy same-origin não precisa. Se precisar: `CORS_ORIGINS` |
| OOM Java | `fly scale memory 2048 -a estetica-deichmann-api` |
| Convite / JWT | Só via secrets; nunca commit |

SSH / console:

```bash
fly ssh console -a estetica-deichmann-api
fly ssh console -a estetica-deichmann-web
```
