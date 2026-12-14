# Stremio Controller

Controle remoto do Stremio pelo celular, na rede de casa.

O Stremio 5 aberto no PC (`stremio-shell-ng`, que usa WebView2) é comandado pela porta de controle do WebView2 (Chrome DevTools Protocol). Um programa no PC fica perto do relógio, acha o Stremio aberto e serve a página do controle para o celular no mesmo Wi-Fi. Nada passa por serviços de fora. No celular você navega à vontade sem mudar nada na tela do PC; só o "tocar" abre o player do próprio Stremio.

- `pc/`: programa do Windows (Go, um `.exe` só, com instalador em `pc/instalador/`). A página do celular fica dentro dele (`pc/web/`).
- `tv/`: app para Android TV / Google TV (Kotlin), para controlar o Stremio que está tocando na TV. Usa a mesma página do celular.
- `docs/`: leitor de QR code no GitHub Pages (https://brennergpcosta.github.io/Stremio-Controller/): lê o QR pela câmera, guarda o PC e a TV neste celular e abre o que você escolher.

## Instalar

1. Baixe o `StremioController-Setup.exe` da [última release](https://github.com/brennergpcosta/Stremio-Controller/releases/latest) e abra. Ele instala só para o seu usuário, sem pedir senha de administrador, em `%LOCALAPPDATA%\Programs\Stremio Controller`, com atalho no menu Iniciar e o desinstalador em "Aplicativos instalados".
2. Deixe marcados **Iniciar com o Windows** e, se aparecer, **Ligar a porta de controle do Stremio**. A porta é o que deixa o programa comandar o Stremio: o Windows pede permissão uma vez para ligar. Feche e abra o Stremio depois. (Sem o instalador, `pc/porta-ligar.reg` faz o mesmo e `porta-desligar.reg` desfaz; os dois também ficam na pasta do programa.)
3. No fim, o programa abre e mostra o QR code.
4. O Windows pergunta se o programa pode usar a rede: marque só **Redes privadas** e clique em **Permitir**.
5. Com o celular no mesmo Wi-Fi, leia o QR code com a câmera. A página abre já pareada. No Chrome do celular, "Adicionar à tela inicial" cria o atalho.

O programa se atualiza sozinho na pasta dele. Para reinstalar ou consertar, é só abrir o instalador de novo: ele fecha o programa aberto e mantém o pareamento. Se você usava o `StremioController.exe` solto de uma versão antiga, o instalador troca o "Iniciar com o Windows" para a pasta nova e apaga o `.exe` antigo. Ao desinstalar, ele pergunta se apaga também o pareamento e as contas salvas.

O Windows pode avisar que o instalador não é conhecido (SmartScreen), porque ele não tem assinatura digital: "Mais informações" → "Executar assim mesmo".

Se o endereço do PC na rede mudar (o roteador às vezes troca), a página avisa: é só ler o QR code de novo. Para isso nunca acontecer, dá para fixar o IP do PC no roteador (reserva de DHCP).

## No celular

- **Início**: as mesmas seções do Board do Stremio (Continuar assistindo, catálogos dos addons), com "Ver tudo".
- **Biblioteca** (filmes, séries, recentes ou A a Z) e **Buscar** (enquanto digita, com as buscas recentes guardadas só no celular).
- Temporadas e episódios como no Stremio (assistido, em breve, progresso); as fontes abrem embaixo do episódio, com filtro por addon.
- **Barra de baixo**: o que está tocando, o botão redondo de tocar/pausar (o anel mostra quanto do vídeo já foi), a tela em uso (PC ou TV) e a conta. Um aviso pequeno logo acima dela conta o que o app acabou de fazer.
- **Controle** (toque no que está tocando): tocar/pausar, ±10 s, barra de tempo, volume, tela cheia, legendas (idioma, variante, atraso, tamanho, posição), áudio, velocidade, escala, próximo episódio, HDR e player externo.
- **Onde assistir e contas** (botões PC/TV e da conta na barra de baixo): troca entre PC e TV e troca a conta do Stremio no PC. **Editar** dá um nome a cada aparelho ("TV da sala"), guardado só no celular, e **Fechar o Stremio no PC** (na TV, **Sair do Stremio na TV**) vale para o aparelho em uso. As sessões ficam salvas só no PC, criptografadas (DPAPI do Windows).
- Visual próprio ("Cartaz"), com as fontes Bricolage Grotesque e Hanken Grotesk (SIL Open Font License, em `pc/web/fonts/`) embutidas no programa.
- Mesmo idioma do Stremio (usa as traduções dele).

## Ícone perto do relógio

- **Mostrar QR code**: abre uma janela com o QR para parear um celular (ou de novo, se o endereço do PC mudou). **Mostrar QR code (Web)** abre no navegador. O Stremio também ganha um botão de QR na barra de cima enquanto o programa roda.
- **Trocar QR code**: cria uma chave nova; os celulares antigos param de funcionar.
- **Iniciar com o Windows**: liga e desliga.
- **Sair**.

## Na TV (Android TV / Google TV)

O app **Stremio Controller TV** deixa o celular escolher o que assistir no Stremio da TV e controlar o que está tocando, sem o PC: Board, Biblioteca, Busca, episódios e fontes como no PC, e título, capa, tempo, tocar/pausar, ±10 s, barra de tempo, velocidade e volume. Áudio, legenda e player também mudam pelo celular, com uma permissão a mais (abaixo).

1. Baixe o `StremioControllerTV.apk` da [última release](https://github.com/brennergpcosta/Stremio-Controller/releases/latest) e instale na TV, por um gerenciador de arquivos ou pelo adb (`adb install StremioControllerTV.apk`). A TV pede para permitir apps de fontes desconhecidas.
2. Abra o Stremio Controller TV e aperte **Ligar** em **Acesso a notificações**. É por essa permissão que o Android deixa ver e comandar o player do Stremio; o app não lê as notificações.
3. Ligue também **Sobrepor a outros apps**: sem ela, o Android não deixa o celular acender a TV nem abrir um filme no Stremio dela.
4. Com o celular no mesmo Wi-Fi, leia o QR code da tela com a câmera.
5. No celular, toque em **Entrar no Stremio**. O site do próprio Stremio abre para você confirmar; nada é digitado na TV, e a senha nunca passa pelo app. A sessão fica salva só na TV, criptografada (Android Keystore).

**Áudio, legenda e player** (opcional): ligue também **Acessibilidade**. O Stremio da TV não oferece essas opções a outros apps, então o celular usa os menus dele: cada troca pausa o vídeo, abre o menu na TV por um instante, fecha e volta a tocar. Precisa do Android 12 ou mais novo na TV. Atraso e tamanho da legenda continuam só no controle remoto. O app só olha a tela do Stremio, e nada do que vê é guardado. O Stremio não informa qual opção está em uso: a marca no celular mostra a última escolha feita por ele.

**TV com a tela apagada** (desligada pelo controle remoto, em espera): tocar ou abrir um vídeo pelo celular acende a TV, traz o Stremio para a frente e começa a tocar. Só não dá se a TV sair da rede (fora da tomada, ou em suspensão profunda): aí o celular avisa, e é preciso ligar pelo controle remoto.

**Som sem imagem**: depois que a TV apaga ou que você sai do Stremio e volta, os players MPV e VLC dele às vezes tocam só o som. Com a **Acessibilidade** ligada, o app percebe e recarrega o vídeo no mesmo ponto (leva uns 30 segundos); áudio e legenda podem voltar ao padrão. Sem ela, troque de player, ou saia do vídeo e abra de novo.

**Trocar entre PC e TV**: o botão **PC**/**TV** na barra de baixo da página. Para juntar os dois, toque nele, em "Adicionar outra tela pelo QR code", e leia o QR code do outro.

**Sair do Stremio na TV**: em Onde assistir. O vídeo para e a TV vai para a tela inicial. O Stremio continua aberto em segundo plano, porque o Android não deixa um app encerrar outro. Precisa da permissão **Sobrepor a outros apps**.

**Atualização**: o app baixa a versão nova sozinho e avisa no celular e na tela dele. O Android sempre pede a confirmação na TV; no fim, escolha **Abrir**. Se ninguém escolher, o app volta sozinho em um ou dois minutos. O pareamento continua valendo: não precisa ler o QR code de novo. Na primeira vez, a TV pede para permitir que o Stremio Controller TV instale apps.

**TVs que fecham o app**: algumas (TCL, por exemplo) não deixam apps abrirem sozinhos quando a TV reinicia. Se o celular não achar a TV, abra o Stremio Controller TV uma vez e volte para o Stremio. Se a TV tiver um ajuste de início automático, deixe o app ligado nele.

## Perfis

Cada instalação do Stremio é um perfil, com a sua porta: perfil A na 9222 (`stremio-shell-ng.exe`) e perfil B na 9223 (`stremio-shell-ng-2.exe`). Só um abre por vez. Para o celular conseguir abrir o perfil B, ponha o caminho do `.exe` dele em `%APPDATA%\Stremio-Controller\config.json`, campo `perfilB`.

## Como funciona

- O programa escuta na porta 47800 e só atende a rede de casa (IPs privados). Ele serve a página do celular e um WebSocket para os comandos e o estado ao vivo.
- Pareamento: o QR code leva `http://<IP do PC>:47800/#k=<chave>`. A chave fica guardada no celular e nunca passa pela rede: o PC manda um desafio e o celular responde com HMAC-SHA256. "Trocar QR code" troca a chave.
- O programa injeta `pc/page.js` na página do Stremio, que lê o estado pelo `window.core` (Continuar Assistindo, biblioteca, perfil, addons), busca dados e fontes nos addons instalados e toca pela rota `#/player/...`. Os links das fontes ficam no PC; o celular só recebe nomes.
- Controles do player: teclas (Espaço, setas, F) e cliques nas barras de tempo e volume, enviados pela porta de controle.
- TV: o app usa a mesma porta 47800, o mesmo pareamento e a mesma página (`pc/web/`), que esconde o que a TV não aceita. Ele lê e comanda a sessão de mídia do Stremio (`MediaController`), sem simular teclas. O login usa o link do Stremio (`link.stremio.com`); os catálogos e as fontes vêm direto dos addons da conta, os links das fontes ficam na TV e "tocar" abre o player do Stremio por um link `stremio:///player/...`. O `.apk` é compilado e assinado no GitHub Actions (`.github/workflows/tv.yml`).
- `pc/teste-stremio.mjs`: o teste de viabilidade (Node 22+).
