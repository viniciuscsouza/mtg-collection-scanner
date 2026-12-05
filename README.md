# mtg-collection-scanner

Scanner e gerenciador offline de coleção de Magic: The Gathering para Android (`v0.2.1`).

- **Aplicativo Android**: [`mtg-scanner-android/`](mtg-scanner-android/) — app nativo em Kotlin + Jetpack Compose + CameraX + ML Kit + Room, 100% offline, com exportação CSV para ManaBox e Moxfield.
- **Histórico de versões**: [`CHANGELOG.md`](CHANGELOG.md).
- **Instruções para agentes de IA**: [`AGENTS.md`](AGENTS.md). É a fonte de verdade de como se trabalha aqui.
- **Skills**: [`.agents/skills/`](.agents/skills/). Comece por [`hardmode`](.agents/skills/hardmode/SKILL.md).
- **Knowledge base**: [`docs/`](docs/), bundle [Open Knowledge Format (OKF) v0.3](https://github.com/open-knowledge-format/open-knowledge-format) ([tema Indigo HUD](docs/ui-theme-indigo-hud.md), [reforma de tipografia e ícones](docs/ui-typography-icons-overhaul.md)).
- **Licença**: MIT. Terceiros e créditos em [`THIRD-PARTY.md`](THIRD-PARTY.md).

## O método: skill `hardmode`

A skill `hardmode` (`.agents/skills/hardmode/SKILL.md`) é o método de engenharia deste repositório, em qualquer trabalho, sem exceção. Ela estrutura tarefas com playbooks, checklist obrigatório e princípios sob demanda, e prova o comportamento na superfície real. É agnóstica de harness: Hermes, OpenCode, Claude Code, Codex e Cursor leem a mesma árvore.

O formato do knowledge base é o OKF: `docs/` é um bundle de arquivos markdown com frontmatter YAML, validável por `.agents/skills/okf-open-knowledge-format/scripts/validate.sh docs/`.

## Uso rápido

Nada para instalar. Precisa de git.

Hermes, uma vez por máquina, para indexar as skills do projeto:

```sh
hermes skills trust         # na raiz do repositório
```

Validar as skills e o knowledge base:

```sh
.agents/skills/hardmode/scripts/validate-hardmode.sh                # skill hardmode
.agents/skills/okf-open-knowledge-format/scripts/validate.sh docs/  # bundle OKF
```

## Estrutura

```
AGENTS.md                 instruções para agentes
CHANGELOG.md              histórico de versões (SemVer + Keep a Changelog)
mtg-scanner-android/      aplicativo Android nativo (Kotlin, Compose, CameraX, Room)
.agents/skills/           catálogo de skills (Hermes e OpenCode leem este caminho nativamente)
  hardmode/               método de engenharia obrigatório
  okf-open-knowledge-format/  formato do knowledge base
  byom-image/ deep-research/ gemini-frontend-design/
  skill-creator/ theme-factory/
skills -> .agents/skills  atalho
docs/                     knowledge base (bundle OKF v0.3)
```

## A regra do modelo

Toda tarefa roda no modelo da sessão que a executa, inclusive subagentes e briefs autônomos. Nenhum arquivo, nota, log ou prompt do repositório nomeia modelo, versão de modelo ou provedor. A revisão de código é self-review em contexto novo, na mesma sessão. Nada de id de modelo em arquivo, nota ou relatório.

## Créditos

- Skills e licenças em [`THIRD-PARTY.md`](THIRD-PARTY.md).
