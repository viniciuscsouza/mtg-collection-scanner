# Parâmetros, tempos e diagnóstico

Detalhe que não precisa estar no corpo da skill. Números medidos no ambiente do byom; o resto é o que o motor aceita hoje.

## Tamanhos

| `size` | Uso | Tempo numa T4 de 15 GB |
|---|---|---|
| `512x512` | teste de fumaça, verificação do endpoint | **44,8 s** com 4 passos e guidance 1,0 (medido; PNG RGBA de 340.342 B) |
| `1024x1024` | resultado para usar | **~120 s** com 25 passos, fp16 |
| `1152x864` | 4:3, paisagem | mesma ordem de `1024x1024` |
| `864x1152` | 3:4, retrato | mesma ordem de `1024x1024` |

Outros tamanhos podem ser aceitos pelo motor e recusados depois, com `400`: ficar nos quatro acima evita a rodada perdida. GPU diferente da T4 muda o tempo, não o contrato.

## Passos e guidance

- Padrão do perfil de imagem do byom: `steps = 25`, `guidance = 1.0`.
- `guidance = 1.0` é o valor que o modelo espera; subir muito tende a endurecer a imagem, não a melhorá-la.
- `steps = 4` serve para saber que o caminho funciona, em menos de um minuto. Não use para entregar resultado.
- Se o humano pedir "mais qualidade", mexa em prompt e resolução antes de passos.

## O que faz um prompt funcionar aqui

O modelo é de difusão, não de chat: ele não conversa, ele desenha o que está escrito. Ordem que funciona:

1. **Sujeito**, concreto e no singular: "a single red apple", não "frutas".
2. **Contexto e fundo**: "on a white background", "on a wooden table in a kitchen".
3. **Estilo**: "studio product photo", "watercolor illustration", "isometric game asset", "35mm film photograph".
4. **Luz e câmera**: "soft window light from the left", "shallow depth of field", "close-up".
5. **Restrição de composição**: "centered, no text, no watermark".

Exemplo bom:

```
a single red apple with a leaf, centered on a plain white background,
soft studio light from above, sharp focus, no text
```

Exemplo ruim (o mesmo pedido, sem nada que o modelo possa desenhar):

```
uma imagem bonita e moderna de maçã
```

Prompt em português funciona, mas o vocabulário de estilo e câmera é mais pobre: traduza para inglês e confirme com o humano antes de gastar a geração.

## Edição

`POST /v1/images/edits`, `multipart/form-data`, repassado ao `sd-server` sem conversão pelo gateway.

| Campo | Obrigatório | Nota |
|---|---|---|
| `prompt` | sim | o que muda e o que fica; aceita `<sd_cpp_extra_args>` embutido |
| `image[]` | sim | campo preferido para uma ou várias imagens; `image` é o nome legado de imagem única |
| `mask` | não | inpainting: o que estiver marcado é o que pode ser redesenhado |
| `size` | não | omitido, vale a dimensão da primeira imagem decodificada |
| `n` | não | várias saídas numa chamada |
| `output_format` | não | `png` ou `jpeg` |
| `output_compression` | não | 0 a 100, cortado na faixa |

Pré-requisito: `[worker.image_roles].vision` no perfil, que vira `--llm_vision` (projetor `mmproj-Qwen3VL-8B-Instruct-F16.gguf`, 1,08 GiB). Sem ele: geração normal, edição `501`.

O que muda em relação à geração:

- **`steps` e `guidance` não são convertidos.** Em geração o gateway reescreve os dois no prompt; em edição ele repassa o multipart como veio. Para mudar do padrão do servidor, embuta `sample_params` no prompt.
- **A imagem é referência, não canvas.** O `sd-server` decodifica no tamanho original e a primeira imagem define as dimensões quando `size` falta. Para travar geometria: `image_preprocess: target=ref, mode=none` e `ref_image_args: resize_before_vae=false`.
- **Máscara muda o escopo.** Com `mask`, só a área marcada é redesenhada. Sem máscara, o modelo pode redistribuir o quadro inteiro, mesmo com "keep the rest unchanged" no prompt.
- **Custo e tempo** ficam na mesma ordem da geração na mesma resolução: ~45 s em 512, ~2 min em 1024 numa T4.
- **Formato de entrada.** PNG e JPEG. WebP e HEIC precisam de conversão antes; o decodificador do servidor não é um conversor de tudo.

Sobre variantes do modelo: edição é da arquitetura (Qwen-Image 2.1 + projetor de visão), não do tuning. Um finetune "uncensored" mantém o contrato enquanto o VAE e o text encoder forem os do base e o `mmproj` casar; se o quant só foi testado em ComfyUI/Diffusers, o `sd-server` pode recusar o arquivo, então prefira quant publicado com teste em stable-diffusion.cpp.

## Bloco cru do motor (`sd_cpp_extra_args`)

O `sd-server` não lê `steps` nem `guidance` na raiz do JSON. O gateway do byom converte os dois campos do topo neste bloco e o concatena ao `prompt`:

```
<sd_cpp_extra_args>{"sample_params":{"sample_steps":25,"guidance":{"txt_cfg":1.0}}}</sd_cpp_extra_args>
```

Consequências:

- Se o `prompt` que você enviar **já contiver** um bloco `<sd_cpp_extra_args>`, o gateway não injeta nada: o seu bloco vale. É a saída para um parâmetro do motor que o contrato não expõe.
- Não mande `steps`/`guidance` no topo **e** o bloco ao mesmo tempo esperando que os dois valham: só o bloco é lido.
- O bloco fica dentro do prompt, então ele conta como texto: mantenha-o no fim e não o descreva para o humano como parte do pedido.

## Diagnóstico

| Sintoma | Causa provável | Conferir |
|---|---|---|
| `503` no preflight e na geração | sessão não está pronta: GPU alocando, worker subindo ou já encerrado | `byom status`, se o humano tiver o CLI; a mensagem em `error.message` |
| `503` só na geração | gateway recusou por trabalho em andamento ou timeout | tentar uma vez depois, sem loop |
| `501` | runtime da sessão não é `image`, a chamada foi para `/v1/chat/completions`, ou a edição pediu perfil sem `image_roles.vision` | a URL e o runtime anunciado no `byom up`; na edição, a mensagem do gateway diz que falta o papel `vision` |
| `400` | `size`, `steps` ou `guidance` fora da faixa, ou `image` ausente na edição | voltar para um valor da tabela de tamanhos, `steps ≥ 1`, `0 < guidance ≤ 1000`, e conferir `-F image[]=@arquivo` |
| `422` | corpo não é JSON válido | aspas simples no shell quebrando o JSON; escrever o corpo em arquivo e usar `-d @arquivo.json` |
| `curl` estoura o tempo | `--max-time` curto para `1024x1024` | usar `--max-time 600`; o motor não responde antes de terminar |
| JSON com `data[0].b64_json` vazio | resposta de erro veio com `200` de middleware | imprimir o JSON inteiro e ler `error.message` |
| PNG com resolução diferente da pedida | motor ajustou o tamanho | reportar o tamanho real, não o pedido |

## Onde olhar no byom

- `worker/gateway.py`, `_inject_image_defaults()`: a conversão de `steps`/`guidance` e a recusa de valor inválido (o gateway preserva o pedido e loga um aviso).
- `src/byom/catalog.py`, `ModelEntry.generation_defaults`: os padrões por perfil de imagem (`{"steps": 25, "guidance": 1.0}`).
- `src/byom/tui.py`, tela "Gerar imagem": o corpo exato que o próprio byom envia, útil quando o comportamento divergir.
- `README.md`, seção "Runtimes e endpoints": o contrato documentado e a medição de tempo na T4.
