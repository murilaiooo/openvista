<p align="center"><img src="docs/images/banner.pt-BR.png" alt="OpenVista: câmeras ao vivo e seus próprios vídeos como uma janela na televisão" width="100%"></p>

<p align="center"><a href="README.md">English</a> · <b>Português</b></p>

# OpenVista

[![Em desenvolvimento](https://img.shields.io/badge/status-em%20desenvolvimento-293D52?style=flat-square)](docs/STATUS.md)
[![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-168C94?style=flat-square)](LICENSE)

**Um player de vídeo ambiente para televisão.** O OpenVista transforma uma Android TV ou Fire TV em uma janela para os lugares de que você gosta: câmeras ao vivo que você mesmo adiciona ou vídeos da sua coleção, em tela cheia, com relógio e clima opcionais.

Você escolhe o que passa. O aplicativo troca as cenas, organiza a coleção e deixa a imagem livre de menus. Não há cadastro, propaganda nem catálogo de transmissões embutido.

<p align="center"><img src="docs/images/player.pt.webp" alt="Player em tela cheia com uma aurora, a cidade e a hora local da câmera, o clima e a previsão de cinco dias" width="100%"></p>

> As telas desta página são capturas reais do aplicativo em um emulador de Android TV. As câmeras e os vídeos são fictícios, e as paisagens foram desenhadas por um script para esta página. O clima é o que o serviço informou na hora.

## Recursos

### Início

Três portas: suas câmeras, seus vídeos e seus favoritos. A última cena assistida fica à espera no canto.

<img src="docs/images/home.pt.webp" alt="Tela inicial com três painéis altos: Câmeras, Meus vídeos e Favoritos" width="100%">

### Câmeras com prévia ao vivo

Ao destacar uma câmera, ela começa a passar, sem som, ao lado da lista. Dá para buscar pelo nome ou filtrar por país, cidade, categoria e favoritos.

<img src="docs/images/cameras.pt.webp" alt="Lista de câmeras à esquerda e, à direita, a prévia ao vivo e sem som da câmera selecionada" width="100%">

### Adicione suas transmissões

Digite o endereço de uma transmissão **HLS (M3U8)** ou **MPEG-DASH (MPD)**, ou importe uma lista **M3U** inteira. Cidade, país, fuso horário e coordenadas são opcionais, e *Buscar local* os preenche a partir do nome da cidade.

<img src="docs/images/add.pt.webp" alt="Janela Adicionar transmissão com nome, endereço, HLS ou DASH, categoria, país e cidade" width="100%">

### Um player feito para o controle remoto

Troque de câmera, pause, ligue o som ou abra a previsão. Os controles somem depois de alguns segundos. As câmeras também podem se alternar sozinhas, a cada cinco minutos no início.

<img src="docs/images/controls.pt.webp" alt="Player com os botões anterior, pausar, próxima, ativar som, previsão, biblioteca, configurações e mais sobre a cena" width="100%">

### Mapa

As câmeras com coordenadas aparecem em um mapa-múndi desenhado pelo próprio aplicativo.

<img src="docs/images/map.pt.webp" alt="Mapa-múndi com cinco marcadores de câmera e a lista de câmeras ao lado" width="100%">

### Listas e favoritos

Agrupe câmeras por clima ou lugar, em ordem ou embaralhadas, e deixe por perto as que você mais revê.

| Listas de reprodução | Favoritos |
| --- | --- |
| <img src="docs/images/playlists.pt.webp" alt="Tela Listas de reprodução com as listas Noite tranquila e Lugares quentes"> | <img src="docs/images/favorites.pt.webp" alt="Tela Favoritos com câmeras e vídeos em grupos separados"> |

### Seus próprios vídeos

Escolha um arquivo ou uma pasta da TV ou de um pendrive. Os vídeos locais não precisam de internet, e uma lista deles pode assumir quando uma câmera sai do ar.

<img src="docs/images/videos.pt.webp" alt="Tela Meus vídeos com botões para escolher pasta ou arquivo e quatro vídeos locais" width="100%">

### Relógio, clima e previsão

Mostre a hora local da câmera, a sua cidade e uma previsão de três a sete dias, ou nada disso. Nos Estados Unidos a previsão vem do National Weather Service; nos outros países, do [Open-Meteo](https://open-meteo.com/).

<img src="docs/images/weather.pt.webp" alt="Configurações de clima e relógio com localização, unidades, busca de cidade e previsão de sete dias" width="100%">

### Configurações que cuidam da tela

As informações podem mudar de posição a cada poucos minutos e desaparecer quando ninguém mexe no controle. Isso diminui o tempo em que algo fica parado na tela, mas não garante proteção contra burn-in.

| Reprodução | Protetor de tela e cuidado com a imagem |
| --- | --- |
| <img src="docs/images/settings.pt.webp" alt="Configurações de reprodução com rotação de câmeras, altura do vídeo, ajuste, transição e som"> | <img src="docs/images/saver.pt.webp" alt="Configurações do protetor de tela com movimento das informações, ocultação por inatividade e horário diário"> |

## Instalação

A versão de testes assinada **v0.3.0-preview.1** está na [página de versões](https://github.com/murilaiooo/openvista/releases/tag/v0.3.0-preview.1). É uma prévia inicial, não uma versão estável.

1. Instale o APK em um aparelho Android TV ou Fire TV.
2. Abra **Câmeras** e adicione uma transmissão que você tenha permissão para usar, ou abra **Meus vídeos** e escolha um arquivo ou pasta.
3. Escolha uma cena. Rotação, relógio, som e idioma ficam em **Configurações**.

Uma versão assinada com chave de desenvolvimento não pode ser atualizada por cima pela versão assinada. Faça antes uma cópia das suas câmeras e listas.

## Compilar o código

Você precisa do JDK 17 ou mais novo e do Android SDK (API 36). No Windows:

```powershell
.\gradlew.bat :player:assembleDebug
.\gradlew.bat :player:testDebugUnitTest :source-core:test :diagnostics:testDebugUnitTest
```

O APK sai em `player/build/outputs/apk/debug/`.

## Como está organizado

| Pasta | O que tem |
| --- | --- |
| `player/` | O aplicativo: Kotlin, telas nativas do Android e reprodução com Media3 |
| `source-core/` | Leitura e validação de endereços de transmissão e listas M3U |
| `diagnostics/` | Registro dos eventos de reprodução |
| `scripts/` | Conferências da documentação e do conteúdo de uma versão |
| `docs/` | Decisões, arquitetura, design, testes e andamento do projeto |

## Bom saber

**É um protetor de tela?** Ele funciona como um aplicativo comum e também se oferece como protetor de tela do sistema. Algumas TVs não aceitam protetores de terceiros ou não deixam que comecem sozinhos.

**Já vem com câmeras?** Não. Você adiciona as suas e só deve usar transmissões que tenha permissão para assistir.

**Posso colar qualquer página de vídeo?** Não. É preciso o endereço direto de uma transmissão HLS ou MPEG-DASH.

**Onde ficam meus dados?** Na TV. Nada é sincronizado, então desinstalar o aplicativo ou limpar os dados dele apaga suas câmeras, listas e configurações.

**Em quais idiomas?** Português do Brasil e inglês.

## Andamento

Prévia em desenvolvimento. Já houve testes automáticos e sessões curtas em uma TV de verdade. Ainda faltam um teste de 24 horas e outros modelos de TV. Os detalhes estão em [andamento do projeto](docs/STATUS.md) e nas [próximas etapas](docs/roadmap.md).

## Contribuição e licença

Veja [CONTRIBUTING.md](CONTRIBUTING.md) e as [decisões do produto](docs/product/decisions.md). O código está sob a [licença MIT](LICENSE). A fonte Inter tem licença própria em [licenses](licenses/Inter-OFL-1.1.txt).
