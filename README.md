# SICS — Sistema Integrado de Identificação e Chamada Silenciosa

Back-end do TCC **TechFy**: controle de acesso escolar com RFID e chamada visual no pátio, sem microfone nem caixa de som.

O objetivo é organizar a saída do **1º ao 5º ano** de forma silenciosa. O responsável (ou a inspetora) aproxima o cartão na portaria; o nome do aluno aparece na TV do pátio; a criança vai até o portão; a tag confirma a saída e some da tela.

## Como o sistema funciona

```
[ Cartão RFID ] → [ Leitor / ESP32 na portaria ]
                           │
                      HTTP (API)
                           ▼
              [ Servidor SICS + MySQL ]
                           │
                    WebSocket STOMP
                           ▼
              [ Painel digital no pátio ]
```

1. A secretaria cadastra turma, aluno, responsável e o UID do cartão RFID. O aluno pode ter **até 2 cartões** (apenas o 1º é obrigatório). O responsável pode ter qualquer parentesco (mãe, pai, avó, tio, tutor…), já que a criança pode não ter pais.
2. Na portaria, o leitor envia somente UID e ponto para `POST /api/leituras`.
3. Para cartão de responsável, o servidor retorna os filhos vinculados e suas fotos; a tela de atendimento pede que o responsável confirme a criança.
4. Após a confirmação, o cliente envia UID e `alunoId` para `POST /api/leituras/confirmacao`; só então o servidor coloca o aluno na fila e publica `INSERIR`.
5. O painel da TV, conectado em `/ws` e inscrito em `/topic/patio`, recebe o evento `INSERIR`. A tela mostra só o necessário pela LGPD: **primeiro nome + inicial do sobrenome + turma** (ex.: `Lucas S. - 3º Ano B`).
6. No portão, uma nova leitura com `ponto: PORTAO` confirma a saída, grava o evento e envia `REMOVER` para a TV.
7. Se o cartão foi esquecido, a inspetora usa `POST /api/chamadas/manual` com matrícula ou `alunoId`.

O cartão pode ser do **aluno** ou do **responsável**. A tela que apresenta as fotos e confirma o filho ainda precisa ser implementada no aplicativo/terminal da portaria; este repositório fornece os endpoints e os dados para esse fluxo.

## O que este repositório é hoje

Este projeto é o **servidor central** (API REST + WebSocket + JPA/MySQL). Ainda não inclui:

- firmware do ESP32 / leitor
- tela React do pátio
- painel web da secretaria
- login JWT e perfis (admin, inspetor, professor)

## Stack

| Camada        | Tecnologia                          |
|---------------|-------------------------------------|
| Linguagem     | Java 21                             |
| Framework     | Spring Boot 4.1.1                   |
| API           | REST (`spring-boot-starter-webmvc`) |
| Tempo real    | WebSocket + STOMP                   |
| Persistência  | Spring Data JPA + MySQL             |
| Validação     | Bean Validation                     |

## Como o back-end está organizado

```
src/main/java/br/com/projetosigse/
  config/        CORS e WebSocket
  controller/    Endpoints REST
  dto/           Contratos JSON
  exception/     Erros da API
  model/         Entidades JPA
  repository/    Acesso ao banco
  service/       Regras (leitura, fila, cadastro)
  util/          Nome no painel (LGPD)
```

Arquivos-chave do tempo real:

- `config/WebSocketConfig.java` — endpoint `/ws`
- `service/PatioNotificador.java` — envio para `/topic/patio`
- `service/ChamadaService.java` — dispara `INSERIR` / `REMOVER`

## Como rodar

1. Instale **JDK 21+** e **MySQL**.
2. Ajuste usuário e senha em `src/main/resources/application.properties`. O banco `sigse` é criado automaticamente.
3. Suba a aplicação (`ProjetoSigseApplication`) no IntelliJ/Cursor ou:

```bash
./mvnw spring-boot:run
```

No Windows:

```bat
mvnw.cmd spring-boot:run
```

4. A API fica na porta definida por `server.port` em `application.properties` (por padrão: `http://localhost`, porta 80, que é o destino do proxy do front-end). Para usar outra porta, defina a variável de ambiente `SERVER_PORT` e atualize o destino em `proxy.conf.json` no front-end.
5. Teste os endpoints no Postman. Passo a passo em [docs/API.md](docs/API.md).

## Documentacao interativa da API (Swagger)

Com a aplicacao em execucao, acesse `http://localhost/swagger-ui/index.html` para explorar e testar os endpoints. A especificacao OpenAPI em JSON fica disponivel em `http://localhost/v3/api-docs`.

Para abrir a documentacao a partir de outro computador na mesma rede, substitua `localhost` pelo IP do computador que executa o back-end (por exemplo, `http://192.168.1.50/swagger-ui/index.html`). A porta deve corresponder ao valor de `server.port` em `src/main/resources/application.properties`.

## WebSocket do pátio

- Conexão: `ws://localhost/ws` (STOMP; SockJS também está habilitado)
- Tópico: `/topic/patio`
- Eventos:

```json
{
  "acao": "INSERIR",
  "chamada": {
    "id": 1,
    "alunoId": 1,
    "nomeExibicao": "Lucas S.",
    "turma": "3º Ano B",
    "fotoUrl": null,
    "status": "AGUARDANDO"
  }
}
```

`acao` pode ser `INSERIR` ou `REMOVER`. Quem entra depois na TV também pode consultar `GET /api/chamadas` para montar a fila atual.

## Privacidade (LGPD)

O painel **não** exibe nome completo, CPF nem dados do responsável. Só primeiro nome, inicial do sobrenome, turma e foto opcional.

## Próximos passos

- Autenticação e perfis de acesso
- Interface da secretaria / inspetoria
- Painel visual do pátio
- Integração com o leitor RFID (ESP32)
