# mtg-scanner-android

Android nativo (Kotlin) para escanear cartas de Magic: The Gathering em modo contínuo, 100% offline, gerando uma lista de coleção exportável em CSV (ManaBox/Moxfield).

> Status: em desenvolvimento pelo pipeline `100x`. Este README é um placeholder do estágio core; a versão final terá prints e os números medidos.

## Comandos

```sh
./gradlew :app:assembleDebug            # APK debug
./gradlew :app:connectedDebugAndroidTest # testes no device
```

## Catálogo offline

`tools/catalog/build_catalog.py` gera o SQLite do bulk do Scryfall (`all_cards` JSONL).
`tools/catalog/fetch_test_photos.py` baixa fotos reais para os testes.

O catálogo embarca no APK como `app/src/main/assets/catalog.db.gz` (en+pt, ~16 MB).

## Decisão de plataforma

Android nativo por latência de câmera/OCR/bateria, conforme o brief do dono.
