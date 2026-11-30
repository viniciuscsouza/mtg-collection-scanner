# Changelog

Todas as mudanças notáveis neste projeto serão documentadas neste arquivo.

O formato é baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto adota [Versionamento Semântico](https://semver.org/lang/pt-BR/).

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
