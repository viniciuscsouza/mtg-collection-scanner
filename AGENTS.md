# AGENTS.md

Instruções para qualquer agente de IA (Hermes, OpenCode, Claude Code, Codex, Cursor, subagentes) que trabalhe neste repositório.

## 1. Contexto

`mtg-collection-scanner` é um projeto de scanner/gerenciador de coleção de Magic: The Gathering. **Nesta fase o repositório é o terreno, não o produto**: não há código de aplicação, stack escolhida nem requisitos fechados. O dono do projeto vai trazer os detalhes do produto depois. Não invente escopo, não crie app, não escolha stack por conta própria.

O que existe hoje:

- a skill `100x` (suíte de 13 skills) adaptada em `.agents/skills/`;
- o CLI `100x` vendorizado em `tools/100x/`;
- as referências de compatibilidade para os dois harnesses de trabalho.

## 2. A skill é obrigatória

A skill `100x` (base: [DeadInternetStudios/100x-engineer-skill](https://github.com/DeadInternetStudios/100x-engineer-skill), MIT, adaptada aqui) é o método de trabalho deste repositório. Não é sugestão.

- **Quando**: qualquer trabalho que valha plano, teste e revisão — feature, app novo, mudança grande. Correção de uma linha ou pergunta não passam pela skill (o próprio `100x` diz isso).
- **Como carregar**:
  - Hermes: `skill_view(name='100x')`, e os modos por nome (`skill_view(name='100x-judge')`). Se a lista não mostrar as skills, rode `hermes skills trust` na raiz do repositório, uma vez.
  - OpenCode: `skill({ name: "100x" })`. O OpenCode lê `.agents/skills/` sozinho.
- **Como invocar o trabalho**: um brief começando por `100x` (ex.: `100x um scanner de coleção que lê uma lista do Arena`) entra no pipeline completo. Outros modos: `100x-mockup`, `100x-overnight`, `100x-judge`, `100x-grind`, `100x-solo`, `100x-status`, `100x-continue`, `100x-report`, `100x-wrapup`, `100x-setup`, `100x-adhd`, `100x-bakeoff`.
- **Leitura obrigatória antes da primeira execução**: `100x ref harness-models`, e depois `100x ref harness-hermes` ou `100x ref harness-opencode` conforme o harness em uso.
- A skill é **sticky**: uma vez invocada, vale nos turnos seguintes até o dono dispensar.

## 3. Regra do modelo: o da sessão, sempre

Toda tarefa — builder, judge de cada rodada, judge de cada loop, children, briefs overnight — roda no **modelo da sessão que está executando**, inclusive em subagentes e em qualquer outro tipo de uso.

- Nenhum arquivo, nota, log ou prompt deste repositório nomeia um modelo. Não escolha, não sugira, não pergunte qual modelo usar.
- Em subagente, **não passe modelo**: no Hermes o filho herda o modelo da sessão, no OpenCode o subagente herda quando nenhum modelo está configurado. Passar um modelo é a única forma de quebrar a regra.
- O judge roda no mesmo modelo, em contexto novo (sessão filha). Isso é um **self-review** e todo run registra assim: `100x run set review '{"status":"reviewed","model":"session","note":"self-review: same model, fresh context"}'`. Nunca escreva que outro modelo olhou.
- O custo dessa escolha (o judge compartilha os pontos cegos do builder) e o que a skill faz a respeito estão em `.agents/skills/100x/references/harness-models.md`.
- Se o dono pedir explicitamente um segundo modelo, aí sim: `./scripts/100x config role review --model <id> --provider <provider> --global`. Nunca por iniciativa própria.

## 4. O CLI

O CLI vai junto no repositório. Não instale nada.

```sh
./scripts/100x doctor      # saúde do checkout
./scripts/100x validate    # skills: frontmatter, links, orçamento de linhas
./scripts/100x --help      # todos os comandos
./scripts/100x ref apps    # referências compartilhadas da suíte
```

- De qualquer diretório: `node tools/100x/bin/100x.mjs <comando>`.
- **Nunca** rode `100x install`: ele ligaria uma segunda cópia das skills na home.
- Chromium/Playwright, uma vez por máquina, só se o run precisar de screenshots: `./scripts/100x browsers`.

## 5. Estrutura

```
AGENTS.md                    estas instruções
.agents/skills/              13 skills da suíte 100x (fonte canônica)
  100x/                      router + references/ (inclui harness-*.md)
  100x-*/                    um modo por pasta
skills -> .agents/skills     atalho para quem procura em skills/
tools/100x/                  CLI vendorizado (bin, lib, vendor, package.json)
  PATCHES.md                 o que foi mudado em relação ao upstream
scripts/100x                 wrapper: executa o CLI do repositório
docs/                        decisões e notas do projeto
```

## 6. Regras que não se quebram

1. **Não edite `tools/100x/lib` sem registrar em `tools/100x/PATCHES.md`.** O diretório é cópia do upstream; toda alteração precisa de motivo e de linha no documento.
2. **Não renomeie skill nem mude o `description`** de nenhuma skill: é o texto pelo qual o modelo escolhe a skill.
3. **Depois de editar qualquer `SKILL.md`**, rode `./scripts/100x validate` e `node tools/100x/scripts/stamp-skills.mjs`. O validate falha se o frontmatter sai do padrão.
4. **Sem travessão longo (—)** dentro das skills: o validate recusa. Use vírgula, ponto ou parênteses.
5. **Não escreva modelo, versão de modelo ou provedor** em skill, nota, commit ou relatório.
6. **Não faça deploy, não publique, não crie recurso pago** sem pedido explícito do dono.
7. **Não conecte assuntos por conta própria**: se algo lembrar outro projeto do dono, sugira em uma linha e espere.
8. **Commit local com mensagem clara** é permitido; push e PR só quando o dono pedir (ou quando a tarefa pedida for publicar).

## 7. Convenções

- Documentação e conversa com o dono: **português do Brasil**. Código, nomes de arquivo de código, mensagens de erro e commits: **inglês**.
- Commits: `tipo(escopo): resumo` (`docs(compat): explica o mapa do Hermes`).
- Estado de run da 100x fica em `.100x/` e não é versionado.
- Toda afirmação quantitativa em documento vem de execução real, com o comando e a saída junto. Sem número inventado.

## 8. Quando o dono pedir código antes dos requisitos

Registre primeiro a decisão em `docs/` (uma nota curta, com a pergunta respondida e a alternativa descartada) e só então implemente. Stack e arquitetura são decisão do dono, não do agente.
