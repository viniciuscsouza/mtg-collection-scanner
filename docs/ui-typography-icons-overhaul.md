---
type: Decision
title: Analise critica e reforma de UI, tipografia e icones
description: Reforma de tipografia, icones vetoriais, insets e feedback das telas do mtg-scanner-android.
tags: [ui, typography, icons, android, overhaul]
status: stable
generated: { by: "human:viniciuscsouza", at: "2026-11-29T20:51:00Z" }
---

# Análise crítica e reforma de UI, tipografia e ícones (2026-11-29)

Este documento registra a análise crítica das telas existentes do `mtg-scanner-android` e as decisões aplicadas na reforma de tipografia, ícones, alinhamento e feedback.

## 1. Análise crítica por área

### Tipografia
- **Problema encontrado**: `ui/Theme.kt` usava `FontFamily.Monospace` (`DroidSansMono`) em 100% do aplicativo, com tracking positivo excessivo (`0.06em` a `0.12em`), textos em caixa alta (`ALL CAPS`) e micro-rótulos de `11sp` (`bodySmall`). Nomes de cartas, descrições de exportação e botões perdiam legibilidade e naturalidade em telas mobile.
- **Decisão**: Adotar o par padrão Google/Android embutido offline em `app/src/main/res/font/`:
  - **Noto Sans Display** (`Regular`, `Medium`, `SemiBold`, `Bold`) para títulos, nomes de cartas e contador de sessão.
  - **Roboto** (`Regular`, `Medium`, `Bold`) com `fontFeatureSettings = "tnum"` (números tabulares) para corpo, botões, metadados e contagens.
  - Escala disciplinada com mínimo de `13sp` para metadados, `15sp` para corpo e ações, `18sp` para títulos/cartas e `28sp` para o contador da sessão, em sentence case.
- **Alternativa descartada**: Manter fontes de sistema via `FontFamily.SansSerif` sem embarcar os arquivos `.ttf` em `res/font/`, pois ROMs de fabricantes diferentes substituem a fonte padrão e mudam pesos e métricas entre aparelhos.

### Ícones do launcher e logo do app
- **Problema encontrado**: `scripts/gen_launcher_icons.py` aplicava o tile inteiro de ponta a ponta no `ic_launcher_foreground.png` (`432x432 px`) e `ic_launcher_round.png`. Como a máscara circular adaptativa do Android exibe apenas a zona segura central de `66dp` (`264x264 px`), os quatro cantos do visor branco ficavam cortados na gaveta de aplicativos. Além disso, o recorte de apenas `1.2%` deixava resíduos da borda externa do squircle original.
- **Decisão**: Aplicar máscara de squircle limpa (`inset = 3.2%` com suavização de borda), compor sobre o gradiente bilinear de 4 cantos, posicionar a arte do `ic_launcher_foreground.png` dentro da zona segura (`248x248 px` centralizado em `432x432 px`), reduzir a arte em `ic_launcher_round.png` para `74%` antes da máscara circular e regenerar os 13 arquivos PNG.

### Ícones internos
- **Problema encontrado**: `ScanScreen.kt` usava desenhos improvisados (`UndoGlyph` parecia um "C" deformado com triângulo torto; `SparkGlyph` expunha um botão `*` de simulação no rodapé); `CollectionScreen.kt` usava o caractere de texto `"‹"` como botão voltar; `ExportSheet.kt` usava círculos cinzas preenchidos no lugar de anéis de rádio e não tinha ícones de ação.
- **Decisão**: Criar `ui/Icons.kt` (`AppIcons`) com ícones vetoriais desenhados em grade `24x24` com `StrokeCap.Round` e `StrokeJoin.Round` (`ArrowBack`, `CollectionCards`, `Undo`, `Pause`, `Play`, `FoilSparkle`, `Check`, `Plus`, `Minus`, `Trash`, `Download`, `Share`, `Viewfinder`).

### Telas, botões e feedback
- **Bug de insets em `ScanScreen` e `CollectionScreen`**: Ambos os cabeçalhos superiores e rodapés inferiores aplicavam `.systemBarsPadding()`, somando padding da barra de navegação no topo e da barra de status no rodapé. Substituído por `.statusBarsPadding()` no topo e `.navigationBarsPadding()` no rodapé.
- **`ScanScreen`**:
  - Removido o botão de simulação `*` da barra visível de controles (mantido apenas como toque no bloco `"Sessão"` quando `BuildConfig.SIMULATION == true` para os scripts de teste).
  - Alinhamento uniforme dos controles inferiores em altura única (`46.dp`): contador `"Sessão"` à esquerda e pílulas `Foil`, `Desfazer` e `Pausar/Retomar` à direita.
  - Barra superior fixa com pílula de status acionável à esquerda (toque re-solicita câmera quando negada) e pílula `"Coleção"` com contador total à direita.
  - Feedback flutuante abaixo da barra superior sem deformar o fundo da barra nem exibir telemetria interna de OCR (`ms`), com estado próprio para confirmação (`+1` e flash verde na moldura) e para desfazer (`Removido: <carta>`).
- **`CollectionScreen`**:
  - Corrigido o botão `− 1` que falhava silenciosamente quando a quantidade era `1`: agora o controle inline em cada linha (`[− / lixeira] qty× [+]`) remove a linha ao decrementar de `1` para `0`.
  - Removida a barra inferior quando a coleção está vazia (antes exibia `EXPORTAR CSV` e `LIMPAR` para `0` cartas) e movido `"Limpar"` para uma ação discreta no cabeçalho apenas quando há itens.
  - Quando há itens, o rodapé exibe uma única ação primária clara (`Exportar coleção (N)`).
- **`ExportSheet`**:
  - Corrigido o controle segmentado `Salvar arquivo | Compartilhar` para ocupar `100%` da largura com metades iguais (`weight(1f)`), recorte correto e ícones vetoriais, além de anéis de rádio reais nas opções `ManaBox` e `Moxfield`.
