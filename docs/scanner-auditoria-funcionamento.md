---
type: Audit
title: Auditoria de funcionamento do scanner
description: Revisão completa do app Android em 2026-12-05, com causas corrigidas no pipeline de scan, no catálogo e no bootstrap, e provas executadas em emulador.
tags: [android, scanner, ocr, sqlite, performance, audit]
status: stable
generated: { by: "process:scanner-audit", at: "2026-12-05T22:05:16Z" }
---

# Auditoria de funcionamento do scanner (2026-12-05)

Objetivo: revisar o app Android inteiro, encontrar por que o scanner podia falhar ou
travar e corrigir a causa, provando o comportamento na superfície real (testes
instrumentados, imagens reais, SQLite real e smoke no emulador). Não foi uma revisão
só de compilação.

## 1. Causas encontradas

1. **Pipeline na main thread e frames sobrepostos.** O frame era convertido, recortado
   e passava por matching SQLite na main thread. `STRATEGY_KEEP_ONLY_LATEST` limitava a
   fila da câmera, mas não impedia dois `onFrame` em voo; o segundo podia contar a mesma
   carta ou disputar o `ScanSession`.
2. **Consultas que varriam o catálogo inteiro.** O fuzzy usava `LIKE 'nome%'`, que faz
   `SCAN cards` mesmo com índice. O join de aliases não tinha índice em
   `card_aliases(card_id)`, então cada `setAliasPairs` lia as 45 mil linhas de alias.
3. **Bootstrap sem recuperação.** A cópia do catálogo não era atômica, uma falha deixava
   o splash morto sem retry, e instalações antigas não recebiam o índice novo.
4. **Regras de presença e confirmação incompletas.** Um frame legível sem identidade não
   quebrava a sequência de misses, então caçar foco podia rearmar a contagem. Duas
   leituras do mesmo nome com impressões diferentes no mesmo estágio não confirmavam.
5. **Falha de câmera derrubava o app.** A exceção de inicialização do CameraX não era
   capturada; em emulador sem câmera o processo morria em vez de mostrar erro.
6. **Trabalho desnecessário fora da tela de scan.** O analyzer continuava consumindo
   CPU/OCR enquanto a Coleção estava aberta.

## 2. Correções aplicadas

- `MainActivity`: instalação/abertura do catálogo e `count()` em `Dispatchers.IO`;
  reconhecimento criado em `Dispatchers.Default`; pipeline em `scanScope`
  (`Dispatchers.Default`); `frameInFlight` garante um frame por vez; bitmap bruto é
  reciclado após o rotate e o bitmap do frame é reciclado no `finally`.
- `MainActivity`: bootstrap com erro visível, botão de retry, invalidação de instalação
  parcial, `CancellationException` preservada e fechamento do catálogo no `onDestroy`.
- `MainActivity`: analyzer removido ao sair de Scan e religado ao voltar; `undoStack`
  sincronizado; undo e limpeza serializados; export em IO com toast de falha; falha de
  câmera vira estado de UI, não crash.
- `ScanEngine`: `Mutex` serializa `onFrame`, `submitExternal`, `resetSession` e
  `uncountLast`, inclusive durante a escrita no Room; `lastCardBox`/`lastFrameAspect`
  são voláteis; `footerCrop` não recicla a fonte quando o recorte é a própria imagem.
- `ScanSession`: mesma carta com impressão/estágio diferente confirma uma vez, com a
  leitura mais precisa; `noteReadable()` quebra a sequência de misses quando há texto
  mas nenhuma identidade; `acceptedCount` e `lastIdentity` voláteis.
- `CatalogStore`: prefixos por range half-open em `name_norm`/`alias_norm` no lugar de
  `LIKE`; `close()`; consultas documentadas como indexadas.
- `CatalogBootstrap`: cópia para `.tmp` + `Files.move(REPLACE_EXISTING)`, remoção de
  sidecars SQLite antigos, criação única de `idx_alias_card` antes de abrir read-only,
  `STAMP_VALUE = "enpt-v3-20261205"` e `invalidate()` para retry.
- `tools/catalog/build_catalog.py`: passa a criar `idx_alias_card` também no próximo
  asset gerado.
- `Splash`/`ScanScreen`: erro de bootstrap com retry e ciclo de visibilidade do scan.

## 3. Provas executadas

### Testes automatizados

```text
./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest
BUILD SUCCESSFUL
JVM: 17/17 (CardBoxTest 3, CoreRulesTest 11, TextNormContractTest 3)
Instrumentados: 17/17 em Pixel-4 AVD, Android 10/API 29, x86
```

Os instrumentados incluem `CatalogQueryPlanTest` (índice e plano de consulta no catálogo
embarcado) e `ScanEnginePipelineTest` (ScanEngine + ScanSession + Room com foto real:
contagem única, recontagem após ausência e dois frames concorrentes sem duplicar).

### OCR e matching com imagens reais

`CorePipelineTest` com 20 imagens Scryfall, catálogo de 156.513 impressões:

| Medida | Resultado |
|---|---|
| Nome correto | 20/20 |
| Impressão exata | 15/20 |
| Resolvido por SET + NÚMERO | 14/20 |
| Latência end-to-end | p50 908,0–966,6 ms; p95 1.342,6–1.429,6 ms (3 execuções) |
| Query exata no catálogo | p50/p95 0 ms |

As cinco impressões não exatas continuaram com o **nome correto**: três cartas antigas
sem collector number no rodapé (4ed_208, 5ed_77, m11_149) e dois rodapés modernos com
set/número ilegíveis (avr_209 e dmr_281, este lido como `28L`). Não mexi nos thresholds
de fuzzy por causa disso.

### SQLite real (catálogo extraído, 156.513 linhas)

| Consulta | Antes | Depois |
|---|---|---|
| Prefixo de nome (`LIKE`) | 24,1 ms, `SCAN cards` + B-tree temporária | 0,25 ms, `SEARCH idx_name` |
| Aliases por carta (`setAliasPairs`) | 9,1 ms, scan de 45 mil aliases | 0,4 ms com `idx_alias_card` |

### Smoke E2E no emulador

Com a câmera virtual do emulador entregando frames (OCR ativo) e o modo de simulação
debug acionado pelo contador:

- três cartas contadas: contador `003` e Coleção `3 únicas · 3 cópias`;
- undo: contador `002`, Coleção `2 únicas · 2 cópias`, linha removida;
- export Moxfield: `rows=2 bytes=164`, arquivo com cabeçalho + duas linhas;
- analyzer pausado: **0** linhas de OCR em 3 s com a Coleção aberta; **6** em 3 s ao
  voltar para Scan;
- instalação limpa: `BOOT catalog installed ... rows=156513` em 971–1.597 ms; abertura
  normal em 978–1.110 ms; upgrade com cópia + índice em 958 ms;
- upgrade: banco antigo sem `idx_alias_card` com stamp antigo foi reinstalado, o índice
  passou a existir e o stamp virou `enpt-v3-20261205`;
- APK: permissions `CAMERA` e `VIBRATE`, **sem `INTERNET`**.

## 4. Limites honestos

- **Câmera física não foi provada**: não havia dispositivo físico conectado. O emulador
  provou frames, OCR e o pipeline, e o teste instrumentado provou imagens reais na
  fronteira do frame, mas não uma carta física sob glare/ângulo/movimento.
- **Cartas antigas sem collector number** não têm informação suficiente no rodapé para
  distinguir impressão; o nome é resolvido, a impressão exata não. Isso é limite do OCR
  de rodapé, não dos thresholds.
- As 20 fotos são imagens limpas do Scryfall; a taxa em câmera real ainda precisa de uma
  rodada com aparelho físico e uma pilha de cartas.
- p50/p95 acima são de três execuções no emulador x86, não de um aparelho físico.

## 5. Decisões registradas

- Manter thresholds de fuzzy; só mudar com uma medição maior de fotos reais.
- Criar `idx_alias_card` na instalação e no gerador do catálogo; o asset atual ainda não
  carrega o índice, então o bootstrap o cria antes de abrir read-only.
- Subir o stamp para v3 para migrar instalações existentes sem perder a coleção (Room é
  separado do catálogo).
- Manter a simulação apenas em build debug e entregar as duas leituras de confirmação
  atomicamente, para o demo não depender da cadência da câmera.
