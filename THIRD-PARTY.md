# Terceiros

Este repositório é MIT (veja `LICENSE`). Ele distribui e adapta trabalho de terceiros, também MIT. Os textos de licença originais ficam junto do código que eles cobrem.

## 100x Engineer Skill

- Origem: https://github.com/DeadInternetStudios/100x-engineer-skill
- Versão de origem: 0.1.3
- Licença: MIT, Copyright (c) 2026 Dead Internet Studios, em `tools/100x/LICENSE`
- O que está aqui: as 13 skills em `.agents/skills/` e o CLI em `tools/100x/` (`bin/`, `lib/`, `vendor/unslop-text`)
- O que mudou: as skills ganharam três referências novas (`harness-models.md`, `harness-hermes.md`, `harness-opencode.md`), o texto que falava de escolher modelos virou a regra do modelo da sessão, e o CLI ganhou uma opção de configuração e quatro pontos de código, listados em `tools/100x/PATCHES.md`. Nomes e descrições das skills não mudaram.

## pstack

- Origem: https://github.com/cursor/plugins/tree/main/pstack
- Commit fixado: `bf0c7cd80abdbf7fe47b634978a7d1b4071f71a7` (0.15.42)
- Licença: MIT, Copyright (c) 2026 Lauren Tan
- O que está aqui: indiretamente, pela 100x. As ideias e trechos que a 100x adaptou da pstack estão listados em `tools/100x/NOTICE.md`, com o texto da licença.

## unslop-text

- Distribuído dentro da 100x em `tools/100x/vendor/unslop-text`, com a versão e o hash fixados em `tools/100x/companions.json`.
- Rodado como `./scripts/100x text ...`, nunca como script solto.
