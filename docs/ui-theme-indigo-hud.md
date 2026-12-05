---
type: Decision
title: Tema "Indigo HUD" e refinamento da interface
description: Revisao da UI do app Android: header e rodape escuros, tokens Indigo HUD, launcher gerado do tile.
tags: [ui, theme, android, launcher, indigo-hud]
status: stable
generated: { by: "human:viniciuscsouza", at: "2026-11-29T20:34:00Z" }
---

# Tema "Indigo HUD" e refinamento da interface (2026-11-29)

Pedido do dono: revisar a UI do app Android, escurecer header e rodapé, remover
componentes que só poluem (OFFLINE, CATÁLOGO PRONTO, SCAN CONTÍNUO, a legenda
"RODAPÉ DA CARTA NA MOLDURA"), ajustar espaçamento, reduzir o contador e gerar
todos os bitmaps de launcher a partir do tile escolhido.

## 1. Identidade (theme-factory, caminho "custom theme")

Nenhuma das 10 predefinições serviu: o app já tem identidade índigo/branco
decidida pelo dono. O tema derivado mantém essa marca e muda só o suporte:

**Indigo HUD** - conteúdo branco, barras de HUD em tinta índigo.

| Token | Hex | Uso | Contraste sobre #171233 |
|---|---|---|---|
| `Ink.Bar` | `#171233` | barra superior/inferior, header e footer da coleção | - |
| `Ink.BarText` | `#F3F0FB` | texto primário nas barras | 15.9:1 |
| `Ink.BarMuted` | `#B9AEF5` | texto secundário, LEDs, status | 8.9:1 |
| `Ink.DangerOnDark` | `#FF8A80` | rótulo de perigo sobre a tinta | 7.9:1 |
| `Ink.Brand` | `#1D3498` | acento em superfície branca (CTA, nomes) | 10.5:1 sobre branco |

Medição (WCAG relativa luminance), executada em 2026-11-29:

```text
$ python3 - <<'EOF'   # (laço de contraste, saída real)
BarText #F3F0FB: 15.9:1
BarMuted #B9AEF5: 8.9:1
DangerOnDark #FF8A80: 7.9:1
Brand #1D3498 on white: 10.5:1
EOF
```

Tipografia inalterada no regime (monospace única; passos 11/13, 18, e o contador
que era 40sp). Ícones de sistema: `SystemBarStyle()` em `Theme.kt` decide por
tela (splash claro -> ícones escuros; HUD escuro -> ícones claros; API 26..34
recebe também a cor da janela, API 35+ já é edge-to-edge forçado).

## 2. O que saiu e por quê (revisão na frente da gemini-frontend-design)

- **`OFFLINE  ·  ` + `CATALOGO PRONTO`**: badge decorativo de estado true por
  definição (o app nunca toca rede e o catálogo sempre instala). Agora a barra
  superior só mostra texto enquanto algo estiver **pendente ou quebrado**
  (instalando catálogo, câmera negada, falha de bind). LED + texto somem no
  estado normal.
- **`SCAN CONTÍNUO` / `SCAN  PAUSADO`**: título que redundava com o próprio
  botão pausa/play (o glifo do pill já diz o estado). Removido.
- **`RODAPÉ DA CARTA NA MOLDURA`**: legenda fixa de instrução; a moldura que
  persegue a carta é a instrução. Removida.
- **Contador**: `displaySmall` 40sp -> **24sp** (dono: "reduza o tamanho do
  contador"). Continua o datum mais alto do HUD sem cobrir a janela.
- **Espaçamento**: ritmo único de 16dp nas margens laterais, 10-14dp verticais
  nas barras, chips de controle com `spacedBy(10.dp)`, pill do chip de aceite a
  12dp da barra, fundo do header/rodapé da coleção com 16x14dp.

## 3. Ícones Android (todos do tile escolhido)

Fonte: `docs/assets/icon-lab-phone/phone-icon-25-phone-fan-viewfinder.png`
(941x957). Script versionado: `mtg-scanner-android/scripts/gen_launcher_icons.py`
(Pillow; recorta o bbox alfa, quadrado, poda 1.2% da borda onde o lab deixou
manchas, e gera o conjunto nas dimensões esperadas pelo Android):

```text
mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png        48/72/96/144/192 px, RGB achatado
mipmap-*/ic_launcher_round.png                                 48/72/96/144/192 px, círculo AA 4x
drawable-nodpi/ic_launcher_foreground.png                      432x432 (108dp @ xxxhdpi), alpha mantido
drawable-nodpi/ic_launcher_background.png                      432x432, gradiente bilinear amostrado
                                                               dos 4 cantos do tile:
                                                               TL(34,49,146) TR(80,56,146)
                                                               BL(52,66,158) BR(35,52,144)
drawable-nodpi/app_logo.png                                    512x512 (splash)
```

Execução real: `python3 scripts/gen_launcher_icons.py` (saída com os 13 arquivos
e dimensões conferida no build abaixo).

## 4. Verificação

- `./gradlew assembleDebug`: compila; `:app:testDebugUnitTest`: verde (exit 0).
- Dispositivo físico (Xiaomi, Android 10): árvore de UI via uiautomator mostra
  apenas `SESSÃO`, `000`, `COLEÇÃO`, `NÃO-FOIL` - nenhum dos textos removidos
  sobrou. screencap sai preto nesse aparelho (surface segura da câmera); a
  evidência visual veio do emulador Pixel-4 headless (`-no-window`).
- Capturas do emulador em `.100x/shots/` (script `scripts/capture-redesign.sh`):
  `redesign-scan-idle`, `redesign-scan-chip` (contador 001 + chip TARMOGOYF em
  pill tinta), `redesign-collection`, `redesign-export-sheet`,
  `redesign-collection-editor`, `redesign-launcher-icon` (gaveta: o ícone
  adaptive renderizando o tile recortado em círculo).
- O script foi consertado no caminho: esperava `CATALOGO PRONTO` (agora ausente,
  passou a esperar `SESS`), pausa a varredura antes do hook de simulação (frames
  vivos sem texto chamam `noteMiss()` e cancelem o sighting pendente - sem
  pausar, o par de taps não confirma), `while read` com fd dedicado (3) porque
  `adb shell` engolia o stdin do loop, regex do editor case-insensitive e o
  cálculo do centro da linha com os grupos certos.

## 5. Alternativa descartada

Manter as barras em gradiente branco translúcido (redesign anterior): o dono
pediu fundo escuro no header/rodapé e o branco sobre a câmera viva perdia o
contraste prometido pelo gradiente em fundos claros de carta. A tinta `#171233`
é o próprio `Ink.Text` do sistema - nenhuma cor nova entra no vocabulário.
