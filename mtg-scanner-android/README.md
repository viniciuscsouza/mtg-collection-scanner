# mtg-scanner-android

App Android nativo (Kotlin) que transforma a câmera em um scanner contínuo de cartas de
Magic: The Gathering: aponte para a pilha, cada carta é reconhecida e contada sozinha,
sem toque e **sem internet**. A coleção vira CSV pronto para ManaBox e Moxfield.

## Como usar

1. Abra o app (tela de Scan já inicia com a câmera).
2. Aponte a carta para dentro da caixa perseguidora, com o rodapé (seta • número • copyright)
   visível e sem reflexo; segure ~1s.
3. Contou quando: a caixa piscar verde + vibração dupla + o contador subir. Viu os três,
   a carta está na coleção — não precisa passar de novo.
4. Contou uma a mais? `UNDO -1`. Esqueceu de uma? `+/-` na tela Coleção. Apagar tudo pede
   confirmação.
5. Coleção → Exportar → escolha o formato e **SALVAR** (grava o .csv onde você escolher no
   aparelho) ou COMPARTILHAR.

O switch `FOIL` na tela de scan decide o acabamento das próximas cartas (OCR não
distingue foil com confiabilidade; a escolha é sua, e foil/nonfoil viram linhas separadas).

## Interface (redesign v2)

- **Scan**: visor 100% livre — sem painéis sobre a área da carta. A moldura fina persegue a
  área de texto lida; ao contar, um chip fino desliza abaixo do topo (✓ verde + nome âmbar +
  set/nº/latência) e se apaga sozinho em ~5s. Contador SESSÃO embaixo-esquerdo; pills por ícone
  embaixo-direito: foil, desfazer (cinza até a primeira carta), simular (só debug), pausar.
  Uma legenda fina orienta o enquadramento só até a primeira carta da sessão.
- **Coleção**: barra `‹ COLEÇÃO · totais à direita`, pílulas de quantidade (âmbar quando
  foil), hairlines, editor `− 1 / + 1 / REMOVER` ao tocar a linha, estado vazio desenhado,
  e LIMPAR agora pede confirmação com os números reais.
- **Export**: bottom sheet do Material: escolha MANABOX/MOXFIELD (radios com as colunas de
  cada um), segmento SALVAR/COMPARTILHAR, ação primária âmbar.
- **Tema**: cores e tipografia centralizadas em `ui/Theme.kt` (Instrument panel: fundo
  `#0A101C`, âmbar `#D4A72C` só no que importa, verde `#4ADE80` só em estado bom; monospace
  em três escalas 11/13/40sp). Capturas: `.100x/shots/redesign-*.png`.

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
