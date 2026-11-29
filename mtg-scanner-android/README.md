# mtg-scanner-android

App Android nativo (Kotlin) que transforma a câmera em um scanner contínuo de cartas de
Magic: The Gathering: aponte para a pilha, cada carta é reconhecida e contada sozinha,
sem toque e **sem internet**. A coleção vira CSV pronto para ManaBox e Moxfield.

## Como usar

1. Abra o app (tela de Scan já inicia com a câmera).
2. Aponte a carta para dentro do retângulo, com o rodapé (set • número) visível e legível.
3. A carta vibrou e apareceu no painel? Pronto, siga para a próxima.
4. Contou uma a mais? `UNDO -1`. Esqueceu de uma? `+/-` na tela Coleção.
5. Coleção → Exportar → ManaBox ou Moxfield → compartilhar.

O switch `FOIL` na tela de scan decide o acabamento das próximas cartas (OCR não
distingue foil com confiabilidade; a escolha é sua, e foil/nonfoil viram linhas separadas).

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
- Os formatos de importação do ManaBox/Moxfield seguem o padrão conhecido de decklist
  (`N Nome (SET) nº`, coluna Foil no CSV); a importação de verdade em cada serviço não
  foi testada nesta sessão — formato é um módulo único em `domain/export/ExportWriters.kt`.

## Arquitetura

Kotlin + Jetpack Compose + CameraX + ML Kit Text Recognition (bundled) + Room.
Camadas: `recognition/` (OCR) → `match/` (3 estágios: set+nº → nome+set → nome) →
`scan/` (cooldown por presença + frame budget) → `data/collection/` (Room) →
`domain/export/` (CSV). Detalhes e decisões em `.100x/project.md` (run 100x).
