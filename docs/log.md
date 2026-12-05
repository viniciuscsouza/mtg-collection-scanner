# Update Log

## 2026-12-05
- **Auditoria do scanner**: novo conceito `scanner-auditoria-funcionamento.md` com causas, correções e provas da revisão completa; 17 testes JVM + 17 instrumentados verdes, 20 fotos reais (nome 20/20, impressão 15/20), smoke E2E, upgrade do catálogo e APK sem `INTERNET`.
- **Correções de funcionamento**: pipeline de scan fora da main com um frame por vez, bitmaps reciclados, `ScanSession` corrigido para impressões diferentes e frames legíveis sem identidade, consultas por range e `idx_alias_card`, bootstrap atômico com retry e stamp v3, analyzer pausado fora da tela de scan.
- **Atualizacao do metodo**: skill `100x` removida; `hardmode` vira skill obrigatoria em qualquer trabalho e `okf-open-knowledge-format` define o formato do knowledge base.
- **Conversao para OKF v0.3**: `docs/` vira bundle OKF; criado `index.md` com frontmatter do bundle; tres conceitos existentes ganham frontmatter minimo (`type`, `title`, `description`, `tags`, `status`, `generated`); `compatibilidade.md` marcado `deprecated` em favor de `AGENTS.md`; conteudo das notas preservado.
- **Remocao do legado 100x**: `README.md` e `THIRD-PARTY.md` atualizados para o metodo atual; `tools/100x/` e `scripts/100x` a remover (delecao negada nesta sessao).

## 2026-11-29
- **Reforma de UI**: adicionados `ui-theme-indigo-hud.md` e `ui-typography-icons-overhaul.md`.
- **Compatibilidade**: adicionado `compatibilidade.md` com a adaptacao dos harnesses e a regra do modelo da sessao.
