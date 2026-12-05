# AGENTS.md

Instruções para qualquer agente de IA (Hermes, OpenCode, Claude Code, Codex, Cursor, subagentes) que trabalhe neste repositório.

## 1. Contexto

`mtg-collection-scanner` é um projeto de scanner/gerenciador de coleção de Magic: The Gathering. O repositório contém o app Android (`mtg-scanner-android/`, Kotlin + Jetpack Compose + CameraX + ML Kit + Room, offline) e o terreno de trabalho (skills, knowledge base, docs).

Não invente escopo, stack ou requisito de produto por conta própria. Decisão sobre stack e arquitetura é do dono.

O que existe hoje:

- a skill `hardmode`, em `.agents/skills/hardmode/`, é o método de engenharia obrigatório do repositório;
- a skill `okf-open-knowledge-format`, em `.agents/skills/okf-open-knowledge-format/`, define o formato do knowledge base;
- o knowledge base em `docs/`, como bundle OKF v0.3 (ver seção 3);
- as referências de compatibilidade e notas de projeto em `docs/`;
- o apenso de produção em `mtg-scanner-android/`.

## 2. A skill é obrigatória, sempre

A skill `hardmode` (`.agents/skills/hardmode/SKILL.md`) é o método de trabalho deste repositório. Não é sugestão.

- **Quando**: em qualquer trabalho, sem exceção. Feature, correção de uma linha, refatoração, pergunta técnica, revisão, documentação. O dono dispensou a exceção de "trabalho pequeno" que existia antes. A skill é agnóstica de harness: a mesma árvore roda em Hermes, OpenCode, Claude Code, Codex e Cursor.
- **Como carregar, antes de qualquer resposta ou ação**:
  - Hermes: `skill_view(name='hardmode')`. Se a lista não mostrar as skills, rode `hermes skills trust` na raiz do repositório, uma vez.
  - OpenCode: `skill({ name: "hardmode" })`. O OpenCode lê `.agents/skills/` sozinho.
  - Claude Code, Codex, Cursor, outro harness: leia `.agents/skills/hardmode/SKILL.md` integralmente no contexto atual. Se o harness expõe a skill pelo nome, use o nome.
  - Amigos da `hardmode` (playbooks, princípios, workflows) vivem em caminhos relativos a `.agents/skills/hardmode/`. Ao delegar para subagente, passe o caminho absoluto da pasta da skill e abra o pedido com `Leia <caminho-absoluto>/worker.md antes de qualquer outra ação.`
- **Playbook**: classifique a tarefa na tabela de playbooks do `SKILL.md`, abra `playbooks/<nome>.md` e copie seus passos no checklist antes de começar. Não encaixou, roteie para `workflows/figure-it-out.md`.
- **Princípios**: leia o arquivo completo de cada princípio em `principles/` apenas quando ele se aplicar à tarefa. Na entrega, cite apenas os princípios lidos nesta sessão e diga qual decisão cada um alterou.
- **Verificação**: prove na superfície real (CLI, teste, E2E, browser, processo real ou harness local). "Compila" ou "teste unitário com mock" não é prova.
- A skill é **sticky**: vale nos turnos seguintes até o dono dispensar.

## 3. Knowledge base em `docs/`, formato OKF

`docs/` é um bundle [Open Knowledge Format (OKF) v0.3](https://github.com/open-knowledge-format/open-knowledge-format) (skill `okf-open-knowledge-format`, em `.agents/skills/okf-open-knowledge-format/`). Você mantém o knowledge base atualizado como parte de cada tarefa com conhecimento durável. Não é opcional nem pós-trabalho separado.

**Estrutura do bundle**:

- `docs/index.md`: índice raiz do bundle. É o único `index.md` com frontmatter; carrega `okf_version: "0.3"`, `title`, `description` e `license`. Regenerar ou editar índices de subdiretório nunca remove esse frontmatter.
- `docs/log.md`: histórico de mudanças, mais recente primeiro, sem frontmatter. Registre aí cada criação, alteração material e depreciação de conceito.
- Um arquivo `.md` por conceito, com YAML frontmatter contendo `type` (campo obrigatório do OKF) e, quando a informação existir, `title`, `description`, `tags`, `status`, `generated`, `verified`, `stale_after` e `sources`.
- `index.md` de subdiretório: sem frontmatter, lista os conceitos do diretório com a descrição do frontmatter de cada um. Links markdown padrão, nunca `[[wikilinks]]`.
- `docs/assets/`: imagens e arquivos não-`.md`. São assets do bundle, não conceitos.

**Quando atualizar** (crie ou edite um conceito na mesma sessão da tarefa):

- decisão de produto, arquitetura, stack ou processo do dono;
- mudança de comportamento, interface ou forma de operar o app;
- resultado de investigação, verificação ou medição;
- correção depreciação ou troca de skill, ferramenta ou regra;
- qualquer fato que um agente futuro precisaria para não reaprender a mesma coisa.

**Como escrever a nota** (fiel ao formato OKF):

- Não invente dado. Sem `type` conhecido, sem schema, sem fonte: deixe de fora. Sem `stale_after` conhecido, não invente data.
- Preservar campos desconhecidos ao editar. Não apague frontmatter que você não reconhece.
- Provenance: cada afirmação que depende de fonte externa ganha `sources` no frontmatter e referência `[^id]` no corpo. O `id` é a chave, não a posição na lista.
- Trust: só marque `verified` com ator `human:<id>` se uma pessoa revisou de fato. Após reescrever o conceito, atualize `generated.at`; a revisão anterior deixa de ser atual.
- Depreciação: mantenha o arquivo, marque `status: deprecated` e aponte `superseded_by` quando houver conceito que o substitui. Renomeação deixa um stub no caminho antigo.

**Ciclo de update** (toda sessão com mudança durável):

1. Criar ou editar o conceito em `docs/`.
2. Atualizar `docs/index.md` (e `index.md` de subdiretório, quando houver) com a entrada nova ou corrigida, usando a descrição do frontmatter.
3. Registrar a mudança em `docs/log.md`, data mais recente no topo.
4. Validar o bundle e corrigir o que o validador apontar.
5. Incluir `docs/` no commit da tarefa. Knowledge base e código mudam juntos.

**Validação**:

```sh
# Bundle OKF em docs/
.agents/skills/okf-open-knowledge-format/scripts/validate.sh docs/

# Skill hardmode (ver seção 5)
.agents/skills/hardmode/scripts/validate-hardmode.sh
```

Bundle sem conflito E3 (arquivo reservado com estrutura inesperada) permanece válido. Avisos não bloqueiam, mas corrija-os na mesma mudança quando forem seus.

## 4. Regra do modelo: o da sessão, sempre

Toda tarefa roda no **modelo da sessão que está executando**, inclusive subagentes, judges e briefs autônomos.

- Nenhum arquivo, nota, log ou prompt deste repositório nomeia modelo, versão de modelo ou provedor. Não escolha, não sugira, não pergunte qual modelo usar.
- Em subagente, **não passe modelo**. O filho herda o modelo da sessão. Papéis abstratos (`principal`, `worker-rápido`, `painel-diverso`) resolvem para o modelo da sessão quando o ambiente não permite configuração. Passar um modelo quebra a regra.
- Revisão de código independe de modelo: é self-review em contexto novo, na mesma sessão. Registre assim: modelo "session", nota "self-review: same model, fresh context". Nunca escreva que outro modelo olhou.

## 5. Estrutura

```
AGENTS.md                                      estas instruções
.agents/skills/                                fonte canônica das skills
  hardmode/                                    método de engenharia obrigatório
  okf-open-knowledge-format/                   formato do knowledge base
  byom-image/ deep-research/ gemini-frontend-design/
  skill-creator/ theme-factory/               resto do catálogo, sem método próprio
skills -> .agents/skills                       atalho para quem procura em skills/
docs/                                          knowledge base (bundle OKF v0.3)
  index.md                                     índice raiz do bundle, com frontmatter
  log.md                                       histórico de mudanças, sem frontmatter
  *.md                                         conceitos do knowledge base
  assets/                                      imagens do bundle, não-conceitos
mtg-scanner-android/                           aplicativo Android nativo
CHANGELOG.md                                   histórico de versões (SemVer + Keep a Changelog)
THIRD-PARTY.md                                 créditos e licenças de terceiros
```

## 6. Regras que não se quebram

1. **Não renomeie skill nem mude o `description`** de nenhuma skill: é o texto pelo qual o modelo escolhe a skill.
2. **Depois de editar qualquer `SKILL.md` em `.agents/skills/hardmode/`**, rode `.agents/skills/hardmode/scripts/validate-hardmode.sh`. Não entregue com ele falhando.
3. **Não escreva modelo, versão de modelo ou provedor** em skill, nota, commit ou relatório.
4. **Não faça deploy, não publique, não crie recurso pago** sem pedido explícito do dono.
5. **Não conecte assuntos por conta própria**: se algo lembrar outro projeto do dono, sugira em uma linha e espere.
6. **Commit local com mensagem clara** é permitido; push e PR só quando o dono pedir (ou quando a tarefa pedida for publicar).
7. **Não ventile conhecimento durável só no chat.** Se a tarefa produziu decisão, medição ou regra que vale para o futuro, ela entra em `docs/` (seção 3) na mesma sessão.

## 7. Convenções

- Documentação e conversa com o dono: **português do Brasil**. Código, nomes de arquivo de código, mensagens de erro e commits: **inglês**.
- Commits: `tipo(escopo): resumo` (`docs(agents): declara hardmode e knowledge base OKF`).
- Toda afirmação quantitativa em documento vem de execução real, com o comando e a saída junto. Sem número inventado.

## 8. Quando o dono pedir código antes dos requisitos

Registre primeiro a decisão em `docs/` (nota conceito OKF, com a pergunta respondida e a alternativa descartada) e só então implemente. Stack e arquitetura são decisão do dono, não do agente.
