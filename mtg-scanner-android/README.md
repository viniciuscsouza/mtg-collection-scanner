# mtg-scanner-android

App Android nativo (Kotlin) que transforma a câmera em um scanner contínuo de cartas de
Magic: The Gathering: aponte para a pilha, cada carta é reconhecida e contada sozinha,
sem toque e **sem internet**. A coleção vira CSV pronto para ManaBox e Moxfield.

## Como usar

1. Abra o app (a tela de Scan já inicia com a câmera).
2. Aponte a carta para dentro da moldura perseguidora, com o rodapé (set • número • copyright)
   visível e sem reflexo; segure ~1s.
3. Contou quando: a moldura pisca em verde + vibração dupla + o toast flutuante de aceite aparece
   (`+1`) + o contador `Sessão` sobe.
4. Contou uma a mais? Toque no botão **Desfazer** no rodapé (exibe `"Removido: <carta>"`). Na tela
   **Coleção**, use o controle inline `[-/lixeira] qty× [+]` ou toque na linha para remover. Apagar
   toda a coleção pelo botão **Limpar** do cabeçalho pede confirmação.
5. Coleção → **Exportar coleção** → escolha o formato (`ManaBox` ou `Moxfield`) e **Salvar arquivo**
   (grava o `.csv` onde você escolher no aparelho) ou **Compartilhar**.

O botão **Foil** na tela de Scan alterna o acabamento das próximas cartas (OCR não distingue foil
com confiabilidade; foil e normal viram linhas separadas).

## Interface (`v0.2.1`)

- **Abertura**: logo do app (`app_logo.png`) centrado sobre fundo branco, nome `MTG Collection
  Scanner`, subtítulo `"Scanner offline de coleção"` e pílula de progresso apenas enquanto o
  catálogo extrai (~0,6s no mínimo). Ícone do launcher regenerado por `scripts/gen_launcher_icons.py`
  enquadrado na zona segura circular de `66dp` (`224×224 px` em `ic_launcher_foreground.png` e
  `68%` em `ic_launcher_round.png`).
- **Scan**: visor livre com moldura branca (pisca em verde no aceite); barra superior compacta
  (`statusBarsPadding`) com pílula de status acionável à esquerda e pílula **Coleção** com
  contador total à direita; toasts flutuantes de aceite (`+1`) e desfazer sem deformar o fundo da
  barra; barra inferior alinhada em altura única (`46.dp`, `navigationBarsPadding`) com contador
  `Sessão` à esquerda e controles `Foil`, `Desfazer` e `Pausar/Retomar` à direita.
- **Coleção**: cabeçalho em tinta índigo com botão voltar vetorial, totais e botão contextual
  **Limpar** (visível apenas com itens); lista branca com controles inline de quantidade
  (`[-/lixeira] qty× [+]`), badge `Foil` e expansão por toque para remoção direta; estado vazio
  centralizado com botão `"Voltar ao scanner"` e rodapé com ação única **Exportar coleção (N)**
  (oculto quando vazio).
- **Export**: bottom sheet Material claro com cartões de seleção `ManaBox` e `Moxfield` (anéis de
  rádio), controle segmentado em largura total **Salvar arquivo | Compartilhar** com ícones e ação
  primária contextual.
- **Tipografia, ícones e tema**: tema "Indigo HUD" em `ui/Theme.kt` combinado com fontes Google/Android
  embutidas offline em `res/font/` (**Noto Sans Display** para títulos/cartas/contador e **Roboto**
  com `tnum` para corpo, botões e metadados em 3 degraus `18sp`/`15sp`/`13sp`) e ícones vetoriais
  unificados em `ui/Icons.kt` (`AppIcons`). Análise crítica e decisões em
  [`../docs/ui-typography-icons-overhaul.md`](../docs/ui-typography-icons-overhaul.md) e
  [`../docs/ui-theme-indigo-hud.md`](../docs/ui-theme-indigo-hud.md). Capturas em `.100x/shots/overhaul-*.png`.

## Comandos

```sh
./gradlew :app:assembleDebug              # APK debug (app/build/outputs/apk/debug/)
./gradlew :app:testDebugUnitTest          # testes JVM (cooldown, export, normalização)
./scripts/push-core-test-data.sh <serial> # dados do probe no device (catálogo + fotos)
./gradlew :app:connectedDebugAndroidTest  # suites instrumentadas (device/emulador)
```

## O que foi medido (device físico Redmi 8, Android 10, arm64)

- 27 fotos reais de cartas do banco Scryfall, injetadas na fronteira de frame
  (`CorePipelineTest`): **22/27 identidade correta** (13 printing exato); 17/27
  resolvidas por **set + collector number** no rodapé, 6 pelo fuzzy de nome.
- Latência end-to-end por frame: **p50 447 ms, p95 761 ms** (emulador x86_64: 728/903 ms).
- Query de match no catálogo (`set+number` indexado, 156.512 linhas): **p50/p95 = 0 ms**.
- Catálogo instalado na primeira abertura em **~2 s** (já vem comprimido no APK).
- Carta física PT (C18, Eidolon da Florescência) reconhecida na câmera real via
  `SET+Nº` com crop dedicado do rodapé.

## O que foi medido na revisão de 2026-12-05

- Pixel-4 AVD, Android 10/API 29, x86, 20 imagens Scryfall (`CorePipelineTest`):
  **20/20 nomes corretos**, **15/20 impressões exatas**, 14/20 por `SET+NÚMERO`;
  latência **p50 908–967 ms, p95 1.343–1.430 ms** em três execuções.
- **34 testes verdes**: 17 JVM + 17 instrumentados, incluindo catálogo embarcado
  (`CatalogQueryPlanTest`) e pipeline ScanEngine + Room (`ScanEnginePipelineTest`).
- Smoke no emulador: 3 cartas contadas, undo para 2, export Moxfield com 2 linhas;
  analyzer com 0 OCR em 3 s na Coleção e 6 em 3 s ao voltar ao Scan.
- Instalação limpa do catálogo em 971–1.597 ms; upgrade de banco antigo sem
  `idx_alias_card` reinstallou e criou o índice. APK só com `CAMERA`/`VIBRATE`,
  sem `INTERNET`. Detalhes em
  [`docs/scanner-auditoria-funcionamento.md`](../docs/scanner-auditoria-funcionamento.md).

## Limites honestos

- **Offline estrutural**: o APK não declara `INTERNET` (verificado com `aapt`); zero
  tráfego durante o scan (verificado nos sockets do uid). O catálogo é o bulk do
  Scryfall `all_cards` filtrado a en+pt, gerado por `tools/catalog/` e embarcado no APK.
  Para atualizar o catálogo, gere um novo APK (não há refresh no device no MVP).
- O catálogo cobre inglês e português. Nomes impressos em PT e faces de cartas `//` entram
  pelo índice de aliases, então o título lido no topo encontra a impressão mesmo sem o rodapé;
  cartas em outros idiomas ainda podem não ser reconhecidas pelo nome.
- Cartas muito antigas ( Pré-8ª ed. , sem collector number no rodapé) têm taxa de
  acerto menor; a contagem sempre pode ser corrigida na Coleção.
- Foils/promos são contados na impressão base (set+number); `finish` é decidido pelo
  switch FOIL, não pelo OCR.
- Reconhecimento em câmera real foi validado com uma carta em bancada (luz boa,
  foco estável); pilhas rápidas e má luz ainda pedem sua validação completa.
- Exporta coleção em CSV no schema **documentado** de importação (lido na rodada de revisão):
  ManaBox (`Name,Quantity,Set code,Collector number,Foil,Language` com Foil `normal|foil|etched`)
  e Moxfield (`"Count","Name","Edition","Condition","Language","Foil","Collector Number"`,
  Condition vazio porque o MVP não rastreia condição). SALVAR usa o seletor do sistema (SAF) —
  nenhum arquivo sai do aparelho e nenhuma permissão de rede existe.

## Arquitetura

Kotlin + Jetpack Compose + CameraX + ML Kit Text Recognition (bundled) + Room.
Camadas: `recognition/` (OCR) → `match/` (4 estágios: set+nº → nome+nº → nome+set → nome) →
`scan/` (cooldown por presença + frame budget) → `data/collection/` (Room) →
`domain/export/` (CSV). Detalhes e decisões em `.100x/project.md` (run 100x).
