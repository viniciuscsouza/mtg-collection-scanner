# mtg-collection-scanner

Scanner e gerenciador de coleção de Magic: The Gathering. **Fase atual: preparação do terreno.** O repositório ainda não tem código de produto; ele traz o método de trabalho (a skill `100x`, adaptada para Hermes e OpenCode) e as instruções para agentes em [`AGENTS.md`](AGENTS.md).

- **Instruções para agentes de IA**: [`AGENTS.md`](AGENTS.md). É a fonte de verdade de como se trabalha aqui.
- **Skills**: [`.agents/skills/`](.agents/skills/) contém as 13 skills da suíte `100x`. Comece por [`100x`](.agents/skills/100x/SKILL.md).
- **CLI**: [`tools/100x/`](tools/100x/), vendorizado e com patches documentados em [`tools/100x/PATCHES.md`](tools/100x/PATCHES.md).
- **Compatibilidade com Hermes e OpenCode**: [`docs/compatibilidade.md`](docs/compatibilidade.md).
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
.agents/skills/           as 13 skills (Hermes e OpenCode leem este caminho nativamente)
  100x/                   router, references/, assets/
  100x-*/                 os modos: mockup, overnight, judge, grind, solo, status, ...
skills -> .agents/skills  atalho
tools/100x/               CLI vendorizado (bin/, lib/, vendor/, skills -> ../../.agents/skills)
scripts/100x              wrapper do CLI
docs/                     notas de projeto e de compatibilidade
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
