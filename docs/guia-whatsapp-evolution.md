# Guia: WhatsApp com Evolution API — Estética Deichmann

Passo a passo em PT-BR para subir a Evolution em Docker, conectar o WhatsApp da clínica, configurar o Spring Boot e testar lembretes / campanhas. Sem Evolution configurada, o backend continua em **modo stub** (seguro para desenvolver).

## Visão rápida

| Peça | Porta / papel |
|------|----------------|
| PostgreSQL da clínica | `5432` — agenda / clientes |
| Spring Boot | `8080` — API do app |
| Evolution API | `8081` — envio WhatsApp |
| Evolution Postgres | `5433` — banco da Evolution |
| Evolution Redis | `6380` — cache da Evolution |
| Next.js | `3000` — interface |

Variáveis que o Spring lê (`backend/.env` ou ambiente):

| Variável | Uso |
|----------|-----|
| `EVOLUTION_API_URL` | Base URL (ex.: `http://127.0.0.1:8081`) |
| `EVOLUTION_API_KEY` | Mesma chave `AUTHENTICATION_API_KEY` da Evolution |
| `EVOLUTION_INSTANCE` | Nome da instância (ex.: `estetica-deichmann`) |

Se **qualquer uma** estiver vazia → stub: mensagem só no log, status de sucesso com nota `stub: Evolution API não configurada`.

---

## 1. Subir PostgreSQL (clínica) + Evolution

Na raiz do repositório:

```bash
cp .env.example .env
# Edite EVOLUTION_API_KEY com um valor forte, por exemplo:
#   openssl rand -hex 32
```

Só o banco da clínica (padrão):

```bash
docker compose up -d
```

Banco **e** Evolution (+ Redis):

```bash
docker compose --profile evolution up -d
```

Isso usa **bridge networking** com portas publicadas (`8081`, `5433`, `6380`) — funciona no **Docker Desktop Windows/macOS** e no Linux. A configuração da Evolution vem só do bloco `environment:` do compose (não há bind-mount de `.env`; no Windows, um path ausente vira diretório e quebra o container).

Confira:

```bash
docker compose --profile evolution ps
curl -s http://127.0.0.1:8081/ | head
```

A Evolution escuta em **http://127.0.0.1:8081**.

Parar só a Evolution (mantém Postgres da clínica):

```bash
docker compose --profile evolution stop evolution-api evolution-redis evolution-postgres
```

---

## 2. Criar a instância WhatsApp

Use a mesma `EVOLUTION_API_KEY` do `.env`. Substitua se mudou a chave:

```bash
export EVOLUTION_API_KEY="$(grep '^EVOLUTION_API_KEY=' .env | cut -d= -f2-)"
export INSTANCE=estetica-deichmann

curl -s -X POST "http://127.0.0.1:8081/instance/create" \
  -H "apikey: ${EVOLUTION_API_KEY}" \
  -H "Content-Type: application/json" \
  -d "{
    \"instanceName\": \"${INSTANCE}\",
    \"qrcode\": true,
    \"integration\": \"WHATSAPP-BAILEYS\"
  }" | tee /tmp/evo-create.json
```

A resposta traz o QR em `qrcode.base64` (ou similar). Se a instância já existir, pule para o passo 3.

---

## 3. Conectar o WhatsApp da clínica (QR)

Pelo app (recomendado): em **Lembretes** → card **WhatsApp**, Carol conecta por **QR** ou por **código de pareamento** (informa o número; Evolution `GET /instance/connect/{instance}?number=…` devolve `pairingCode`). Instrução no app: WhatsApp → Aparelhos conectados → Conectar com número de telefone. **Desconectar** fica disponível com sessão ativa ou QR/código pendente (com confirmação) e volta o card ao estado inicial. A API key nunca vai ao browser (`GET /api/whatsapp/status`, `POST /api/whatsapp/connect` com body opcional `{ "number": "5511…" }`, `POST /api/whatsapp/logout`). Se a instância não existir, o backend cria com `qrcode: true` + `WHATSAPP-BAILEYS`. Falhas → JSON `message` 400/502.

Pelo terminal (alternativa):

1. Se o QR não veio na criação, peça de novo:

```bash
curl -s "http://127.0.0.1:8081/instance/connect/${INSTANCE}" \
  -H "apikey: ${EVOLUTION_API_KEY}" | tee /tmp/evo-qr.json
```

2. Abra o `base64` do QR (campo `base64` / `qrcode.base64`) em um visualizador de imagem, ou use a Manager da Evolution se estiver disponível na sua versão.
3. No celular da clínica: **WhatsApp → Aparelhos conectados → Conectar um aparelho** → escaneie o QR.
4. Confirme o estado:

```bash
curl -s "http://127.0.0.1:8081/instance/connectionState/${INSTANCE}" \
  -H "apikey: ${EVOLUTION_API_KEY}"
```

Estado esperado: `open` / `connected` (o JSON varia um pouco por versão; o importante é não estar `close`).

---

## 4. Configurar o Spring Boot

Em `backend/.env` (copie de `backend/.env.example` se ainda não existir):

```bash
EVOLUTION_API_URL=http://127.0.0.1:8081
EVOLUTION_API_KEY=change-me-evolution-dev-key   # mesma do .env da raiz
EVOLUTION_INSTANCE=estetica-deichmann
```

Suba (ou reinicie) a API para carregar as variáveis:

```bash
cd backend
mvn spring-boot:run
```

Com as três preenchidas, o cliente Java chama `POST /message/sendText/{instance}` com header `apikey`.

---

## 5. Testar lembrete e campanha

Login no app (teste): `felipe` / `teste123`. Carol: usuário `carol` + senha criada no primeiro acesso (código `carol-primeira-senha`).

### 5.1 Mensagem avulsa (smoke test Evolution)

Número com DDI `55`, só dígitos:

```bash
curl -s -X POST "http://127.0.0.1:8081/message/sendText/${INSTANCE}" \
  -H "apikey: ${EVOLUTION_API_KEY}" \
  -H "Content-Type: application/json" \
  -d '{"number":"5511999999999","text":"Teste Estética Deichmann — Evolution OK"}'
```

### 5.2 Lembrete de agendamento

1. Em `/lembretes` → Agendamentos, confira **Quando enviar** (padrão: 1 dia antes às 09:00) e salve se quiser outro dia/horário.
2. Cadastre cliente com WhatsApp válido (`/clientes`).
3. Crie agendamento com início à frente o bastante para o horário escolhido (`/agenda/novo`).
4. Aguarde o job (`REMINDER_CRON` padrão: a cada 5 min) ou acompanhe em `/lembretes`.
5. Status deve ir para `enviado` **sem** nota de stub. Se falhar, use **Reenviar** no detalhe.

### 5.3 Aniversário

1. Cliente com `birthDate` = hoje.
2. Em `/lembretes` → aba Aniversários → **Rodar agora (hoje)**.
3. Confirme status `enviado` e a mensagem no WhatsApp.

### 5.4 Campanha / oferta

1. `/campanhas/nova` → texto, opcionalmente procedimento, público todas/selecionadas.
2. Enviar → abra o detalhe da campanha e confira sucessos/falhas por destinatária.

### 5.5 Voltar ao stub

Esvazie `EVOLUTION_*` no backend e reinicie. Envios voltam a ser simulados (útil em CI / máquina sem WhatsApp).

---

## 6. Troubleshooting

| Sintoma | O que checar |
|---------|----------------|
| Spring só loga `[STUB Evolution]` | As três `EVOLUTION_*` preenchidas? Processo reiniciado após editar `.env`? |
| `401` / `Unauthorized` na Evolution | `EVOLUTION_API_KEY` ≠ `AUTHENTICATION_API_KEY` do container |
| `404` em `/message/sendText/...` | Nome da instância (`EVOLUTION_INSTANCE`) e URL base (`…:8081`, sem barra final obrigatória) |
| `localhost:8081` connection refused (Windows) | Compose antigo com `network_mode: host` — faça `git pull` e suba de novo; o profile usa bridge + `8081:8081` |
| Erro montando `./.tmp/evolution.env` | Compose antigo — o mount foi removido; `git pull` e suba sem criar esse arquivo |
| QR não conecta / estado `close` | Gere QR de novo (`/instance/connect/...`); evite dois aparelhos com o mesmo número se a sessão antiga ainda existir; `docker compose --profile evolution restart evolution-api` |
| QR com `qrcode.count: 0` / status `connecting` (Docker Desktop Windows) | Logs em loop `Browser: Chrome,Chrome,<versão-WSL>` — o compose precisa de `CONFIG_SESSION_PHONE_VERSION` (ex. `2.3000.1015901307`) + CLIENT/NAME `Chrome`. Faça `git pull`, `docker compose --profile evolution up -d --force-recreate evolution-api`, **apague a instância antiga** (`DELETE /instance/delete/${INSTANCE}`) e **crie de novo** (passo 2); sessão antiga fica sem o fingerprint certo |
| QR falha com IPv6 quebrado | O compose já define `NODE_OPTIONS=--dns-result-order=ipv4first`; reinicie o container |
| Mensagem não chega | Número com DDI `55` + DDD + celular; WhatsApp precisa ter conversado / número válido; veja `docker logs estetica-evolution-api` |
| Porta 8081 ocupada | Altere o mapeamento em `docker-compose.yml` (`"8082:8081"`) e atualize `EVOLUTION_API_URL` / `EVOLUTION_SERVER_URL` |
| Conflito com Spring em 8080 | Evolution no compose já usa **8081** de propósito |
| Redis unhealthy | `docker compose --profile evolution logs evolution-redis`; suba de novo o profile |
| Produção | Nunca use a chave de exemplo; exponha Evolution só atrás de HTTPS / rede privada; não publique Redis |

Logs úteis:

```bash
docker logs -f estetica-evolution-api
# No Spring, busque por "Evolution" / "WhatsApp"
```

---

## Referências no repositório

- `docker-compose.yml` — serviço `evolution-api` (profile `evolution`, bridge + portas)
- `.env.example` (raiz) — chaves do compose + alinhamento com Spring
- `backend/.env.example` — variáveis lidas pela API
- `backend/.../whatsapp/EvolutionWhatsAppClient.java` — stub vs envio real

Documentação oficial da Evolution (Docker / variáveis) muda entre versões; se a imagem `evoapicloud/evolution-api:v2.2.3` for atualizada no compose, confira o `.env` de exemplo do projeto Evolution.

## Nota: IPv6 quebrado em algumas VMs

Se o QR falhar com "não foi possível conectar" e `curl -6 https://web.whatsapp.com` falhar na máquina, force IPv4 no container Evolution (já no compose):

```yaml
NODE_OPTIONS: "--dns-result-order=ipv4first"
```

O Cloudflare tunnel **não** transporta o WebSocket Baileys↔WhatsApp — só serve a UI/QR. O pareamento exige que o servidor Evolution alcance a rede WhatsApp (preferencialmente IPv4).
