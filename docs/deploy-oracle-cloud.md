# Deploy Estética Deichmann — Oracle Cloud (Always Free)

Guia mínimo: **VM Ubuntu** + Docker. Sem domínio no começo (acesso pelo IP público). Evolution/WhatsApp fica pra depois.

## 1. Criar a VM no Oracle Cloud

1. Entre em [cloud.oracle.com](https://cloud.oracle.com) → Compute → **Instances** → **Create instance**.
2. Nome: `estetica-deichmann`.
3. Image: **Canonical Ubuntu 22.04** (ou 24.04).
4. Shape: Always Free — **Ampere `VM.Standard.A1.Flex`** (1 OCPU / 6 GB) **ou**, se preferir AMD, `VM.Standard.E2.1.Micro`.
5. Networking: VCN default; atribua **Public IPv4**.
6. SSH keys: baixe/guarde a chave privada (`.key`). Sem ela não entra na VM.
7. Create. Anote o **Public IP**.

### Sem capacidade em São Paulo? (retry via OCI CLI)

A região **sa-saopaulo-1** costuma falhar com *Out of capacity* / *Too many requests* no Always Free. Em vez de clicar de novo no console, use o script que tenta a cada **60 segundos** até a VM subir:

- PowerShell (Windows): `scripts/oci-retry-create-instance.ps1`
- Bash (opcional): `scripts/oci-retry-create-instance.sh`

#### Instalar OCI CLI no Windows

1. PowerShell **como Administrador**:

```powershell
winget install --id Oracle.OCI.CLI -e
# se winget não achar: pip install oci-cli
```

2. Feche e reabra o PowerShell, depois configure (tenancy OCID, user OCID, região `sa-saopaulo-1`, chave API):

```powershell
oci setup config
```

Guarde o caminho do arquivo de chave API que o setup pedir. Detalhes oficiais: [Installing the CLI](https://docs.oracle.com/en-us/iaas/Content/API/SDKDocs/cliinstall.htm).

#### Valores que você precisa preencher

| Valor | Onde achar |
|-------|------------|
| **Compartment OCID** | Identity → Compartments → copie o OCID **ou** use o **tenancy** do `~/.oci/config` (root) |
| **Subnet OCID** | Networking → Virtual Cloud Networks → sua VCN → Subnets → subnet pública |
| **SSH public key path** | Ex.: `C:\Users\Felipe\.ssh\id_rsa.pub` (a **pública**, `.pub`) |
| **Image OCID** | Ubuntu arm64 (A1) ou x86 (E2) em sa-saopaulo-1 — veja comando abaixo |

Tenancy OCID (compartimento root) depois do `oci setup config`:

```powershell
# Lê tenancy= do config local (não chama a API)
Select-String -Path "$env:USERPROFILE\.oci\config" -Pattern '^tenancy\s*='
# Exemplo de linha: tenancy=ocid1.tenancy.oc1..aaaa...
# Use esse valor como OCI_COMPARTMENT_ID se for criar no root.
```

Listar imagem Ubuntu compatível com A1.Flex:

```powershell
oci compute image list `
  --compartment-id "ocid1.compartment.oc1..SEU_COMPARTMENT" `
  --operating-system "Canonical Ubuntu" `
  --operating-system-version "22.04" `
  --shape "VM.Standard.A1.Flex" `
  --region sa-saopaulo-1 `
  --query "data[0].id" `
  --raw-output
```

(Para só E2.1.Micro, troque `--shape` para `VM.Standard.E2.1.Micro`.)

#### Rodar o retry (PowerShell)

No clone do repo:

```powershell
cd C:\caminho\estetica-deichmann

# opcional: variáveis em vez de parâmetros
$env:OCI_COMPARTMENT_ID = "ocid1.compartment.oc1..aaaa..."
$env:OCI_SUBNET_ID      = "ocid1.subnet.oc1.sa-saopaulo-1.aaaa..."
$env:OCI_IMAGE_ID       = "ocid1.image.oc1.sa-saopaulo-1.aaaa..."
$env:OCI_SSH_PUBLIC_KEY_FILE = "$env:USERPROFILE\.ssh\id_rsa.pub"

# Preferência: Ampere A1.Flex 1 OCPU / 6 GB — deixa rodando a noite se precisar
.\scripts\oci-retry-create-instance.ps1

# Opcional: se A1 continuar sem capacidade, tenta também E2.1.Micro a cada ciclo.
# Atenção: E2 é x86 — use ImageId de Ubuntu amd64 (não a imagem arm64 do A1).
.\scripts\oci-retry-create-instance.ps1 -FallbackToE2Micro
```

O script registra cada tentativa com timestamp. Sai com código **0** quando a instância fica `RUNNING`. Erros permanentes (auth, parâmetros inválidos, OCID errado) **não** ficam em loop infinito — o script encerra com código ≠ 0.

Defaults úteis: região `sa-saopaulo-1`, shape `VM.Standard.A1.Flex`, 1 OCPU / 6 GB, nome `estetica-deichmann`, AD detectado automaticamente. Não rode o script desta máquina de CI/agente: use no PC do Felipe com `oci setup config` já feito.

### Firewall (Security List / NSG)

Libere entrada TCP:

| Porta | Uso |
|------|-----|
| 22 | SSH |
| 80 | HTTP (Next) |
| 443 | HTTPS (depois, com domínio) |
| 8080 | API Spring (opcional se só acessar via Next) |

No Ubuntu, depois do SSH:

```bash
sudo iptables -I INPUT -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT -p tcp --dport 8080 -j ACCEPT
sudo netfilter-persistent save 2>/dev/null || true
```

(Em algumas contas Oracle também é preciso liberar no painel **Networking → Security Lists**.)

## 2. Conectar por SSH (do seu PC)

PowerShell (ajuste caminho da chave e IP):

```powershell
ssh -i C:\caminho\sua-chave.key ubuntu@SEU_IP_PUBLICO
```

## 3. Instalar Docker na VM

```bash
sudo apt update
sudo apt install -y ca-certificates curl git
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
# saia e entre de novo no SSH para o grupo docker valer
exit
```

Reconnect SSH, depois:

```bash
docker version
docker compose version
```

## 4. Clonar o repositório

Na VM (precisa de acesso ao GitHub privado — PAT ou deploy key):

```bash
cd ~
git clone https://github.com/FelipeFabrasil/estetica-deichmann.git
cd estetica-deichmann
```

Se pedir auth: use um **Personal Access Token** no lugar da senha (não cole o token no chat).

## 5. Subir Postgres + buildar app

### Banco

```bash
docker compose up -d postgres
```

### Backend (Java na VM ou container)

Opção simples com Maven na host (instala JDK 21):

```bash
sudo apt install -y openjdk-21-jdk maven
cd ~/estetica-deichmann/backend
# sem Evolution por enquanto
mvn -DskipTests package
java -jar target/*.jar
```

Melhor em `screen`/`tmux` ou systemd. Variáveis úteis:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5432/estetica_deichmann
export SPRING_DATASOURCE_USERNAME=deichmann
export SPRING_DATASOURCE_PASSWORD=deichmann
# OWNER_INVITE_CODE=carol-primeira-senha
```

### Frontend

```bash
cd ~/estetica-deichmann/frontend
curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
sudo apt install -y nodejs
npm ci
# proxy para API local
echo 'BACKEND_URL=http://127.0.0.1:8080' > .env.local
echo 'NEXT_PUBLIC_API_URL=' >> .env.local
npm run build
npm run start -- -H 0.0.0.0 -p 80
```

Porta 80 pode precisar `sudo` ou `setcap`; alternativa: porta 3000 + Security List 3000, ou Nginx na frente.

## 6. Acessar

No navegador: `http://SEU_IP_PUBLICO` (ou `:3000`).

Login primeiro acesso (Carol):

- Usuário: `carol`
- Código: `carol-primeira-senha`

Login de teste (Felipe):

- Usuário: `felipe` / senha: `teste123`

## 7. Depois (opcional)

- Domínio + HTTPS (Caddy/Nginx + Let’s Encrypt)
- Profile Evolution na mesma VM (WhatsApp)
- Trocar usuário/senha de teste no seed (`SEED_TEST_OWNER_*`)
- Não commitar segredos; usar `.env` só na VM

## Checklist rápido

- [ ] VM Ubuntu + IP público (console **ou** script OCI retry)
- [ ] Portas 22/80 (e 8080) na Security List
- [ ] Docker + compose
- [ ] Clone do repo
- [ ] Postgres up
- [ ] Spring na 8080
- [ ] Next acessível pelo IP
