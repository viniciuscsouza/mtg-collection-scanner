# mtg-scanner-android

App Android nativo (Kotlin) que transforma a câmera em um scanner contínuo de cartas de
Magic: The Gathering: aponte para a pilha, cada carta é reconhecida e contada sozinha,
sem toque e **sem internet**. A coleção vira CSV pronto para ManaBox e Moxfield.

## Como usar

1. Abra o app (tela de Scan já inicia com a câmera).
2. Aponte a carta para dentro da caixa perseguidora, com o rodapé (seta • número • copyright)
   visível e sem reflexo; segure ~1s.
3. Contou quando: a moldura engrossa + vibração dupla + o chip de aceite aparece + o contador
   subir. Viu o chip, a carta está na coleção — não precisa passar de novo.
4. Contou uma a mais? `UNDO -1`. Esqueceu de uma? `+/-` na tela Coleção. Apagar tudo pede
   confirmação.
5. Coleção → Exportar → escolha o formato e **SALVAR** (grava o .csv onde você escolher no
   aparelho) ou COMPARTILHAR.

O switch `FOIL` na tela de scan decide o acabamento das próximas cartas (OCR não
distingue foil com confiabilidade; a escolha é sua, e foil/nonfoil viram linhas separadas).

## Interface

- **Abertura**: tile do app centrado sobre branco + nome `MTG Collection Scanner` + linha de
  status só enquanto algo está pendente (ex.: `INSTALANDO CATALOGO xx MB`; ~0,6s de splash no
  mínimo). Ícone do launcher = mesmo tile, adaptive (foreground/background em
  `res/drawable-nodpi`, mipmaps legacy 48/72/96/144/192 px), tudo regenerado do original
  `docs/assets/icon-lab-phone/phone-icon-25-phone-fan-viewfinder.png` por
  `scripts/gen_launcher_icons.py`.
- **Scan**: visor 100% livre — a moldura fina (branca, como o ícone) persegue a área de texto
  lida. HUD em tinta índigo `#171233` nas faixas superior e inferior: no topo, só `COLEÇÃO`
  (direita) e status quando acionável — os antigos `OFFLINE`, `CATALOGO PRONTO`,
  `SCAN CONTÍNUO` e a legenda de enquadramento saíram; ao contar, um chip em pill tinta desliza
  abaixo do topo (✓ lavanda + nome branco + set/nº/latência muted) e se apaga sozinho em ~5s.
  Contador SESSÃO a 24sp embaixo-esquerdo; pills translúcidos embaixo-direito: switch foil,
  desfazer (apagado até a primeira carta), simular (só debug), pausar/retomar (o próprio glifo
  diz o estado). Barras do sistema por tela via `SystemBarStyle()` (splash claro, HUD escuro).
- **Coleção**: header e footer em tinta índigo (`‹ COLEÇÃO` + totais à direita;
  `EXPORTAR CSV` / `LIMPAR`), meio branco = dados: pílulas de quantidade (cor da marca quando
  foil), hairlines, editor `− 1 / + 1 / REMOVER` ao tocar a linha, estado vazio desenhado, e
  LIMPAR pede confirmação com os números reais.
- **Export**: bottom sheet do Material (claro): escolha MANABOX/MOXFIELD (radios com as colunas
  de cada um), segmento SALVAR/COMPARTILHAR, ação primária indigo com texto branco.
- **Tema**: "Indigo HUD" — cores e tipografia só em `ui/Theme.kt` (branco `#FFFFFF`, índigo
  `#1D3498` como único acento, 10,5:1 sobre branco; tinta `#171233` das barras com texto
  15,9:1, secundário 8,9:1, perigo 7,9:1; violeta secundária, lavanda só decorativa; monospace
  em readout 11/13sp, display 18sp, contador 24sp). Medição e rationale em
  `docs/ui-theme-indigo-hud.md`. `forceDarkAllowed=false` no tema da janela: o night mode do
  MIUI/Android 10 invertia as cores do app real (título fantasma no splash). Capturas:
  `.100x/shots/redesign-*.png` (+ `redesign-launcher-icon.png`, a gaveta do emulador).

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

## Limites honestos

- **Offline estrutural**: o APK não declara `INTERNET` (verificado com `aapt`); zero
  tráfego durante o scan (verificado nos sockets do uid). O catálogo é o bulk do
  Scryfall `all_cards` filtrado a en+pt, gerado por `tools/catalog/` e embarcado no APK.
  Para atualizar o catálogo, gere um novo APK (não há refresh no device no MVP).
- O fuzzy de nome usa nomes **inglês** (padrão Scryfall) e a fila de palavras quando o
  set é lido; cartas PT sem rodapé legível podem não ser reconhecidas pelo nome.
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
Camadas: `recognition/` (OCR) → `match/` (3 estágios: set+nº → nome+set → nome) →
`scan/` (cooldown por presença + frame budget) → `data/collection/` (Room) →
`domain/export/` (CSV). Detalhes e decisões em `.100x/project.md` (run 100x).
