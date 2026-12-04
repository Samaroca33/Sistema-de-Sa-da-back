# API SIGSE — como acessar e testar no Postman

Base URL: `http://localhost` (porta 80, compatível com o proxy padrão do frontend em `proxy.conf.json`). Se mudar a porta via `SERVER_PORT`, atualize também o destino do proxy.

A aplicação precisa estar rodando e o MySQL ligado. No Postman, use **Body → raw → JSON** nas requisições POST/PUT. O sistema não cria mais turmas, alunos, responsáveis ou usuários de demonstração ao iniciar; cadastre seus próprios dados pela API.

Nas atualizações (`PUT /api/{recurso}/{id}`), envie somente os campos que deseja alterar. Campos omitidos permanecem inalterados. Para desativar aluno/cartão, envie `"ativo": false`. `GET /api/alunos` e `GET /api/alunos/{id}` retornam somente alunos ativos; use `GET /api/alunos/inativos` para consultar os inativos e `PATCH /api/alunos/{id}/ativar` para reativar um aluno.

Para enviar ou trocar a foto, use `POST /api/alunos/{id}/foto` como `multipart/form-data`, com o campo `foto` contendo um arquivo JPEG ou PNG de até 5 MB. A resposta inclui `fotoUrl`; o arquivo fica disponível em `/uploads/fotos/...`. Para remover a foto na edição, chame `DELETE /api/alunos/{id}/foto`; alternativamente, envie `"fotoUrl": null` no `PUT /api/alunos/{id}`. O endpoint DELETE retorna o aluno atualizado com `fotoUrl` vazio.

Para excluir cadastros, use `DELETE /api/turmas/{id}`, `DELETE /api/alunos/{id}`, `DELETE /api/responsaveis/{id}` ou `DELETE /api/cartoes/{id}`. Em caso de sucesso, a API retorna `204 No Content`; uma turma vinculada a alunos não pode ser excluída (`422`). A exclusão de responsável também remove seus cartões e vínculos com alunos. Em alunos, `DELETE /api/alunos/{id}` apenas desativa o cadastro e preserva todos os dados relacionados; ele pode ser reativado pelo endpoint indicado acima. Para apagar o aluno e seus cartões, vínculos, chamadas e eventos de acesso permanentemente, use `DELETE /api/alunos/{id}/permanente`. Essa exclusão apaga o histórico e não pode ser desfeita.

Não há login ainda: qualquer cliente na rede local pode chamar a API.

## Ordem sugerida de teste

Cadastre turma → aluno (com pelo menos 1 cartão) → (opcional) responsáveis e vínculo → leitura na portaria → fila → saída no portão.

### 1. Criar turma

`POST /api/turmas`

```json
{
  "nome": "3º Ano B",
  "serie": 3,
  "turno": "TARDE",
  "anoLetivo": 2026
}
```

`serie` deve ser de 1 a 5. Guarde o `id` da resposta.

`GET /api/turmas` lista todas. `GET /api/turmas/{id}` e `PUT /api/turmas/{id}` consultam e atualizam.

Exemplo: `PUT /api/turmas/1` com `{"turno":"MANHÃ"}` altera apenas o turno.

### 2. Criar aluno

`POST /api/alunos`

```json
{
  "nome": "Lucas Silva",
  "email": null,
  "cpf": null,
  "dataNascimento": "2016-03-12",
  "matricula": "2026001",
  "fotoUrl": null,
  "ativo": true,
  "turmaId": 1,
  "cartaoUid": "AABBCCDD",
  "cartaoUid2": "11223344"
}
```

`turmaId` deve ser o identificador de uma turma cadastrada. O aluno fica vinculado a ela, e a resposta inclui `turmaId` e `anoLetivo`; `turma` e `serie` também são preenchidos com os dados dessa turma. Sem `turmaId`, os campos `turma` e `serie` podem ser informados como texto, mas não haverá ano letivo associado.

**Cartões RFID do aluno:** o aluno pode ter **até 2 cartões**, e **apenas 1 é obrigatório**.

- `cartaoUid` (obrigatório): cartão principal. Sem ele, a API responde `422`.
- `cartaoUid2` (opcional): segundo cartão. Só pode ser enviado junto com `cartaoUid` e precisa ser diferente dele.
- Os cartões são gravados na mesma transação do aluno: se um UID já existir, nada é salvo.
- Depois do cadastro, use `/api/cartoes` para trocar, adicionar o 2º ou remover um cartão. Um 3º cartão é recusado (`422`) e o último cartão ativo do aluno não pode ser excluído nem desativado.

**Responsáveis:** o cadastro aceita `responsavelNome`, `responsavelParentesco` e `responsavelTelefone`. O parentesco é texto livre e a categoria é **"Responsáveis"**, pois engloba vários parentescos (mãe, pai, avó, avô, tio(a), irmão(ã) maior, padrasto, madrasta, tutor(a) legal etc.). Uma criança pode não ter pais, então nada exige que o responsável seja pai ou mãe.

O cadastro também aceita os campos `serie`, `turma`, `utilizaVan` e `motoristaVanId`. A foto é opcional; para cadastrar sem foto, não envie `fotoUrl`.

Filtros: `GET /api/alunos?nome=Lucas` ou `GET /api/alunos?turmaId=1`.

### 3. Responsáveis e vínculo (opcional)

`POST /api/responsaveis`

```json
{
  "nome": "Maria Silva",
  "telefone": "11999999999",
  "parentesco": "Avó"
}
```

`parentesco` é texto livre (Mãe, Pai, Avó, Avô, Tio(a), Tutor(a) legal...). Um aluno pode ter vários responsáveis vinculados, de qualquer parentesco.

`POST /api/responsaveis/vinculos`

```json
{
  "alunoId": 1,
  "responsavelId": 1
}
```

### 4. Cadastrar cartão RFID

`POST /api/cartoes`

Cartão do aluno (máximo de **2 por aluno**; o 1º já é criado junto com o aluno via `cartaoUid`):

```json
{
  "uid": "AABBCCDD",
  "tipo": "ALUNO",
  "ativo": true,
  "alunoId": 1
}
```

Cartão do responsável:

```json
{
  "uid": "11223344",
  "tipo": "RESPONSAVEL",
  "ativo": true,
  "responsavelId": 1
}
```

O `uid` é o código que o leitor Mifare envia. No Postman, use qualquer string para simular.

Para identificar o cartão sem criar chamada, use `GET /api/cartoes/identificar?uid=AABBCCDD`. Um cartão de aluno retorna:

```json
{
  "confirmacaoNecessaria": false,
  "alunos": [],
  "chamada": null,
  "aluno": {
    "alunoId": 1,
    "nome": "Lucas Silva",
    "fotoUrl": "https://exemplo.com/fotos/lucas.jpg"
  }
}
```

Um cartão de responsável retorna `confirmacaoNecessaria: true` e a lista `alunos` para escolha. A consulta não altera a fila nem registra evento. Após a confirmação na interface, use `POST /api/chamadas/manual` com o `alunoId` para criar a chamada manual.

### 5. Leitura do cartão na portaria

`POST /api/leituras`

```json
{
  "uid": "11223344",
  "ponto": "PORTARIA"
}
```

O leitor envia somente o UID e o ponto (`PORTARIA` ou `PORTAO`). Ao ler um cartão de responsável na portaria, a resposta contém os filhos vinculados com nome e `fotoUrl`, sem chamar a criança na TV:

```json
{
  "confirmacaoNecessaria": true,
  "alunos": [
    {
      "alunoId": 1,
      "nome": "Lucas Silva",
      "fotoUrl": "https://exemplo.com/fotos/lucas.jpg"
    }
  ],
  "chamada": null
}
```

O aplicativo/tela de atendimento deve exibir a foto e pedir que o responsável confirme a criança. Depois da confirmação, envie o UID lido e o ID do filho escolhido:

`POST /api/leituras/confirmacao`

```json
{
  "uid": "11223344",
  "alunoId": 1
}
```

Somente essa confirmação cria a chamada e publica `INSERIR` no WebSocket da TV. Cartões de aluno continuam chamando diretamente na portaria.

### 6. Ver a fila do pátio

`GET /api/chamadas`

Retorna só chamadas com status `AGUARDANDO`. O `nomeExibicao` já vem no formato LGPD (`Lucas S.`).

### 7. Liberação manual (esqueceu o cartão)

`POST /api/chamadas/manual`

```json
{
  "matricula": "2026001"
}
```

Ou `{ "alunoId": 1 }`.

### 8. Confirmar saída no portão

Mesmo endpoint de leitura, com outro ponto:

`POST /api/leituras`

```json
{
  "uid": "AABBCCDD",
  "ponto": "PORTAO"
}
```

Alternativa sem RFID: `POST /api/chamadas/{id}/saida` (use o `id` da chamada).

A TV recebe `REMOVER` e o aluno some da fila.

### 9. Histórico

`GET /api/eventos/aluno/{alunoId}`

Registra chamada na portaria, saída no portão e liberação manual.

## Mapa rápido

| Método | Caminho | Uso |
|--------|---------|-----|
| POST | `/api/turmas` | Cadastrar turma |
| GET | `/api/turmas` | Listar turmas |
| PUT | `/api/turmas/{id}` | Atualizar turma |
| POST | `/api/alunos` | Cadastrar aluno |
| GET | `/api/alunos` | Listar / buscar |
| PUT | `/api/alunos/{id}` | Atualizar aluno |
| DELETE | `/api/alunos/{id}/foto` | Remover foto do aluno |
| POST | `/api/responsaveis` | Cadastrar responsável |
| POST | `/api/responsaveis/vinculos` | Ligar aluno ao responsável |
| POST | `/api/cartoes` | Vincular UID RFID |
| GET | `/api/cartoes/identificar?uid={uid}` | Identificar cartão sem criar chamada |
| POST | `/api/leituras` | Receber UID e ponto do leitor; buscar foto para confirmação |
| POST | `/api/leituras/confirmacao` | Confirmar filho e disparar chamada na TV |
| GET | `/api/chamadas` | Fila ativa do pátio |
| POST | `/api/chamadas/manual` | Chamada sem cartão |
| POST | `/api/chamadas/{id}/saida` | Confirmar saída pelo id |
| GET | `/api/eventos/aluno/{id}` | Relatório de acesso |

## Erros comuns

| Situação | O que conferir |
|----------|----------------|
| Connection refused | Confira se a aplicação está rodando em `http://localhost` (porta 80) e se essa porta não está sendo usada por outra instância |
| Erro de banco / Communications link failure | MySQL parado ou senha diferente do `application.properties` |
| 404 Cartão RFID não encontrado | UID diferente do cadastrado (o sistema grava em maiúsculas) |
| 422 Cartão RFID inativo | `ativo` do cartão está `false` |
| 422 Ponto inválido | Use `PORTARIA` ou `PORTAO` |

## WebSocket (não é REST)

No Postman, o fluxo do TCC se testa pelas URLs acima. O painel da TV usa:

- endpoint STOMP: `/ws`
- tópico: `/topic/patio`

Detalhes no [README principal](../README.md).
