# Broker MQTT e sensor de presença

Este guia mostra como executar o Eclipse Mosquitto para testes locais e como preparar um broker separado para produção. O repositório não instala nem inicia o broker automaticamente: os arquivos de configuração mostrados abaixo devem ser criados pelo operador.

## Como o sistema funciona

O HC-SR501 precisa estar ligado a um microcontrolador com rede e cliente MQTT. O sensor, sozinho, não publica mensagens. Para a sala de ID `12`, o dispositivo publica no tópico `psiclin/salas/12/presenca`:

| Payload | Interpretação |
| --- | --- |
| `1` | Nível alto: se o nível anterior era `0`, alterna a ocupação. |
| `0` | Nível baixo: prepara a próxima detecção, sem alterar a ocupação. |

Envie texto UTF-8 `1` e `0`, sem retain, na ordem das mudanças. Recomenda-se QoS 1; o backend assina com QoS 1. Uma nova sala é considerada livre até o primeiro `1`. Repetir `1` não altera a ocupação até que um `0` seja recebido. O estado e o último nível recebido são persistidos no banco.

O PIR detecta movimento, não direção ou número de pessoas. Esta é uma **estimativa**, não um controle confiável de acesso ou de presença: movimentos extras, pessoas simultâneas e sinais perdidos podem inverter o resultado. O sensor possui tempo de disparo e recuperação configuráveis; ajuste-os e teste com o dispositivo real.

O backend usa sessão MQTT limpa e client ID aleatório. Eventos publicados enquanto ele está desconectado não são recuperados; retenção não resolve isso, pois mensagens retidas recebidas ao assinar são ignoradas. QoS 1 pode duplicar mensagens e não garante processamento exatamente uma vez. Alterações perdidas ou reordenadas podem exigir correção manual. Após uma interrupção, confira a ocupação e o nível do sensor; publicar o nível atual ajuda a ressincronizar, mas não recupera passagens perdidas e um `1` pode alternar o estado. Use apenas **uma instância do backend assinando os tópicos**, pois múltiplas instâncias recebem as mesmas mensagens. Para maior confiabilidade, é necessário evoluir o protocolo com identificação de eventos, recuperação e sensores capazes de identificar direção.

## Pré-requisitos comuns

- Docker com Compose para o broker; para a API fora do Docker, JDK 25 e o Gradle Wrapper do projeto.
- Banco configurado, acessível e com permissão para a atualização de esquema usada pelo backend. Configure também `JWT_SECRET` e as demais variáveis conforme o [README](../README.md).
- Usuário ADMIN ou RECEPCIONISTA existente e autenticado para criar salas e corrigir presença. ADMIN, RECEPCIONISTA e PSICOLOGO podem consultar a presença. O provisionamento inicial do ADMIN é externo à API.
- Sala ativa cadastrada. Os exemplos usam ID `12`: substitua-o pelo ID retornado pela sua API.
- Um dispositivo que alcance a rede do broker. Em Docker, `localhost` dentro de um container é o próprio container, não o computador hospedeiro.

## Teste local com Docker

Os comandos desta seção são para PowerShell, executados na pasta `PsiClin-Backend`. Eles não configuram segurança e devem ser usados apenas em uma rede de teste confiável.

### 1. Criar os arquivos de teste

Crie o diretório `mosquitto-test` e, dentro dele, o arquivo `mosquitto.conf`:

```conf
listener 1883 0.0.0.0
allow_anonymous true
```

Crie `docker-compose.mqtt-test.yml` na pasta do backend:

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

A porta fica acessível pela rede do computador conforme o firewall. Não exponha esse broker anônimo à internet. Verifique se a porta `1883` está livre.

### 2. Configurar a API

Configure banco e JWT no `.env` existente. Para executar a API diretamente no Windows, configure também:

```properties
MQTT_ENABLED=true
MQTT_BROKER_URL=tcp://localhost:1883
MQTT_TOPIC_PREFIX=psiclin/salas
MQTT_USERNAME=
MQTT_PASSWORD=
MQTT_RECONNECT_DELAY_MS=5000
```

Para executar a API no Compose junto com o broker, altere somente a URL para `tcp://broker:1883`. O nome `broker` é resolvido na rede do Compose, não no Windows. Se o banco estiver no computador, revise também o endereço do banco para que seja acessível de dentro do container.

### 3. Iniciar

Para executar a API no Windows, suba somente o broker:

```powershell
docker compose -f docker-compose.mqtt-test.yml up -d broker
.\gradlew.bat bootRun
```

Alternativamente, para iniciar a API e o broker no Compose, use a URL `tcp://broker:1883` no `.env`:

```powershell
docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml up --build -d
docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml logs -f app broker
```

A API tenta conectar novamente caso o broker ainda não esteja pronto. Confirme no log a mensagem `Conectado ao broker MQTT`. O banco precisa estar disponível separadamente. Ao terminar, use `docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml down` para parar os serviços; na opção com a API fora do Docker, encerre também o `bootRun`.

### 4. Autenticar e cadastrar a sala

Use a interface Swagger em `http://localhost:8080/swagger-ui.html` ou as requisições de exemplo em [api-tests.http](api-tests.http). Autentique-se em `POST /auth/signin`, informe o token Bearer e crie uma sala ativa em `POST /salas-atendimento`, por exemplo:

```json
{"nome":"Sala de teste","descricao":"Sala para teste MQTT","capacidade":1,"ativo":true}
```

Anote o `id` da resposta e substitua `12` nos próximos comandos. Em `GET /salas-atendimento/12/presenca`, o retorno inicial esperado para uma sala sem estado registrado é `{"salaId":12,"ocupada":false,"sinalAtivo":false}`. A leitura exige autenticação.

### 5. Simular o sensor

Com os serviços em execução, publique os sinais abaixo em outro PowerShell. Se tiver iniciado somente o broker, substitua os dois argumentos `-f` pelo único `-f docker-compose.mqtt-test.yml`.

```powershell
docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml exec broker mosquitto_pub -h localhost -q 1 -t psiclin/salas/12/presenca -m 1
docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml exec broker mosquitto_pub -h localhost -q 1 -t psiclin/salas/12/presenca -m 0
docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml exec broker mosquitto_pub -h localhost -q 1 -t psiclin/salas/12/presenca -m 1
```

Consulte a API após cada comando: a ocupação passa de `false` para `true`, permanece `true` no `0` e passa para `false` no segundo `1`. Consulte também `sinalAtivo`. Faça os testes com uma sala livre e estado sincronizado; corrija a ocupação se necessário antes de começar.

Para observar as mensagens em tempo real, abra outro terminal antes de publicar:

```powershell
docker compose -f docker-compose.yml -f docker-compose.mqtt-test.yml exec broker mosquitto_sub -h localhost -v -t psiclin/salas/+/presenca
```

Para o dispositivo físico, use o endereço IP do computador na rede local, porta `1883`, e o tópico correspondente ao ID da sala. Garanta que o dispositivo consiga alcançar essa porta e que o firewall permita apenas os acessos desejados. Não use `localhost` no microcontrolador.

### 6. Corrigir a estimativa

Um ADMIN ou RECEPCIONISTA pode usar `PUT /salas-atendimento/12/presenca`, com token Bearer e corpo:

```json
{"ocupada":false}
```

Use `true` se a sala estiver ocupada. A correção preserva `sinalAtivo`: se estiver `true`, é necessário receber `0` antes que um novo `1` conte como pulso. Consulte o estado após a correção.

## Produção: broker dedicado com TLS

O exemplo a seguir usa uma máquina Linux separada para o broker, Docker Compose e certificado público. Adapte infraestrutura, backups e política de segurança ao ambiente. Ele não modifica o Compose da API e não implanta automaticamente a infraestrutura.

### 1. Preparar rede e certificado

1. Crie um domínio, por exemplo `mqtt.seudominio.com`, apontando para o endereço do broker. Garanta que tanto a API quanto os dispositivos consigam acessá-lo.
2. Libere TCP `8883` no firewall apenas para as origens necessárias. Proteja SSH e não exponha `1883`. Para uma rede privada, use DNS e certificado confiável apropriados para essa rede.
3. Obtenha um certificado TLS para o domínio, com cadeia completa e chave privada, por uma autoridade confiável. Configure sua renovação antes de entrar em operação. Para Let's Encrypt, use um método de validação compatível com sua infraestrutura; HTTP-01 exige acesso público à porta 80, enquanto DNS-01 requer controle do DNS.
4. Verifique que a JVM da API e cada microcontrolador confiam na CA usada e validam o nome do servidor. Uma CA privada exige configurar explicitamente a confiança em cada cliente.

Na máquina Linux, crie um diretório de trabalho restrito, como `/srv/psiclin-mqtt`, com as pastas `config` e `certs`. Por exemplo, com uma conta administrativa e Docker instalado:

```bash
sudo install -d -m 0700 -o "$(id -u)" -g "$(id -g)" /srv/psiclin-mqtt
cd /srv/psiclin-mqtt
mkdir config certs
```

Restrinja o acesso administrativo aos arquivos e não coloque credenciais ou chaves no Git. Os comandos seguintes são executados nesse diretório. Em hosts com mapeamento de usuários do Docker ou SELinux, adapte também as permissões e os rótulos dos volumes à configuração do host.

### 2. Configurar o Mosquitto

Crie `config/mosquitto.conf`:

```conf
listener 8883 0.0.0.0
allow_anonymous false
password_file /mosquitto/config/passwords
acl_file /mosquitto/config/acl
certfile /mosquitto/certs/fullchain.pem
keyfile /mosquitto/certs/privkey.pem
```

Crie `config/acl`, substituindo o ID da sala e adicionando uma seção para cada dispositivo:

```conf
user psiclin-backend
topic read psiclin/salas/+/presenca

user sensor-sala-12
topic write psiclin/salas/12/presenca
```

Cada sensor deve ter seu próprio usuário e acesso de escrita apenas à sua sala. A credencial do backend tem apenas leitura. Não use curingas em permissões de escrita dos sensores.

### 3. Criar credenciais

Crie o arquivo de senhas com o utilitário da própria imagem. Os comandos solicitam as senhas interativamente; não as coloque na linha de comando nem no histórico:

```bash
docker run --rm -it -v "$PWD/config:/mosquitto/config" --entrypoint mosquitto_passwd eclipse-mosquitto:2 -c /mosquitto/config/passwords psiclin-backend
docker run --rm -it -v "$PWD/config:/mosquitto/config" --entrypoint mosquitto_passwd eclipse-mosquitto:2 /mosquitto/config/passwords sensor-sala-12
```

Use `-c` **somente na criação inicial**: ele sobrescreve o arquivo. Para outros sensores, repita o segundo comando com outro usuário. Guarde cada senha em um gerenciador de segredos e disponibilize-a somente ao respectivo cliente.

### 4. Instalar certificado e permissões

Disponibilize a cadeia e a chave nos arquivos `certs/fullchain.pem` e `certs/privkey.pem`. Use arquivos reais no diretório montado, não links simbólicos para caminhos que não existam dentro do container. O processo Mosquitto deve conseguir ler o arquivo de senhas, a ACL, a cadeia e a chave, mas a chave e o arquivo de senhas não devem ser acessíveis a usuários não autorizados.

Em uma instalação Linux sem mapeamento de usuários, uma opção é conceder leitura ao grupo do processo Mosquitto. Confira o UID e o GID da imagem antes de aplicar as permissões:

```bash
docker run --rm --entrypoint id eclipse-mosquitto:2 mosquitto
MOSQUITTO_GID=$(docker run --rm --entrypoint id eclipse-mosquitto:2 -g mosquitto)
sudo chown root:"$MOSQUITTO_GID" config certs config/mosquitto.conf config/acl config/passwords certs/fullchain.pem certs/privkey.pem
sudo chmod 0750 config certs
sudo chmod 0640 config/mosquitto.conf config/acl config/passwords certs/fullchain.pem certs/privkey.pem
```

Verifique se o GID no host não concede acesso a pessoas ou processos não autorizados. Depois de aplicar essas permissões, alterações nesses arquivos exigem privilégios administrativos. Não torne a chave privada legível por todos. Após cada renovação, atualize os arquivos montados preservando proprietário e permissões, reinicie o broker e confira os logs e a validade do novo certificado. O processo de renovação e cópia deve ser automatizado e testado.

### 5. Iniciar o broker

Crie `compose.yaml` no diretório de trabalho do broker:

```yaml
services:
  broker:
    image: eclipse-mosquitto:2
    ports:
      - "8883:8883"
    volumes:
      - ./config:/mosquitto/config:ro
      - ./certs:/mosquitto/certs:ro
    restart: unless-stopped
```

Em produção, fixe uma versão ou digest da imagem aprovada pela equipe, mantenha-a atualizada e aplique atualizações de segurança. Inicie e examine os logs:

```bash
docker compose up -d
docker compose logs -f broker
```

Verifique a cadeia e o nome a partir de uma máquina que alcance o broker:

```bash
openssl s_client -connect mqtt.seudominio.com:8883 -servername mqtt.seudominio.com -verify_hostname mqtt.seudominio.com -verify_return_error </dev/null
```

O teste TLS não comprova autenticação nem ACL. Verifique também, com clientes configurados com suas próprias credenciais, que o backend consegue assinar, que cada sensor publica no próprio tópico e que uma tentativa de publicação em outra sala é negada. Não exponha senhas em comandos, logs ou capturas de tela.

### 6. Configurar a API e os dispositivos

No ambiente da API, configure as seguintes variáveis por meio do mecanismo de segredos da infraestrutura. O endereço precisa corresponder ao nome do certificado:

```properties
MQTT_ENABLED=true
MQTT_BROKER_URL=ssl://mqtt.seudominio.com:8883
MQTT_TOPIC_PREFIX=psiclin/salas
MQTT_USERNAME=psiclin-backend
MQTT_PASSWORD=<senha-do-backend>
MQTT_RECONNECT_DELAY_MS=5000
```

O cliente Java usa a configuração de confiança TLS da JVM. Com uma CA privada, configure um truststore confiável no runtime da API e garanta que o processo tenha permissão de leitura; não desative a verificação de certificados. No sensor, configure o mesmo domínio e porta, a CA confiável e suas próprias credenciais. O firmware deve validar o certificado e publicar apenas `0` e `1`, sem retain.

Reinicie a API para aplicar as variáveis. Acompanhe os logs até a mensagem de conexão e execute o teste de uma sala real controlada, verificando a API após cada transição. Use somente uma instância assinante. Não execute testes de alternância em salas de atendimento em uso.

### 7. Operação e manutenção

- Monitore disponibilidade da API e do broker, falhas de autenticação, desconexões e validade do certificado. O estado da API não indica se o sensor está online.
- Faça backup protegido das configurações e ACLs; mantenha cópias seguras das credenciais e chaves conforme a política da organização. Não é necessário armazenar mensagens para esta implementação.
- Planeje rotação de senhas, revogação por dispositivo, atualização da imagem e recuperação após falha. Depois de alterar senhas ou ACLs, reinicie o broker e valide novamente o acesso.
- Após desconexões, confirme fisicamente a situação da sala e corrija a estimativa na API. A reconexão automática não recupera os eventos perdidos.

## Problemas frequentes

| Sintoma | Verificação |
| --- | --- |
| API não conecta | Confirme `MQTT_ENABLED`, URL, porta, DNS, firewall e se o broker está ativo. No Compose, use o nome do serviço; no Windows, `localhost` funciona apenas para broker no próprio computador. |
| Falha de TLS | Confira domínio, cadeia completa, validade, horário do dispositivo, confiança da CA e permissões de leitura da chave no broker. |
| Falha de autenticação ou assinatura | Confira usuário, senha, ACL, tópico e logs do broker; não imprima a senha nos logs. |
| Mensagem chega ao broker, mas a sala não muda | Confira se a sala existe e está ativa, o ID no tópico, o payload `0` ou `1`, e se a mensagem não foi recebida como retida. Um `1` repetido não é um novo pulso. |
| Estado incorreto após falha | Verifique fisicamente a sala, corrija por `PUT` e confira `sinalAtivo`. Eventos durante a desconexão não são recuperados. |
| API responde 401 ou 403 | Autentique-se novamente e confira o perfil do usuário e as permissões de salas. |
| O broker não inicia | Confira porta ocupada, sintaxe, montagem e permissões dos arquivos de configuração, certificados e senhas. |