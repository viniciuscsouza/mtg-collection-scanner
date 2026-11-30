# mtg-collection-scanner

Scanner e gerenciador offline de coleção de Magic: The Gathering para Android (`v0.2.0`).

- **Aplicativo Android**: [`mtg-scanner-android/`](mtg-scanner-android/) — app nativo em Kotlin + Jetpack Compose + CameraX + ML Kit + Room, 100% offline, com exportação CSV para ManaBox e Moxfield.
- **Histórico de versões**: [`CHANGELOG.md`](CHANGELOG.md).
- **Instruções para agentes de IA**: [`AGENTS.md`](AGENTS.md). É a fonte de verdade de como se trabalha aqui.
- **Skills**: [`.agents/skills/`](.agents/skills/) contém as 13 skills da suíte `100x`. Comece por [`100x`](.agents/skills/100x/SKILL.md).
- **CLI**: [`tools/100x/`](tools/100x/), vendorizado e com patches documentados em [`tools/100x/PATCHES.md`](tools/100x/PATCHES.md).
- **Decisões de UI e compatibilidade**: [`docs/`](docs/) ([tema Indigo HUD](docs/ui-theme-indigo-hud.md), [reforma de tipografia e ícones](docs/ui-typography-icons-overhaul.md), [compatibilidade](docs/compatibilidade.md)).
- **Licença**: MIT. Terceiros e créditos em [`THIRD-PARTY.md`](THIRD-PARTY.md).

## O que é a skill `100x`

[100x Engineer Skill](https://github.com/DeadInternetStudios/100x-engineer-skill) (MIT, de Dead Internet Studios) é um método para agente de código que divide o trabalho em blocos pequenos, verifica formalmente cada bloco, checa as costuras entre eles, e só escreve o relatório final quando há evidência arquivada de cada pedido. Ela planeja antes de codar, testa a única coisa que não pode quebrar, e põe um juiz olhando em rodadas.

Neste repositório ela foi adaptada por inteiro para rodar em **Hermes Agent** e **OpenCode**, com uma regra única de modelo: **toda tarefa roda no modelo da sessão que a executa**, judge e subagentes incluídos.

## Uso rápido

Nada para instalar. Precisa de Node 22 ou mais novo, e git.

```sh
./scripts/100x doctor       # o checkout está saudável?
./scripts/100x validate     # as skills estão íntegras?
```

Hermes, uma vez por máquina, para indexar as skills do projeto:

```sh
hermes skills trust         # na raiz do repositório
```

Depois, com um brief:

```
100x um scanner que lê a lista de coleção exportada do Arena e responde o que falta
```

O pipeline planeja, constrói, verifica, revisa em rodadas e termina com relatório em `.100x/REPORT.html`.

## Estrutura

```
AGENTS.md                 instruções para agentes
CHANGELOG.md              histórico de versões (SemVer + Keep a Changelog)
mtg-scanner-android/      aplicativo Android nativo (Kotlin, Compose, CameraX, Room)
.agents/skills/           as 13 skills (Hermes e OpenCode leem este caminho nativamente)
  100x/                   router, references/, assets/
  100x-*/                 os modos: mockup, overnight, judge, grind, solo, status, ...
skills -> .agents/skills  atalho
tools/100x/               CLI vendorizado (bin/, lib/, vendor/, skills -> ../../.agents/skills)
scripts/100x              wrapper do CLI
docs/                     notas de projeto, UI e compatibilidade
```

## A regra do modelo

`session.inheritModel` está ligado por padrão. Com ele, todo papel da suíte (builder, judge, fallback, quick, overnight) é um alvo vazio, e alvo vazio significa "o modelo desta sessão" para a ferramenta de subagente do harness. Nada de id de modelo em arquivo, nota ou relatório.

Consequência, dita em voz alta: o judge é o mesmo modelo do builder, em contexto novo. Todo run registra isso como **self-review** (`"model":"session"`), no relatório e na mensagem final. A skill não finge que houve segunda opinião. Se um dono quiser um segundo modelo de propósito, `./scripts/100x config role review --model <id> --provider <provider> --global` devolve um.

## Desenvolvimento das skills

```sh
./scripts/100x validate                              # frontmatter, links, orçamento de linhas, comandos
node tools/100x/scripts/stamp-skills.mjs             # carimba license/compatibility/metadata
node tools/100x/scripts/check-session-model.mjs      # prova a regra do modelo em projeto descartável
```

## Créditos

- 100x Engineer Skill: Dead Internet Studios, MIT.
- pstack: Lauren Tan, MIT, base de algumas ideias da 100x.
- Licenças completas em [`tools/100x/LICENSE`](tools/100x/LICENSE) e [`tools/100x/NOTICE.md`](tools/100x/NOTICE.md); resumo em [`THIRD-PARTY.md`](THIRD-PARTY.md).
