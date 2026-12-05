---
name: byom-image
description: "Use quando o humano pedir para gerar, criar ou editar uma imagem com o endpoint de imagens do byom: 'gere uma imagem de uma maçã, use o endpoint http://127.0.0.1:4000/v1/images/generations', 'edite essa foto, troque o fundo'. Pergunta resolução, passos e guidance antes de chamar (e, na edição, qual imagem e o que muda nela), chama o sd-server atrás do proxy local e entrega o arquivo com caminho e tempo."
license: MIT
metadata:
  author: Vinicius C. Souza
  version: "1.1.0"
---

# byom-image

Gera **ou edita** uma imagem pelo `sd-server` do byom, atrás do proxy local, e entrega o arquivo. São dois endpoints: `POST /v1/images/generations` (JSON) e `POST /v1/images/edits` (multipart, com a imagem de referência). O contrato é o da API de imagens compatível com OpenAI, com um ajuste do gateway na geração: `steps` e `guidance` vão no topo do corpo JSON e o gateway os reescreve dentro do `prompt`, porque o motor não lê esses dois campos na raiz. A imagem volta em base64 nos dois casos.

## Quando usar

- O humano cita o endpoint `…/v1/images/generations` ou `…/v1/images/edits`.
- O humano pede "gere uma imagem", "crie uma ilustração", "faz um mockup" numa sessão byom de runtime `image` já ativa.
- O humano manda uma imagem e pede uma mudança: "troque o fundo", "deixe de noite", "tire o texto da camiseta", "faça uma versão aquarela dessa foto".

Não use para: chat (`/v1/chat/completions` responde 501 nesse runtime), geração em lote nem vídeo.

## Contrato: geração

```
POST <base>/v1/images/generations
Content-Type: application/json
```

`<base>` é a URL que o humano deu, sem o `/images/generations`. Sem URL na mensagem, `http://127.0.0.1:4000/v1`.

**Sem autenticação.** Nenhum header de token, nenhuma API key. O nonce `X-BYOM-Nonce` protege só `/health` e `/internal/*`, nunca `/v1/*`.

| Campo | Tipo | Obrigatório | Valores |
|---|---|---|---|
| `prompt` | string | sim | o pedido em si; aceita bloco `<sd_cpp_extra_args>…</sd_cpp_extra_args>` embutido |
| `size` | string | não, mas mande sempre | `1024x1024`, `1152x864`, `864x1152`, `512x512` |
| `steps` | int | não | 1 a 1000; o perfil de imagem do byom aplica **25** quando você omite |
| `guidance` | number | não | maior que 0, até 1000; o perfil aplica **1.0** quando você omite |
| `response_format` | string | não | `b64_json` |

Resposta `200`:

```json
{"data": [{"b64_json": "<PNG em base64>"}]}
```

Erros que importam:

| Status | Significado | O que fazer |
|---|---|---|
| `503` | sessão não pronta, GPU alocando, worker caiu ou gateway recusando trabalho | pare e diga para conferir `byom status`; não fique repetindo |
| `501` | runtime não é `image`, ou a chamada foi para `/v1/chat/completions` | confirme o runtime da sessão |
| `400` | `size`, `steps` ou `guidance` fora do que o motor aceita | corrija para um valor da tabela |
| `422` | JSON malformado | valide o corpo |

## Contrato: edição

```
POST <base>/v1/images/edits
Content-Type: multipart/form-data
```

A imagem entra como **referência** para o modelo redesenhar, não como canvas travado. `multipart`, e o gateway repassa como chegou: nada de `steps` ou `guidance` convertidos aqui.

| Campo | Tipo | Obrigatório | Nota |
|---|---|---|---|
| `prompt` | string | sim | descreve a edição: o que muda e o que fica |
| `image[]` | arquivo(s) | sim | campo preferido; `image` é o nome legado para imagem única |
| `mask` | arquivo | não | máscara de inpainting: só a área branca é redesenhada |
| `size` | string | não | omitido, vale a dimensão da **primeira** imagem decodificada |
| `n`, `output_format`, `output_compression` | — | não | `output_format` aceita `png` ou `jpeg` |

Pré-requisito de servidor: o perfil de imagem tem que declarar `[worker.image_roles].vision`, que vira `--llm_vision` no `sd-server`. Sem esse papel a geração funciona e a edição responde `501` com mensagem dizendo exatamente isso — não é falha do pedido, é o perfil.

Diferenças que pegam:

- **`steps` e `guidance` não são injetados em edição.** Para sair do padrão do servidor, embuta no prompt: `… <sd_cpp_extra_args>{"sample_params":{"sample_steps":20,"guidance":{"txt_cfg":1.0}}}</sd_cpp_extra_args>`. Mandar `steps` no topo de um multipart não faz nada.
- **Geometria vem da imagem.** Sem `size`, a primeira imagem manda. Para manter a geometria exata, sem redimensionar antes do VAE, inclua no prompt `edit this image <sd_cpp_extra_args>{"image_preprocess":"target=ref,mode=none","ref_image_args":"resize_before_vae=false"}</sd_cpp_extra_args>`.
- **`mask` é opcional**, e serve para mudar uma região sem tocar no resto. Sem máscara, o modelo pode redistribuir o quadro inteiro.
- A resposta é a mesma: `{"data":[{"b64_json":"..."}]}`.

```bash
curl -sS -X POST "$BASE/images/edits" \
  --max-time 600 \
  -F 'prompt=change the apple to a green apple, keep the same lighting and background' \
  -F 'image[]=@/caminho/foto.png' \
  -o /tmp/byom-image.json -w 'HTTP %{http_code} em %{time_total}s\n'
```

## Antes de chamar: uma rodada de perguntas

Uma mensagem só, três itens, com a recomendação primeiro. Depois de respondido, não pergunte de novo na mesma tarefa.

1. **Resolução.** `1024x1024` (qualidade, ~2 min numa T4) · `512x512` (teste rápido, ~45 s) · `1152x864` (4:3) · `864x1152` (3:4).
2. **Passos e guidance.** Padrão `25` e `1.0`. Teste rápido: `4` e `1.0`. Mais passos custa tempo, não qualidade garantida.
3. **O prompt final.** Se o humano escreveu em português, ofereça a versão em inglês e peça confirmação: sujeito, estilo, luz, enquadramento e o que não pode aparecer.

Na **edição**, os itens mudam um pouco:

1. **Qual imagem.** O caminho do arquivo local, e confirme que é essa mesmo antes de gastar GPU. Aceite PNG ou JPEG; se vier HEIC ou WebP, converta com `sips`/`magick`/`ffmpeg` antes de enviar.
2. **O que muda e o que fica** no mesmo pedido: `change the sky to a stormy sunset, keep the building and the people`. Sem "o que fica", o modelo redesenha tudo.
3. **Máscara?** Só quando a mudança é localizada (tirar um objeto, trocar um letreiro). Se o humano não tem máscara, ofereça gerar sem ela e avise que o resto do quadro pode mudar.

Em Hermes, use `clarify` com as opções e a recomendada primeiro. Em agente sem `clarify`, pergunte no chat, em uma mensagem. Se o humano já respondeu tudo na primeira frase ("1024x1024, 25 passos"), não pergunte o que ele já disse.

## Passos

1. **Preflight.** Confirme que a sessão responde, com timeout curto:

   ```bash
   BASE=http://127.0.0.1:4000/v1
   curl -sS -o /tmp/byom-models.json -w 'models: HTTP %{http_code}\n' --max-time 15 "$BASE/models" || true
   ```

   `200` segue. `503` significa sessão não pronta: diga isso e pare. `404` significa runtime errado.

2. **Gere e salve o JSON**, com `--max-time` alto porque a geração é síncrona:

   ```bash
   BASE=http://127.0.0.1:4000/v1
   curl -sS -X POST "$BASE/images/generations" \
     -H 'Content-Type: application/json' \
     --max-time 600 \
     -o /tmp/byom-image.json \
     -w 'HTTP %{http_code} em %{time_total}s\n' \
     -d '{"prompt":"a single red apple on a white background, studio product photo","size":"512x512","steps":4,"guidance":1.0,"response_format":"b64_json"}'
   ```

   Na **edição**, o mesmo passo com `-F` em vez de `-d`, e o endpoint `images/edits`:

   ```bash
   curl -sS -X POST "$BASE/images/edits" \
     --max-time 600 \
     -o /tmp/byom-image.json \
     -w 'HTTP %{http_code} em %{time_total}s\n' \
     -F 'prompt=change the sky to a stormy sunset, keep the building and the people' \
     -F 'image[]=@/caminho/foto.png'
   ```

   Máscara, quando houver: uma `-F 'mask=@/caminho/mascara.png'` a mais. Resolução, se precisar forçar: `-F 'size=1024x1024'`.

3. **Decodifique para PNG.** Com `jq`:

   ```bash
   jq -r '.data[0].b64_json' /tmp/byom-image.json | base64 -d > /tmp/byom-image.png
   ```

   Sem `jq`:

   ```bash
   python3 -c "import json,base64;open('/tmp/byom-image.png','wb').write(base64.b64decode(json.load(open('/tmp/byom-image.json'))['data'][0]['b64_json']))"
   ```

4. **Verifique antes de entregar.** `file /tmp/byom-image.png` tem que dizer `PNG image data, <size>` com a resolução pedida, e o arquivo tem que ter bytes. Se o JSON não tiver `data[0].b64_json`, leia `error.message` e trate pelo status da tabela.

5. **Entregue.** Caminho do arquivo, resolução, passos, guidance e tempo total. Em Hermes e Telegram, anexe a imagem com `MEDIA:/tmp/byom-image.png`; nunca deixe a imagem só em base64 no chat.

## Regras

- **Um pedido, uma geração.** Variações: pergunte quantas e rode uma por vez, com prompts que mudem um eixo só (luz, ângulo, estilo).
- **Não invente campo.** `n`, `quality`, `style`, `negative_prompt`, `seed` e `model` não fazem parte deste contrato. Campo inventado é ignorado ou quebra a chamada, e nunca gera o efeito esperado.
- **Em edição, `steps` e `guidance` vão dentro do prompt**, no bloco `sd_cpp_extra_args`. No topo do multipart eles não fazem nada.
- **Edição não é controlo de região.** Sem `mask`, o modelo pode mexer no quadro todo: diga isso ao humano antes, e peça "keep the rest unchanged" no prompt.
- **Não chame `/v1/chat/completions`** neste runtime: o gateway responde `501` de propósito.
- **Não repita uma geração que falhou sem perguntar.** Cada tentativa custa GPU: ~45 s em `512x512` com 4 passos, ~120 s em `1024x1024` com 25, numa T4.
- **Prompt em inglês por padrão**, curto e concreto. Aceite português, mas traduza e confirme.
- **Nada de URL externa de imagem**: o resultado vem em base64, não em link.

## Detalhes

`references/parametros.md`: tamanhos e tempos medidos, o que faz um prompt funcionar aqui, edição e máscara, o bloco `sd_cpp_extra_args` cru para quem precisa de parâmetro do motor, e diagnóstico erro por erro.
