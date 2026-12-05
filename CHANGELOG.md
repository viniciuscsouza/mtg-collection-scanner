# Changelog

Todas as mudanças notáveis neste projeto serão documentadas neste arquivo.

O formato é baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto adota [Versionamento Semântico](https://semver.org/lang/pt-BR/).

## [Não lançado]

### Adicionado
- `CatalogQueryPlanTest` e `ScanEnginePipelineTest` instrumentados: provam `idx_alias_card` no catálogo embarcado, consultas de prefixo sem `SCAN cards` e a contagem única/recontagem após ausência com foto real passando pelo `ScanEngine`, `ScanSession` e Room.
- Estado de erro de bootstrap com botão **Tentar novamente** no splash e `invalidate()` para descartar instalação parcial antes de recopiar o catálogo.
- Teste de header sem identidade (`garbageHeaderNeverInventsAMatch`) e testes JVM para frame legível sem match e mesmo nome com impressões diferentes.

### Corrigido
- Pipeline de scan não roda mais na main thread: conversão/rotação do frame na executor da câmera, OCR/matching em `Dispatchers.Default`, `frameInFlight` limita a um frame e `Mutex` serializa `onFrame`, `submitExternal`, `resetSession` e `undo`.
- Bitmaps do frame, do downscale e do crop de rodapé são reciclados em `finally`; o crop não recicla a imagem-fonte quando `createScaledBitmap` devolve o mesmo objeto.
- `ScanSession` confirma uma vez quando duas leituras do mesmo nome apontam impressões/estágios diferentes e usa a leitura mais precisa; frames legíveis sem identidade zeram a sequência de misses e impedem que a busca de foco rearme a contagem.
- Consultas fuzzy por prefixo usam range em `name_norm`/`alias_norm` (`SEARCH idx_name`) em vez de `LIKE` (`SCAN cards`); `idx_alias_card` elimina o scan dos 45 mil aliases em `setAliasPairs`.
- Bootstrap copia para `.tmp` e faz `Files.move(REPLACE_EXISTING)`, remove sidecars SQLite antigos, cria `idx_alias_card` uma vez antes de abrir read-only e usa o stamp `enpt-v3-20261205`.
- Falha de inicialização do CameraX é capturada e vira status na tela, em vez de derrubar o processo.
- Analyzer é removido ao abrir a Coleção e religado ao voltar para Scan; export, undo e limpeza têm tratamento de erro e o `undoStack` é sincronizado.
- Simulação debug passa as duas leituras de confirmação de forma atômica e cicla nomes distintos, sem depender da cadência da câmera.
- Regras de backup e tema passam no lint: `forceDarkAllowed` anotado para API 29 e removida a entrada inválida `file-path` de `backup_rules.xml`.

### Alterado
- `tools/catalog/build_catalog.py` passa a gerar `idx_alias_card`; o asset atual ainda o cria no bootstrap.

## [0.2.1] - 2026-11-30

### Adicionado
- Estágio de matching **NAME + collector number** entre **SET + NUMBER** e **NAME + SET**, para cartas pré-M15 e para rodapés em que o código do set não foi lido. O número lido deixa de ser descartado.
- Índice `card_aliases` no catálogo, com nomes impressos em outros idiomas (incluindo português) e faces individuais de cartas `//`, consultado por `byExactNormalizedName`, `byNameAndNumber` e nas buscas por prefixo.
- Testes instrumentados para sets iniciados por dígito, rodapé moderno com raridade, copyright `ALL RIGHTS RESERVED`, cartas em português, cartas de duas faces e resolução por NAME + NUMBER.

### Corrigido
- Títulos em português agora encontram a impressão correta: "Contramágica", "Anel Solar", "Floresta" e demais nomes localizados passam pelo índice de aliases.
- `is_promo` passou a ser preenchido. A ordem canônica do catálogo prioriza impressões nonfoil, não-promo, de sets regulares, mais recentes e em inglês, evitando que reprints sem rodapé legível caiam em PTC, SLD ou PLST.
- Normalização de collector number remove estrelas e cruzes (`213★`); o parser aceita `101/309U` sem espaço, sets iniciados por dois dígitos (`10E`, `40K`, `30A`) e rodapés modernos com raridade (`R 0147`), sem confundir power/toughness (`12/12`) nem números da caixa de regras.
- O token `ALL` de "All rights reserved" não casa mais com o set Alliances. A leitura do set ao lado do idioma aceita bullets lidos como `.`, `·`, `-`, `*` ou `:` e os códigos impressos `JP`, `SP`, `KR`, `CS`/`CT`.
- ScanEngine: a faixa do rodapé é calculada a partir das linhas lidas dentro da moldura, em vez de exigir `y > 0.86`; o crop dedicado usa o frame original em alta resolução e não a imagem já reduzida.
- Análise de câmera passou a solicitar 1280×960, preservando a resolução necessária para o collector number em fonte pequena.
- Confirmação em dois frames: leituras consecutivas do mesmo nome não contam duas vezes quando o estágio de maior precisão (SET + NUMBER ou NAME + SET) substitui um chute por nome. O rodapé pode focar antes de a coleção errada ser gravada.
- Busca fuzzy por nome: candidatos por prefixo das duas primeiras palavras e por primeira palavra com nomes distintos, sem o corte alfabético de `LIMIT 400`, com fallback para erro de OCR nas primeiras letras.

### Alterado
- Catálogo regenerado com 156.513 impressões e 45.225 aliases, com novo carimbo de instalação para forçar a atualização nos aparelhos.
- `byExactNormalizedName` e as consultas de candidatos agora usam `ORDER BY` explícito, sem depender da ordem física da tabela.

## [0.2.0] - 2026-11-29

### Adicionado
- Suíte tipográfica padrão Google/Android embutida offline em `app/src/main/res/font/`: **Noto Sans Display** (`Regular`, `Medium`, `SemiBold`, `Bold`) para títulos, nomes de cartas e contador de sessão, e **Roboto** (`Regular`, `Medium`, `Bold`) com números tabulares (`tnum`) para controles, corpo e metadados.
- Sistema unificado de ícones vetoriais `AppIcons` (`ui/Icons.kt`) desenhados em grade `24x24` com `StrokeCap.Round` e `StrokeJoin.Round`.
- Controle inline de quantidade (`[lixeira/−] qty× [+]`) diretamente nas linhas da tela de Coleção.
- Feedback visual flutuante ao desfazer (`"Removido: <carta>"`) e contador total da coleção em tempo real na pílula `"Coleção"` da tela de Scan.
- Documentação da análise crítica e decisões visuais em [`docs/ui-typography-icons-overhaul.md`](docs/ui-typography-icons-overhaul.md).

### Alterado
- Redesenho e alinhamento das telas `SplashScreen`, `ScanScreen`, `CollectionScreen` e `ExportSheet` com hierarquia em sentence case e escala tipográfica de 3 níveis (`18sp`, `15sp`, `13sp`) + contador display (`28sp`).
- Regeneração dos 13 bitmaps de ícone do launcher (`scripts/gen_launcher_icons.py`) enquadrando a arte na zona segura circular de `66dp` (`224x224 px` no canvas adaptativo `432x432 px` e `68%` no ícone redondo) e removendo artefatos da borda externa do squircle original.
- Reorganização da tela de Coleção: ação destrutiva `"Limpar"` movida para o cabeçalho (exibida apenas quando há cartas) e botão primário único `"Exportar coleção (N)"` no rodapé.
- Controle segmentado `"Salvar arquivo | Compartilhar"` no `ExportSheet` ajustado para ocupar 100% da largura com metades iguais e anéis de rádio reais nas opções `ManaBox` e `Moxfield`.

### Corrigido
- Correção do bug de insets (`.systemBarsPadding()`) que duplicava o espaçamento da barra de navegação no cabeçalho superior e da barra de status no rodapé; substituído por `.statusBarsPadding()` no topo e `.navigationBarsPadding()` no rodapé.
- Correção da falha silenciosa ao tentar diminuir a quantidade de uma carta com `1×` cópia na Coleção (agora remove a linha ao decrementar de `1` para `0`).
- Remoção do botão de simulação `*` (`SparkGlyph`) da barra visível de controles do usuário e ocultação das ações de exportar/limpar quando a coleção está vazia.
- Toast de carta aceita desacoplado do fundo da barra superior para não sobrepor a moldura do visor nem exibir telemetria interna de OCR em `ms`.

## [0.1.0] - 2026-11-29

### Adicionado
- MVP do aplicativo Android nativo (`mtg-scanner-android`) em Kotlin + Jetpack Compose + CameraX + ML Kit Text Recognition (bundled, 100% offline, sem permissão `INTERNET`).
- Catálogo Scryfall (`en` + `pt`, 156.512 impressões) pré-processado e embarcado em `assets/catalog.db.gz`.
- Motor de reconhecimento e matching em 3 estágios (`SET+Nº` no rodapé com crop dedicado -> `nome + set` -> `fuzzy name`), com confirmação em 2 leituras consecutivas e controle de presença (`ScanSession` e `CooldownGate`).
- Persistência local em SQLite/Room (`CollectionDatabase`) separando acabamentos `nonfoil` e `foil`.
- Exportação CSV nos schemas de importação do **ManaBox** e **Moxfield**, com gravação local via Storage Access Framework (SAF) e compartilhamento nativo via `FileProvider`.
- Tema visual "Indigo HUD" (`docs/ui-theme-indigo-hud.md`) e suíte de skills `100x` adaptada para o repositório.
