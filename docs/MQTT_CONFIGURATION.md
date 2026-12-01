# Configuração de Conexão MQTT para IoT

## Visão Geral

Este documento descreve como configurar a URL de conexão MQTT para dispositivos IoT quando o broker MQTT está rodando no localhost.

---

## Cenários de Configuração

### 1. IoT na Mesma Máquina que o Broker

Quando o dispositivo IoT está rodando na mesma máquina onde o broker MQTT está configurado:

```
mqtt://localhost:1883
```

ou

```
mqtt://127.0.0.1:1883
```

**Exemplo em código:**
```kotlin
// Kotlin/Android
val brokerUri = "mqtt://localhost:1883"
val client = MqttClient(brokerUri, clientId)
```

---

### 2. IoT em Outra Máquina na Rede Local

Quando o dispositivo IoT está em outra máquina da rede:

```
mqtt://[IP_DA_MÁQUINA]:1883
```

**Exemplo prático:**
- Broker rodando em: `192.168.1.100`
- URL para o IoT: `mqtt://192.168.1.100:1883`

```kotlin
val brokerUri = "mqtt://192.168.1.100:1883"
val client = MqttClient(brokerUri, clientId)
```

---

## Variações de Porta

| Protocolo | Porta Padrão | Uso |
|-----------|--------------|-----|
| MQTT (não criptografado) | `1883` | Conexão padrão |
| MQTT com TLS/SSL | `8883` | Conexão segura |
| WebSocket | `9001` | Conexões via browser/HTTP |
| WebSocket Seguro | `9883` | WebSocket com TLS |

**Exemplo com porta customizada:**
```
mqtt://192.168.1.100:8883  # TLS habilitado
```

---

## Como Descobrir o IP da Sua Máquina

### No Windows (PowerShell):
```powershell
ipconfig
```

Procure pela linha: `IPv4 Address: 192.168.x.x`

### No Linux/macOS (Terminal):
```bash
ifconfig
# ou
hostname -I
```

---

## Verificar a Conectividade

### Teste a conexão com a porta:

**Windows (PowerShell):**
```powershell
Test-NetConnection -ComputerName 192.168.1.100 -Port 1883
```

**Linux/macOS:**
```bash
nc -zv 192.168.1.100 1883
# ou
telnet 192.168.1.100 1883
```

### Resultado esperado:
- ✅ Conectado com sucesso
- ❌ Tempo limite ou recusado = broker não está rodando ou firewall bloqueando

---

## Verificar a Porta do Broker

Diferentes brokers usam configurações diferentes. Verifique:

### Mosquitto
Arquivo de configuração: `/etc/mosquitto/mosquitto.conf` (Linux) ou `C:\Program Files\mosquitto\mosquitto.conf` (Windows)

```conf
listener 1883
protocol mqtt
```

### HiveMQ
Configuração padrão: porta `1883`

### ActiveMQ/EMQX
Consulte a documentação específica do broker

---

## Padrão para Este Projeto (PsiClin)

Para este projeto, utilize:

| Ambiente | URL |
|----------|-----|
| Desenvolvimento Local | `mqtt://localhost:1883` |
| Testes (mesma máquina) | `mqtt://127.0.0.1:1883` |
| Testes (rede local) | `mqtt://[IP_LOCAL]:1883` |
| Produção | Configurar conforme ambiente |

---

## Configuração no Arquivo de Propriedades

Se estiver usando Spring Boot ou similar, adicione ao `application.properties`:

```properties
# application.properties
mqtt.broker.url=mqtt://localhost:1883
mqtt.client.id=psiclin-iot
mqtt.username=user
mqtt.password=password
mqtt.topics.presence=presenca/sala
```

Ou no `application.yml`:

```yaml
# application.yml
mqtt:
  broker:
    url: mqtt://localhost:1883
  client:
    id: psiclin-iot
  username: user
  password: password
  topics:
    presence: presenca/sala
```

---

## Teste de Conexão com MQTT Client

### Iniciar o Broker MQTT

#### Via Docker Compose

**1. Criar arquivo `docker-compose.yml`:**
```yaml
services:
  broker:
    image: eclipse-mosquitto:2
    ports:
      - "1883:1883"
    volumes:
      - ./mosquitto-test/mosquitto.conf:/mosquitto/config/mosquitto.conf:ro
    restart: unless-stopped
```

**2. Criar arquivo `mosquitto-test/mosquitto.conf`:**
```conf
listener 1883 0.0.0.0
allow_anonymous true
```

**3. Iniciar via CMD/PowerShell:**
```cmd
docker compose up -d broker
```

**4. Verificar status:**
```cmd
docker compose logs -f broker
```

**5. Parar:**
```cmd
docker compose down
```

---

#### Via Instalação Local (Windows)

**1. Baixar Mosquitto:**
- Download: [https://mosquitto.org/download/](https://mosquitto.org/download/)
- Instalar no Windows (padrão: `C:\Program Files\mosquitto`)

**2. Iniciar o broker via CMD:**
```cmd
cd "C:\Program Files\mosquitto"
mosquitto -v
```

**3. Iniciar em background (PowerShell):**
```powershell
Start-Process -NoNewWindow "C:\Program Files\mosquitto\mosquitto.exe"
```

**4. Parar o broker (PowerShell):**
```powershell
Get-Process mosquitto | Stop-Process -Force
```

---

#### Via Linha de Comando com Arquivo de Configuração

**Criar arquivo `mosquitto.conf`:**
```conf
listener 1883 0.0.0.0
allow_anonymous true
log_dest file C:\mosquitto\mosquitto.log
```

**Iniciar com arquivo de configuração:**
```cmd
mosquitto -c C:\mosquitto\mosquitto.conf
```

---

## Publicar Mensagens em um Tópico

### Publicar uma mensagem simples:

```cmd
mosquitto_pub -h localhost -t "presenca/sala/12" -m "1"
```

| Parâmetro | Significado |
|-----------|------------|
| `-h` | Host do broker (localhost, IP, etc) |
| `-t` | Tópico (separado por `/`) |
| `-m` | Mensagem (payload) |
| `-q` | QoS: 0 (at most once), 1 (at least once), 2 (exactly once) |
| `-r` | Retain: mantém a última mensagem |

---

### Exemplos Práticos:

**Exemplo 1: Sala ocupada (sinal alto)**
```cmd
mosquitto_pub -h localhost -t "presenca/sala/12" -m "1" -q 1
```

**Exemplo 2: Sala livre (sinal baixo)**
```cmd
mosquitto_pub -h localhost -t "presenca/sala/12" -m "0" -q 1
```

**Exemplo 3: Com retain (última mensagem persiste)**
```cmd
mosquitto_pub -h localhost -t "presenca/sala/12" -m "1" -r
```

**Exemplo 4: Múltiplas salas**
```cmd
mosquitto_pub -h localhost -t "presenca/sala/1" -m "1" -q 1
mosquitto_pub -h localhost -t "presenca/sala/2" -m "0" -q 1
mosquitto_pub -h localhost -t "presenca/sala/3" -m "1" -q 1
```

**Exemplo 5: Publicar em outro host (na rede)**
```cmd
mosquitto_pub -h 192.168.1.100 -t "presenca/sala/12" -m "1" -q 1
```

---

## Subscrever em um Tópico

### Subscrever a um tópico específico:

```cmd
mosquitto_sub -h localhost -t "presenca/sala/12"
```

| Parâmetro | Significado |
|-----------|------------|
| `-h` | Host do broker |
| `-t` | Tópico |
| `-v` | Verbose: mostra também o nome do tópico |
| `-q` | QoS da subscrição |

---

### Exemplos Práticos:

**Exemplo 1: Subscrever a um tópico específico**
```cmd
mosquitto_sub -h localhost -t "presenca/sala/12"
```

**Exemplo 2: Subscrever com modo verbose (mostra tópico)**
```cmd
mosquitto_sub -h localhost -t "presenca/sala/12" -v
```

**Exemplo 3: Subscrever a múltiplas salas (usando wildcard `+`)**
```cmd
mosquitto_sub -h localhost -t "presenca/sala/+" -v
```

**Exemplo 4: Subscrever a todos os tópicos (wildcard `#`)**
```cmd
mosquitto_sub -h localhost -t "#" -v
```

**Exemplo 5: Subscrever em outro host**
```cmd
mosquitto_sub -h 192.168.1.100 -t "presenca/sala/12" -v
```

---

## Workflow Completo: Teste Prático

### Terminal 1: Iniciar o Broker
```cmd
mosquitto -v
```
Saída esperada:
```
1701372000: Mosquitto is running
```

---

### Terminal 2: Subscrever em um tópico
```cmd
mosquitto_sub -h localhost -t "presenca/sala/12" -v
```
Saída esperada (aguardando mensagens):
```
# (aguardando publicações)
```

---

### Terminal 3: Publicar mensagens

**Publicar sinal alto:**
```cmd
mosquitto_pub -h localhost -t "presenca/sala/12" -m "1" -q 1
```

**Terminal 2 recebe:**
```
presenca/sala/12 1
```

---

**Publicar sinal baixo:**
```cmd
mosquitto_pub -h localhost -t "presenca/sala/12" -m "0" -q 1
```

**Terminal 2 recebe:**
```
presenca/sala/12 0
```

---

## Wildcards em Tópicos

| Wildcard | Uso | Exemplo |
|----------|-----|---------|
| `+` | Substitui um nível | `presenca/sala/+` → `presenca/sala/12` ✅, `presenca/sala/12/status` ❌ |
| `#` | Substitui múltiplos níveis | `presenca/#` → `presenca/sala/12` ✅, `presenca/sala/12/status` ✅ |
| (nenhum) | Apenas tópico exato | `presenca/sala/12` → `presenca/sala/12` ✅ |

---

### Exemplos de Wildcards:

**Subscrever a todas as salas:**
```cmd
mosquitto_sub -h localhost -t "presenca/sala/+" -v
```

**Subscrever a tudo em presença:**
```cmd
mosquitto_sub -h localhost -t "presenca/#" -v
```

**Subscrever a tudo (todos os tópicos):**
```cmd
mosquitto_sub -h localhost -t "#" -v
```

---

## Monitorar Tópicos em Tempo Real

**Terminal: Monitorar tudo que acontece no broker**
```cmd
mosquitto_sub -h localhost -t "#" -v
```

Saída quando houver publicações:
```
presenca/sala/12 1
presenca/sala/13 0
presenca/sala/12 0
```

---

### Usando `mosquitto_pub` e `mosquitto_sub`:

**Terminal 1 (Subscriber):**
```bash
mosquitto_sub -h localhost -t "presenca/sala" -v
```

**Terminal 2 (Publisher):**
```bash
mosquitto_pub -h localhost -t "presenca/sala" -m "Sala Ocupada"
```

---

## Troubleshooting

| Problema | Solução |
|----------|---------|
| Conexão recusada | Verifique se o broker está rodando |
| Timeout | Verifique firewall e port forwarding |
| "localhost" não funciona | Use `127.0.0.1` ou IP real da máquina |
| Autenticação falha | Verifique usuario/senha do broker |
| Publicação sem receber | Verifique se subscriber está ouvindo o tópico correto |

---

## Referências

- [MQTT Protocol Specification](http://mqtt.org/)
- [Mosquitto Documentation](https://mosquitto.org/documentation/)
- [Eclipse Paho MQTT Client](https://www.eclipse.org/paho/)
- [Android MQTT Libraries](https://www.eclipse.org/paho/index.php?page=clients/java/index.php)

---

**Última atualização:** 30/11/2026  
**Projeto:** PsiClin - Presença em Sala
