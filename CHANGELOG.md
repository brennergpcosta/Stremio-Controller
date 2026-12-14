# Changelog

## 1.14.0 - 2026-12-14

- O app da TV volta sozinho depois de atualizar, em um ou dois minutos, mesmo sem escolher **Abrir** no fim. Antes, em TVs como as da TCL, ele ficava fechado e o celular dizia que a TV não respondeu. **Ao atualizar para esta versão, escolha Abrir mais uma vez**: quem volta sozinho é o app a partir da 1.14.0.
- O pareamento continua valendo depois de atualizar: não precisa ler o QR code de novo, e os avisos do celular agora dizem isso.
- Conserto: o Stremio da TV às vezes voltava só com o som e a tela preta, depois de a TV apagar ou de sair do Stremio e voltar (acontece com os players MPV e VLC dele). O app agora percebe e recarrega o vídeo no mesmo ponto, em uns 30 segundos, seja o play pelo celular ou pelo controle remoto. Áudio e legenda podem voltar ao padrão. Precisa da permissão **Acessibilidade**.
- Conserto: a Acessibilidade do app da TV parava depois de uma atualização, mesmo aparecendo ligada. Agora ela religa sozinha.
- Quando falta uma permissão na TV, o celular mostra o botão **Abrir na TV**, que abre lá a tela de configurações certa: é só ligar com o controle remoto.
- O celular diz o que houve quando não acha a TV: se o app está fechado (abra o Stremio Controller TV) ou se a TV saiu da rede (ligue pelo controle remoto).
- TV com mais de um Stremio instalado: o celular mostra o que está tocando.

## 1.13.0 - 2026-12-14

- Nome nos aparelhos: em "Onde assistir", toque em **Editar** e escreva o nome que quiser ("TV da sala", "PC do escritório"). Ele aparece na lista e na barra de baixo; vazio, volta para PC ou TV. O nome fica guardado só no celular. No leitor de QR code, o lápis ao lado de cada aparelho faz o mesmo.
- **Fechar o Stremio no PC** pelo celular, em "Onde assistir": pergunta antes e encerra o Stremio por completo. Se tiver um vídeo tocando, ele sai do vídeo antes, para o Stremio guardar onde parou.
- **Sair do Stremio na TV**, no mesmo lugar: pausa o vídeo e volta para a tela inicial da TV. O Stremio continua aberto em segundo plano, porque o Android não deixa um app encerrar outro. Precisa da permissão "Sobrepor a outros apps", a mesma que já serve para abrir filmes pelo celular.

## 1.12.0 - 2026-12-14

- Instalador do programa do PC: baixe o `StremioController-Setup.exe` da release e abra. Ele instala como um programa normal do Windows, só para o seu usuário e sem pedir senha de administrador: atalho no menu Iniciar, "Iniciar com o Windows" marcado e desinstalador em "Aplicativos instalados".
- O instalador também liga a porta de controle do Stremio, no lugar do `porta-ligar.reg` (o Windows pede permissão uma vez; se a porta já estiver ligada, a opção nem aparece).
- Para quem já usa o `.exe` solto: o instalador fecha o programa, passa o "Iniciar com o Windows" para a pasta nova e apaga o `.exe` antigo. O pareamento do celular e as contas continuam.
- A atualização automática continua igual, e "Aplicativos instalados" mostra a versão nova depois de cada atualização.
- Ao desinstalar, ele pergunta se apaga também o pareamento e as contas salvas.

## 1.11.0 - 2026-12-14

- TV com a tela apagada (desligada pelo controle remoto, em espera): tocar ou abrir um vídeo pelo celular acende a TV, traz o Stremio para a frente e começa a tocar. Antes, o play voltava sozinho para pausado. Precisa da permissão "Sobrepor a outros apps", a mesma que já serve para abrir filmes pelo celular.
- O celular mostra "Acordando a TV…" enquanto espera (tocar no botão de novo cancela) e avisa se a TV não acender.
- "Não achei a TV" agora lembra que uma TV desligada há muito tempo pode sair da rede: aí é preciso ligar pelo controle remoto.
- No PC, nada muda nesta versão.

## 1.10.0 - 2026-12-14

- "Procurar atualizações" no menu do ícone perto do relógio (botão direito): procura na hora se tem versão nova e, se tiver, baixa, troca e reinicia sozinho. Uma notificação discreta do Windows conta o resultado: já está na versão mais nova, atualizado para a versão nova, ou que não deu para procurar agora.
- Como a página do celular vem dentro do programa do PC, ela atualiza junto.

## 1.9.0 - 2026-12-14

- Visual novo, "Cartaz", na página do celular (PC e TV) e no leitor de QR code: cartazes com letras grandes e a capa do título por cima, cores próprias e animações.
- Barra de baixo sempre à mão: o que está tocando, o botão redondo de tocar e pausar (o anel em volta mostra quanto do vídeo já foi), o botão PC/TV e a conta. Um aviso pequeno logo acima dela conta o que o app acabou de fazer (abrindo, pausado, volume, avançou 10 segundos…).
- As fontes de um episódio abrem embaixo dele, com as primeiras e "Ver mais"; a bolinha gira até o vídeo abrir e o controle aparece sozinho.
- Controle em tela cheia, na cor do título: tempo grande, ±10 s, volume e as opções em botões (legendas, áudio, tela cheia, velocidade, próximo, HDR e player externo no PC; legendas, áudio e player na TV).
- Biblioteca com filtro de filmes e séries e ordem por recentes ou de A a Z. Buscar mostra as buscas recentes (guardadas só no celular) e separa séries e filmes.
- "Onde assistir": PC, TV e contas do Stremio numa tela só. O "voltar" do celular fecha a tela de cima.
- Telas novas para parear, QR code trocado, Stremio fechado (abrir com uma das contas) e PC não encontrado (mostra quando tenta de novo e tem "Tentar agora").
- Conserto: depois de trocar de conta, o celular não mostra mais o histórico da conta anterior.
- Na TV, o visual novo chega com a atualização do app da TV.

## 1.8.0 - 2026-12-14

- Áudio, legenda e player do Stremio da TV pelo celular: três botões novos na aba Controle, com as mesmas opções que o Stremio mostra na TV (idioma e faixa do áudio, idioma e variante da legenda, player). Funcionam logo depois do play, sem tocar no controle remoto. A cada troca o vídeo pausa, o menu aparece na TV por um instante e fecha sozinho. Para usar, ligue **Acessibilidade** na tela do app da TV; precisa do Android 12 ou mais novo na TV. Atraso e tamanho da legenda continuam só no controle remoto.
- Trocar de player pelo celular mantém o ponto do vídeo, a velocidade e a pausa.
- Play pelo celular traz o Stremio de volta para a tela da TV quando ele está tocando ou pausado por trás de outro app.
- O celular avisa da versão nova do app da TV até 15 minutos depois de ela sair; antes, podia levar horas.
- Conserto: escolher no celular um vídeo que já tinha sido aberto antes às vezes não fazia nada na TV.
- Conserto: com os players MPV e VLC, o tempo no celular voltava ao ponto antigo alguns segundos depois de pular.
- No PC, nada muda nesta versão.

## 1.7.0 - 2026-12-14

- Escolher o que assistir na TV pelo celular: Board, Continuar assistindo, Biblioteca, Busca, episódios e fontes com filtro por addon, como já era no PC. Tocar em uma fonte abre o player do próprio Stremio da TV.
- Entrar na conta do Stremio sem digitar nada na TV: o celular abre o site do próprio Stremio para confirmar. A sessão fica salva só na TV, criptografada, e dá para trocar de conta ou sair pelo celular.
- Trocar entre PC e TV na mesma página: botão **PC**/**TV** no topo. Para juntar os dois, leia o QR code do outro aparelho uma vez. O leitor de QR code do site também guarda os dois.
- O app da TV agora baixa as versões novas sozinho e avisa no celular e na tela dele; a instalação é confirmada na TV. Quem está na 1.6.0 precisa instalar esta versão por cima à mão, uma última vez.
- A tela do app da TV mostra a versão e avisa o que fazer quando a TV não liga o controle.
- Para abrir filmes pelo celular, a permissão "Sobrepor a outros apps" passou a ser necessária na TV.
- No PC, só muda o botão para trocar para a TV.

## 1.6.0 - 2026-12-13

- App novo para Android TV e Google TV, o Stremio Controller TV (`StremioControllerTV.apk`): o celular controla o que está tocando no Stremio da TV, sem o PC. Pareia pelo QR code e mostra título, capa e tempo, com tocar/pausar, ±10 s, barra de tempo, velocidade e volume. Nada aparece na tela da TV quando você manda um comando. Como instalar: seção "Na TV" do README.
- Volume da TV com soundbar ou receiver: o celular mostra o volume de agora e o pedido (por exemplo, "4 → 9") até o aparelho chegar lá.
- No PC, nada muda nesta versão.

## 1.5.0 - 2026-11-18

- Trocar de conta no próprio Stremio do PC: um botão novo na barra de cima, ao lado do botão do QR code, mostra as contas salvas neste PC e troca com um clique. Também tem "Adicionar conta".
- Volume no celular como uma roda deitada: tocar no - ou no + muda de 5 em 5 (segurar repete), e arrastar a roda para os lados gira e muda aos poucos. Tocar na metade esquerda ou direita da roda também diminui ou aumenta.

## 1.4.0 - 2026-11-07

- Player externo pelo celular: na aba Controle, a opção "Tocar no player externo" das Configurações do Stremio, com as mesmas opções que o Stremio oferece no PC (no Windows: Desativado, VLC e Playlist M3U). Funciona sem nada tocando e vale a partir do próximo vídeo aberto.

## 1.3.0 - 2026-11-07

- HDR do Windows pelo celular: na aba Controle, liga e desliga o HDR do monitor onde está o Stremio, com o estado ao vivo (só aparece se o monitor tiver HDR).
- Conserto: depois de mudar o volume ou a posição pelo celular, o cursor e os controles do player não sumiam mais. Agora os comandos usam as funções do próprio player do Stremio, sem mouse simulado.
- Conserto: episódios assistidos às vezes não apareciam como assistidos no celular. Agora o PC também lê o registro de assistidos que o Stremio guarda na biblioteca.

## 1.2.1 - 2026-11-06

- Velocidade no celular igual à do player do Stremio: valor atual, slider de 0,1x a 4x e os atalhos 0,5x, 1x, 1,25x, 1,5x, 1,75x, 2x e 4x.

## 1.2.0 - 2026-11-06

- Board no celular igual ao do Stremio: as mesmas seções, na mesma ordem, em carrosséis, com "Ver tudo" (lista completa, carrega mais ao rolar).
- Opções do player no celular: legendas (desligar, idioma, variante, atraso, tamanho e posição), áudio, velocidade, escala da imagem e próximo episódio.
- Episódios como no Stremio: miniatura com progresso, data e as marcas ASSISTIDO e EM BREVE.
- Filtro das fontes por addon.
- Busca enquanto digita, sem botão.
- Celular no mesmo idioma do Stremio, com as traduções do próprio Stremio.
- No lugar de "Perfil A/B", o e-mail da conta.
- Trocar de conta do Stremio pelo celular: as contas usadas ficam salvas no PC, criptografadas; "Adicionar conta" abre a tela de entrar do Stremio.
- QR code numa janela própria do Windows ("Mostrar QR code"); a página no navegador continua em "Mostrar QR code (Web)".
- Botão de QR code dentro do Stremio, na barra de cima, enquanto o programa roda.
- "Ler QR code" pela câmera do celular quando a página não acha o PC (leitor no GitHub Pages).

## 1.1.0 - 2026-11-06

- O controle agora funciona só na rede de casa, sem nenhum serviço de fora: o programa do PC serve a página do celular e recebe os comandos direto. Sai o ntfy.sh (e o limite diário de mensagens) e o WebRTC.
- A página do celular vem de dentro do programa, então está sempre na mesma versão dele e recarrega sozinha quando ele se atualiza.
- Pareamento: o QR code leva o endereço do PC na rede. Leia de novo depois de atualizar (o QR antigo não serve mais). A chave não passa pela rede (desafio HMAC-SHA256).
- Avisos na página: QR code trocado no PC, e PC não encontrado (desligado, outro Wi-Fi ou endereço mudou).
- Conserto: logo depois de abrir o Stremio, o programa às vezes não conseguia se ligar a ele até reiniciar.
- CLAUDE.md: regra de não usar serviços de terceiros.

## 1.0.1 - 2026-11-05

- QR code: a página agora abre por um endereço local (127.0.0.1) em vez de um arquivo, que às vezes dava "ERR_FILE_NOT_FOUND" no navegador.

## 1.0.0 - 2026-11-05

- Programa do PC (`StremioController.exe`): fica perto do relógio, acha o Stremio aberto (perfil A ou B) e se reconecta quando ele é reaberto. Menu com Mostrar QR code, Trocar QR code, Iniciar com o Windows e Sair.
- Página nova do celular: pareamento pelo QR code, reconexão automática, perfil aberto no topo (ou "Stremio fechado", com botões para abrir o perfil A ou B). Abas Continuar, Biblioteca, Buscar e Controle.
- Escolha temporada, episódio e fonte (dos addons instalados) no celular e o Stremio do PC toca no player dele. Navegar no celular não muda a tela do PC.
- Controle: tocar/pausar, ±10 s, barra de tempo, volume e tela cheia, com título e tempo ao vivo. O Continuar assistindo se atualiza sozinho.
- Conexão direta celular-PC (WebRTC); o pareamento passa pelo ntfy.sh criptografado com a chave do QR code. Os links das fontes ficam no PC.
- Atualização automática: o programa baixa a versão nova da release do GitHub, confere o .sha256 e reinicia sozinho. A página do celular sempre abre a versão mais nova.
- O .exe é compilado no GitHub Actions e anexado a cada release.
- CLAUDE.md: regra de privacidade e sem caminho local.

## 0.1.0 - 2026-11-05

- Repositório preparado para o controle do Stremio 5: sai o protótipo antigo com mpv, fica a página do celular em `docs/`.
- `pc/porta-ligar.reg` e `pc/porta-desligar.reg`: ligam e desligam a porta de controle do WebView2 nos dois Stremio (perfil A na 9222, perfil B na 9223), pelo registro do usuário.
- `pc/teste-stremio.mjs`: teste de viabilidade pela porta de controle. Lê perfil, addons, Continuar Assistindo, biblioteca e fontes sem mudar a tela; abre um episódio no player do próprio Stremio; pausa, continua, avança 10 s, volume e tela cheia.
