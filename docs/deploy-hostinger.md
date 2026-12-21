# Deploy Estética Deichmann — Hostinger VPS

Guia em PT-BR para rodar o app num VPS Hostinger com Ubuntu e SSH.

## Qual compose usar?

| Situação na VPS | Compose | Env de exemplo |
|-----------------|---------|----------------|
| **Postgres já em `/opt/estetica-db`** e Evolution em `/opt/evolution` (caso atual) | `docker-compose.vps.yml` | `.env.vps.example` |
| VPS vazia — sobe Postgres + Evolution + app juntos | `docker-compose.prod.yml` | `.env.production.example` |

O cutover atual (banco já migrado, Render web/API suspensos) usa **`docker-compose.vps.yml`**.  
Runbook passo a passo (SSH, cópia de segredos, firewall, rollback): peça o doc do Project `docs/deploy-app-hostinger.md` (não versionado neste repo).

Docs paralelas (não apagar): [`deploy-render.md`](./deploy-render.md), [`deploy-oracle-cloud.md`](./deploy-oracle-cloud.md), [`deploy-fly.md`](./deploy-fly.md), WhatsApp [`guia-whatsapp-evolution.md`](./guia-whatsapp-evolution.md).

Arquivos deste caminho:

| Arquivo | Uso |
|---------|-----|
| `docker-compose.vps.yml` | **Preferido agora** — API + Next; DB/Evolution externos; **sem Caddy** |
| `.env.vps.example` | Modelo de segredos para o compose VPS |
| `deploy/nginx-estetica.conf` | Site nginx do host → `127.0.0.1:3091` (padrão multi-tenant) |
| `deploy/Caddyfile` / `Caddyfile.http` | Só se a VPS **não** tiver nginx (stack tudo-em-um / Caddy) |
| `docker-compose.prod.yml` | Stack tudo-em-um (VPS vazia, inclui Caddy) |
| `.env.production.example` | Modelo de segredos do stack tudo-em-um |

---

## Atalho: app com DB já em `/opt/estetica-db` (nginx já dono de :80/:443)

Neste VPS outros clientes já usam nginx na frente (`127.0.0.1:PORT` → site). O compose VPS **não** sobe Caddy e publica o Next só em `127.0.0.1:3091`.

```bash
ssh root@187.4.209.52

# Confirme que o banco e a rede existem (não recriar)
docker ps --filter name=estetica
docker network ls | grep estetica-db
# Evolution neste VPS: :8080 (não 8081)
ss -lntp | grep -E ':8080|:3091 ' || true

mkdir -p /opt/estetica && cd /opt/estetica
git clone https://github.com/FelipeFabrasil/estetica-deichmann.git .
# ou: git pull, se já clonou

cp .env.vps.example .env
nano .env   # POSTGRES_HOST=estetica-db
            # POSTGRES_PASSWORD = mesma de /opt/estetica-db/.env
            # EVOLUTION_API_URL=http://host.docker.internal:8080
            # WEB_HOST_PORT=3091
chmod 600 .env

docker compose -f docker-compose.vps.yml up -d --build
docker compose -f docker-compose.vps.yml ps
curl -sS http://127.0.0.1:3091/api/health

# nginx (mesmo padrão thayse/sabrina/barbearia)
cp deploy/nginx-estetica.conf /etc/nginx/sites-available/estetica-deichmann
# edite server_name; ln -s sites-enabled; nginx -t && systemctl reload nginx
```

**Não** apague `/opt/estetica-db`. **Não** use `docker-compose.prod.yml` nesse cenário.  
**Não** reinicie o kernel no meio do deploy sem OK explícito (reinício pendente na VPS).

O restante deste arquivo documenta o caminho **tudo-em-um** (`docker-compose.prod.yml`) para uma VPS nova.

---

## Importante: precisa ser VPS (não hospedagem compartilhada)

Este projeto usa **Docker** (Java, Node, Postgres, Evolution). Em **hospedagem compartilhada** / “Web Hosting” da Hostinger **não** dá para rodar isso.

No hPanel, confirme um plano **VPS** (KVM) com:

- Acesso **root** por **SSH**
- Ubuntu 22.04 ou 24.04
- IP público fixo
- Ideal: **≥ 4 GB RAM** (recomendado **8 GB** se for subir Evolution + Spring juntos)

Se comprou só shared hosting, faça upgrade / troque para **VPS** antes de seguir.

---

## Visão da stack na VPS

```
Internet → Caddy :443 (HTTPS)
              ↓
         Next.js :3000  (proxy /api → Spring na rede Docker)
              ↓
         Spring :8080 → Postgres clínica
                      → Evolution :8081 → WhatsApp
```

Portas **públicas**: só `22` (SSH), `80` e `443`.  
Postgres, Redis e Evolution **não** ficam expostos na internet.

---

## 1. Confirmar no hPanel (Hostinger)

1. Entre no [hPanel](https://hpanel.hostinger.com) → **VPS**.
2. Anote:
   - **IP público**
   - SO = Ubuntu
   - Usuário root (ou o usuário que a Hostinger mostrar)
   - Senha root **ou** chave SSH que você cadastrou
3. Se ainda não tiver chave SSH no PC:

```bash
# no seu PC (macOS / Linux / Git Bash)
ssh-keygen -t ed25519 -C "felipe-hostinger"
# cole a chave .pub no hPanel → VPS → SSH keys
```

4. Teste o login:

```bash
ssh root@SEU_IP_PUBLICO
```

---

## 2. Preparar o servidor

Na VPS (como root):

### 2.1 Atualizar e firewall

```bash
apt update && apt upgrade -y
apt install -y ufw ca-certificates curl git openssl

ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable
ufw status
```

### 2.2 Instalar Docker + Compose

```bash
curl -fsSL https://get.docker.com | sh
docker version
docker compose version
```

### 2.3 (Opcional) Usuário sem root

```bash
adduser felipe
usermod -aG sudo,docker felipe
# copie sua chave para /home/felipe/.ssh/authorized_keys
```

Daqui em diante os comandos assumem que você está no diretório do projeto com permissão de Docker.

---

## 3. Clonar o repositório

```bash
cd /opt
git clone https://github.com/FelipeFabrasil/estetica-deichmann.git
cd estetica-deichmann
```

Repo privado: use um **Personal Access Token** do GitHub no lugar da senha (não cole o token em chat/PR).

```bash
# alternativa com deploy key só-leitura (recomendado a longo prazo)
# hPanel/GitHub → Settings → Deploy keys
```

---

## 4. Configurar o `.env` de produção

```bash
cp .env.production.example .env
nano .env   # ou vim
```

Preencha **obrigatoriamente**:

| Variável | Exemplo / como gerar |
|----------|----------------------|
| `DOMAIN` | `agenda.seudominio.com.br` (já com DNS apontando, ou ajuste depois) |
| `POSTGRES_PASSWORD` | senha forte só do banco da clínica |
| `JWT_SECRET` | `openssl rand -hex 32` |
| `OWNER_INVITE_CODE` | código forte (só se Carol ainda não criou senha) |
| `OWNER_PASSWORD_RESET_CODE` | opcional; código de “Esqueci minha senha” (recomendado distinto do convite). Vazio = usa o convite. Sem SMTP neste app. |
| `CORS_ORIGINS` | `https://agenda.seudominio.com.br` |
| `EVOLUTION_API_KEY` | `openssl rand -hex 32` |
| `EVOLUTION_POSTGRES_PASSWORD` | senha forte (só rede Docker) |

Deixe `SEED_TEST_OWNER_USERNAME` / `SEED_TEST_OWNER_PASSWORD` **vazios** em produção (sem login de demo).

`EVOLUTION_API_URL` e `EVOLUTION_SERVER_URL` já apontam para `http://evolution-api:8081` (rede interna). Não precisa publicar a Evolution na internet.

---

## 5. DNS (antes do HTTPS)

No registrador do domínio (Hostinger Domínios ou outro):

1. Crie um registro **A**:
   - Nome/host: `agenda` (ou `@` se for o domínio raiz)
   - Valor: **IP da VPS**
   - TTL: 300 (ou default)
2. Aguarde propagar (`dig +short agenda.seudominio.com.br` deve mostrar o IP).
3. Confirme que `DOMAIN` no `.env` é exatamente esse hostname (sem `https://`, sem barra).

O Caddy só emite o certificado Let’s Encrypt se o DNS já apontar para a VPS e as portas 80/443 estiverem abertas.

**Sem domínio ainda?** Suba a stack sem Caddy (seção 11) e acesse pelo IP na porta 3000 só para teste; para Carol em produção, use domínio + HTTPS.

---

## 6. Subir a stack

Na raiz do repo (`/opt/estetica-deichmann`):

```bash
docker compose -f docker-compose.prod.yml up -d --build
```

Primeiro build (Maven + Next) demora vários minutos. Acompanhe:

```bash
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f api
# Ctrl+C para sair dos logs
```

Health da API (de dentro da rede Docker):

```bash
docker compose -f docker-compose.prod.yml exec api \
  sh -c 'wget -qO- http://127.0.0.1:8080/api/health || true'
```

Se a imagem JRE não tiver `wget`, teste pelo Caddy depois do DNS:

```bash
curl -sS https://SEU_DOMINIO/api/health
# esperado: {"status":"ok"}
```

Site: `https://SEU_DOMINIO` → tela de login.

---

## 7. Migrar dados do Postgres do Render

Faça isso **antes** do cutover (Carol ainda no Render) ou em janela curta.

### 7.1 No seu PC — dump do Render

1. Dashboard Render → Postgres `estetica-deichmann-db` → **External Database URL** (ou Connection string externa).
2. Com `pg_dump` instalado localmente:

```bash
# no seu PC — NÃO cole a URL em chat
export RENDER_DATABASE_URL='postgres://USER:SENHA@HOST:PORT/estetica_deichmann'

pg_dump "$RENDER_DATABASE_URL" \
  --no-owner --no-acl \
  -F c \
  -f estetica-render.dump
```

Formato custom (`-F c`) facilita o restore. Alternativa texto:

```bash
pg_dump "$RENDER_DATABASE_URL" --no-owner --no-acl -f estetica-render.sql
```

### 7.2 Copiar o dump para a VPS

```bash
scp estetica-render.dump root@SEU_IP:/opt/estetica-deichmann/
```

### 7.3 Restore na VPS

Com o container `postgres` já saudável:

```bash
cd /opt/estetica-deichmann

# Formato custom (-F c):
docker compose -f docker-compose.prod.yml exec -T postgres \
  pg_restore -U deichmann -d estetica_deichmann --clean --if-exists \
  < estetica-render.dump

# OU formato SQL texto:
# docker compose -f docker-compose.prod.yml exec -T postgres \
#   psql -U deichmann -d estetica_deichmann < estetica-render.sql
```

Ajuste `-U` / banco se mudou `POSTGRES_USER` / `POSTGRES_DB` no `.env`.

Reinicie a API para pegar o estado restaurado:

```bash
docker compose -f docker-compose.prod.yml restart api
```

Confira login e alguns clientes/agendamentos no site novo **antes** de apontar Carol.

**JWT:** usuários já cadastrados no Render continuam válidos (senha no banco). O `JWT_SECRET` novo só invalida tokens antigos no browser — Carol faz login de novo.  
**OWNER_INVITE_CODE:** só importa se ainda não houver senha criada; com dump restaurado, use a senha que Carol já tem.

---

## 8. Parear WhatsApp (Evolution)

Detalhes extras: [`guia-whatsapp-evolution.md`](./guia-whatsapp-evolution.md). Resumo na VPS:

### 8.1 Criar instância

```bash
cd /opt/estetica-deichmann
export EVOLUTION_API_KEY="$(grep '^EVOLUTION_API_KEY=' .env | cut -d= -f2-)"
export INSTANCE="$(grep '^EVOLUTION_INSTANCE=' .env | cut -d= -f2-)"

# Chama a Evolution pela rede Docker (sem abrir porta pública)
docker compose -f docker-compose.prod.yml exec -T evolution-api \
  wget -qO- --header="apikey: ${EVOLUTION_API_KEY}" \
  --header="Content-Type: application/json" \
  --post-data="{\"instanceName\":\"${INSTANCE}\",\"qrcode\":true,\"integration\":\"WHATSAPP-BAILEYS\"}" \
  http://127.0.0.1:8081/instance/create
```

Se `wget` não estiver na imagem, use um container temporário:

```bash
docker run --rm --network estetica-net curlimages/curl:8.5.0 \
  -s -X POST "http://evolution-api:8081/instance/create" \
  -H "apikey: ${EVOLUTION_API_KEY}" \
  -H "Content-Type: application/json" \
  -d "{\"instanceName\":\"${INSTANCE}\",\"qrcode\":true,\"integration\":\"WHATSAPP-BAILEYS\"}"
```

(A rede fixa do compose é `estetica-net` — confira com `docker network ls` se precisar.)

### 8.2 QR no celular da clínica

1. Obtenha o QR (`/instance/connect/${INSTANCE}` se não veio na criação).
2. No celular: **WhatsApp → Aparelhos conectados → Conectar um aparelho**.
3. Confirme estado `open` / connected.

**Dica segura:** tunnel SSH do seu PC para ver a Manager/porta só localmente:

```bash
# no seu PC
ssh -L 8081:127.0.0.1:8081 root@SEU_IP
# isso sozinho NÃO publica Evolution; precisa de um publish local no compose.
# Preferível: gerar QR via curl e abrir o base64 no PC.
```

### 8.3 Spring já aponta para Evolution

No `docker-compose.prod.yml`, a API já recebe `EVOLUTION_API_URL=http://evolution-api:8081` e a mesma `EVOLUTION_API_KEY` / `EVOLUTION_INSTANCE`. Depois do pareamento, teste um lembrete ou envio avulso (ver guia WhatsApp).

Sem as três variáveis, a API fica em **modo stub** (não envia WhatsApp de verdade).

---

## 9. Cutover (passar Carol para o URL novo)

Checklist:

1. [ ] Stack Hostinger no ar: `https://SEU_DOMINIO/api/health` → ok  
2. [ ] Dump/restore conferido (clientes, agenda, senha da Carol)  
3. [ ] WhatsApp pareado; teste de mensagem ok  
4. [ ] Avisar Carol do **novo endereço** (favoritos / atalho no celular)  
5. [ ] Carol faz login no domínio novo e valida agenda do dia  
6. [ ] (Opcional) Manter Render ligado 24–48h só como fallback  
7. [ ] No Render: **suspender** web + API (ou deletar) quando estiver estável  
8. [ ] Não depender mais do Postgres free do Render (já migrado)

Enquanto o DNS/Carol usam só a Hostinger, pare de criar dados novos no Render (evita divergência).

---

## 10. UptimeRobot (opcional)

O free do Render dormia; na VPS o app fica acordado. Ainda assim, um monitor ajuda a saber se a VPS caiu:

1. Conta em [uptimerobot.com](https://uptimerobot.com) (plano free ok).
2. Monitor **HTTPS** → `https://SEU_DOMINIO/api/health` a cada 5 min.
3. Alerta por e-mail/Telegram se falhar.

Não é obrigatório para o deploy.

---

## 11. Sem domínio / só IP (teste)

Para validar Docker antes do DNS:

```bash
# sobe tudo menos o Caddy
docker compose -f docker-compose.prod.yml up -d --build \
  postgres api web evolution-postgres evolution-redis evolution-api

# publica o Next temporariamente (só para teste; feche depois)
docker compose -f docker-compose.prod.yml run -d --name estetica-web-tmp \
  -p 3000:3000 --network estetica-net \
  -e BACKEND_URL=http://api:8080 \
  web
```

Ou, mais simples, adicione temporariamente em `docker-compose.prod.yml` sob `web`:

```yaml
ports:
  - "3000:3000"
```

Acesse `http://SEU_IP:3000`, libere `3000/tcp` no UFW só enquanto testa, depois remova a publicação e use só Caddy.

---

## 12. Operação do dia a dia

```bash
cd /opt/estetica-deichmann

# status
docker compose -f docker-compose.prod.yml ps

# logs
docker compose -f docker-compose.prod.yml logs -f --tail=100 api web evolution-api

# atualizar código
git pull
docker compose -f docker-compose.prod.yml up -d --build

# backup rápido do Postgres da clínica
docker compose -f docker-compose.prod.yml exec -T postgres \
  pg_dump -U deichmann -d estetica_deichmann -F c > backup-$(date +%F).dump
```

Guarde backups fora da VPS (PC ou object storage).

---

## 13. Troubleshooting

| Sintoma | O que checar |
|---------|----------------|
| Caddy não sobe / sem HTTPS | DNS A aponta para o IP? Portas 80/443 no UFW? `DOMAIN` correto no `.env`? `docker logs estetica-deichmann-caddy` |
| Site abre, `/api` 502 | `docker logs estetica-deichmann-api`; API ainda buildando? Postgres healthy? |
| API não conecta no banco | `POSTGRES_PASSWORD` igual no `.env`? Container `postgres` up? |
| WhatsApp stub | As três `EVOLUTION_*` no `.env`? `docker compose ... up -d` de novo após editar `.env` |
| QR não conecta | IPv4 ok na VPS; recreate Evolution; apague instância e crie de novo (ver guia WhatsApp) |
| Pouca RAM / OOM | Suba o plano VPS; reduza `JAVA_OPTS`; `docker stats` |
| Restore falhou | Conferir usuário/banco; usar `--clean --if-exists`; ver erros de `pg_restore` |
| Clone privado falhou | PAT ou deploy key; não use senha da conta GitHub |

---

## 14. Checklist rápido

- [ ] VPS Ubuntu + SSH root + IP
- [ ] UFW: 22, 80, 443
- [ ] Docker instalado
- [ ] Repo clonado em `/opt/estetica-deichmann`
- [ ] `.env` preenchido a partir de `.env.production.example`
- [ ] DNS A → IP da VPS
- [ ] `docker compose -f docker-compose.prod.yml up -d --build`
- [ ] Dump/restore do Render
- [ ] Evolution pareada + teste WhatsApp
- [ ] Carol no domínio novo; Render desligado depois

Segredos **nunca** vão no Git. O arquivo `.env` já está no `.gitignore`.
