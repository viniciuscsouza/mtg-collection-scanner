---
type: Decision
title: Compatibilidade de harnesses e regra do modelo da sessão
description: Adaptacao da suite 100x para Hermes Agent e OpenCode, com o modelo da sessao em todo papel.
tags: [harness, hermes, opencode, model-rule, 100x]
status: deprecated
superseded_by: /AGENTS.md
generated: { by: "human:viniciuscsouza", at: "2026-11-29T12:24:00Z" }
---

# Compatibilidade: Hermes Agent e OpenCode

Como a suíte `100x` (upstream MIT) foi adaptada para rodar inteira em dois harnesses e para usar sempre o modelo da sessão corrente.

## 1. Onde as skills vivem

`.agents/skills/` na raiz do repositório.

| Harness | Como encontra | Como chama |
|---|---|---|
| Hermes Agent | lê `<raiz>/.agents/skills/` como skills de projeto, depois de `hermes skills trust` uma vez por máquina | `skill_view(name='100x-judge')`, ou pedindo em palavras |
| OpenCode | lê `.agents/skills/` de projeto sem configuração | `skill({ name: "100x-judge" })` |
| Cursor | lê `~/.agents/skills` global | `/100x` |
| Claude Code | não lê este caminho por padrão | copiar para `.claude/skills/` |

`tools/100x/skills` é symlink para `../../.agents/skills`, então `./scripts/100x ref <nome>` encontra as referências compartilhadas a partir do CLI vendorizado, e `./scripts/100x validate` valida a mesma árvore que os agentes leem.

## 2. A regra do modelo

`session.inheritModel: true` (padrão em `tools/100x/lib/config.defaults.json`). Com ele, `targetFor()` devolve `{}` para todo papel, e alvo vazio significa "o modelo desta sessão" para a ferramenta de subagente do harness.

Prova, em projeto descartável:

```sh
node tools/100x/scripts/check-session-model.mjs
```

Saída esperada: sete `ok` e nenhum `FAIL`, terminando em `The model rule holds`.

O que isso garante:

- `./scripts/100x config target review` → `{}`
- `./scripts/100x review-call --json` → `"via": "harness"`, `"delegateTask": { "target": {} }`, `"selfReview": true`
- subagente no Hermes (`delegate_task`) herda o modelo da sessão quando nenhum modelo é passado
- subagente no OpenCode herda o modelo do pai quando o agente não configura `model`

O que isso custa, e como a suíte lida com o custo:

| Risco | Resposta na skill |
|---|---|
| Judge compartilha os pontos cegos do builder | Judge roda em sessão filha, contexto novo, só com o brief e o produto; achados vão para arquivo antes de qualquer correção |
| Relatório poderia sugerir segunda opinião | Todo run grava `"model":"session"` e `"note":"self-review: ..."`; relatório e mensagem final repetem |
| `100x-grind` perder a força | Continua rodando; o veredito é escrito, e a skill diz que é self-review |
| Pressão para "melhorar" com outro modelo | `100x-setup` não pergunta modelo; trocar exige pedido explícito do dono e `100x config role review --model ...` |

## 3. Mapa de ferramentas

| A suíte diz | Hermes | OpenCode |
|---|---|---|
| Read / Edit / Write | `read_file` / `patch`, `write_file` | `read` / `edit` / `write` |
| Grep / Glob | `search_files` | `grep` / `glob` |
| Bash | `terminal`, `background=true` para servidor | `bash` com opção de background |
| Iniciar subagente | `delegate_task(tasks=[{goal, context}])` | ferramenta `subagent` |
| Esperar subagente | filho responde entre turnos; `delegate_task(action='list')` | filho roda em background e reporta quando fica ocioso |
| Cancelar subagente | `delegate_task(action='stop', subagent_id=…)` | cancelamento da sessão filha |
| Pergunta ao dono | `clarify` | perguntar no chat |
| Screenshots do produto | `./scripts/100x shots` | idem |
| Agendamento | `cronjob_manage` | scheduler do `opencode.json` |

Mapa completo: `.agents/skills/100x/references/harness-hermes.md` e `harness-opencode.md`.

## 4. O que foi reescrito nas skills

| Arquivo | Mudança |
|---|---|
| Todos os 13 `SKILL.md` | bloco de compatibilidade logo após o título; `compatibility` e `metadata` carimbados por `tools/100x/scripts/stamp-skills.mjs` (licença, versão, repositório, `upstream`, `adapted_for`) |
| `100x/SKILL.md` | tabela de modos, chamada de skill, descoberta do CLI, linha de modelo no pre-flight, bullets de judge/children/helpers trocados pelos do harness; detalhe movido para as novas referências para caber no orçamento de tokens |
| `100x-setup` | reescrita: não pergunta modelo, confere a regra e remove `review.command` herdado |
| `100x-judge` | passo 5 (`command`/`harness`/`none`) e a verificação de modelo reescritos; falha do child tratada como perda de contexto, não de modelo |
| `100x-overnight`, `100x-solo`, `100x-grind`, `100x-mockup` | modelos e ferramentas citados no texto passaram a "modelo da sessão" e ao nome do subagente de cada harness |
| `100x-bakeoff` | não roda aqui: depende de recibo assinado do SDK do Cursor. A skill explica em três linhas e não finge resultado |
| `references/harness-models.md`, `harness-hermes.md`, `harness-opencode.md` | novos |
| `references/apps.md` | tabela com Hermes e OpenCode, seções de "de onde vêm os modelos" e "escolher judge" reescritas para esta cópia; seções de Cursor/Claude/Codex marcadas como não aplicáveis |
| `references/plans.md` | marcada como não usada nesta cópia |
| `references/open.md`, `words.md`, `polish.md`, `variants.md`, `prompt.md`, `prompt-example.md`, `solo.md` | frases que mandavam escolher ou comparar modelo reescritas |

Nenhum `name` de skill e nenhum `description` foi trocado: são o gatilho pelo qual o modelo escolhe a skill.

## 5. Patches no CLI

Listados com arquivo e símbolo em [`../tools/100x/PATCHES.md`](../tools/100x/PATCHES.md). Resumo: uma opção de configuração nova (`session.inheritModel`), alvo vazio para todo papel, `--clear` permitido no judge, `selfReview` verdadeiro, e textos de diagnóstico coerentes.

## 6. Atualizar a partir do upstream

```sh
git clone --depth 1 https://github.com/DeadInternetStudios/100x-engineer-skill /tmp/100x-up
cp -r /tmp/100x-up/skills/. .agents/skills/          # sobrescreve o texto base
cp -r /tmp/100x-up/bin /tmp/100x-up/lib /tmp/100x-up/vendor tools/100x/
```

Depois, reaplique os patches de `PATCHES.md` e o bloco de compatibilidade nas skills, rode `node tools/100x/scripts/stamp-skills.mjs`, `./scripts/100x validate` e `node tools/100x/scripts/check-session-model.mjs`. Sem isso, uma re-sincronização devolve o comportamento de escolher modelos.

## 7. Limites conhecidos

- **Judge é self-review.** É a escolha do dono deste repositório: um modelo só, o da sessão. A suíte não esconde isso em nenhum relatório.
- **`100x-bakeoff` não roda** sem o SDK do Cursor, porque o veredito exige recibo assinado do modelo que rodou.
- **`100x browsers` baixa Chromium** na primeira vez que um run precisa de screenshots. Sem isso, `100x shots` e as checagens de tela não rodam; a skill registra a falta em vez de inventar.
- **Windows**: os symlinks (`skills`, `tools/100x/skills`) precisam de Developer Mode ou de cópia física. Não testado aqui.
