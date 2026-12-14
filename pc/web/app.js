/**
 * Stremio Controle (página do celular).
 * Servida pelo próprio programa do PC (Stremio Controller) na rede de casa, e também pelo app da TV
 * (tv/), que põe "tv" em __DEVICE__: aí só aparece o que a TV aceita. Os comandos e o estado
 * vão por um WebSocket direto com o PC, sem nenhum serviço de fora. A chave vem no "#k=" do QR code e
 * fica guardada neste aparelho; o PC confere com um desafio (HMAC-SHA256), então a chave não passa
 * pela rede.
 */

const PAGE_VER = "__VERSION__";
const STORE = "strc-key";
const TV = "__DEVICE__" === "tv"; // o programa do PC não troca este texto
document.documentElement.classList.toggle("tv", TV);

const $ = (id) => document.getElementById(id);

// ---------------------------------------------------------------------------------------------
// Idioma: o mesmo da interface do Stremio aberto no PC. Os textos que o Stremio tem vêm das
// traduções dele (o PC lê na hora); só os poucos textos deste controle, que o Stremio não tem,
// ficam aqui, em português (Stremio em português) ou inglês (qualquer outro idioma).
// ---------------------------------------------------------------------------------------------
const STREMIO_KEYS = [
  "Board", "Library", "SEARCH", "STREMIO_TV_REMOTE", "BOARD_CONTINUE_WATCHING", "BOARD_CONTINUE_WATCHING_EMPTY",
  "LIBRARY_EMPTY", "SEARCH_NO_RESULTS", "TYPE_movie", "TYPE_series", "WATCHED", "UPCOMING", "SEASON_NUMBER",
  "SEASONS", "EPISODE", "LIBRARY_RESUME", "BACK", "NO_STREAM", "NO_STREAMS_FROM_ADDONS", "ERROR",
  "PLAYER_PLAY", "PLAYER_PAUSE", "BUTTON_SEE_ALL", "ALL_ADDONS", "SUBTITLES", "SUBTITLES_DISABLED", "AUDIO",
  "PLAYER_PLAYBACK_SPEED", "PLAYBACK_SPEED", "SUBSPICKER_DELAY", "SUBSPICKER_SIZE", "STREAMS", "CATALOG_com_linvo_cinemeta_top",
  "TYPE_movie_PL", "TYPE_series_PL", "OFF", "GAMEPAD_ACTION_FULLSCREEN", "PLAYER_MUTE", "PLAYER_UNMUTE",
  "EXIT_FULLSCREEN", "ENTER_FULLSCREEN", "PLAYER_NEXT_VIDEO", "PLAYER_SCALE_FIT", "PLAYER_SCALE_CROP",
  "PLAYER_SCALE_STRETCH", "PLAYER_SCALE_ORIGINAL", "PLAYER_SUBTITLES_LANGUAGES", "PLAYER_SUBTITLES_VARIANTS",
  "PLAYER_SUBTITLES_SETTINGS", "SETTINGS_ACCOUNT", "LOG_IN", "SEARCH_PLACEHOLDER", "SETTINGS_PLAY_IN_EXTERNAL_PLAYER"
];
const OWN = {
  pt: {
    connecting: "Conectando…", reconnecting: "Reconectando…", connected: "Conectado", disconnected: "Desconectado",
    pcNotFound: "PC não encontrado", pcUpdating: "Atualizando o PC…", qrChanged: "QR code trocado", notPaired: "Sem pareamento",
    stremioClosed: "Stremio fechado", nothingPlaying: "Nada tocando", playingOnPc: "Tocando no PC", paused: "Pausado",
    pickSomething: "Escolha algo para assistir", openingOnPc: "Abrindo no PC…", loadError: "Não deu para carregar",
    noEpisodes: "Sem episódios", extras: "Extras",
    playFailed: "Não deu para tocar: {{error}}", alreadyOpen: "{{name}} já está aberto",
    closeOtherFirst: "Feche {{name}} no PC antes (só um Stremio abre por vez)",
    notConfigured: "Caminho de {{name}} não configurado no PC (config.json)", exeNotFound: "Não achei o {{name}} no PC",
    openFailed: "Não deu para abrir {{name}}", opening: "Abrindo {{name}} no PC…",
    pairTitle: "Parear com o PC",
    pairText: "No PC, clique no ícone do Stremio Controller perto do relógio, escolha \"Mostrar QR code\" e leia o código com a câmera do celular.",
    deniedTitle: "QR code trocado no PC",
    deniedText: "Este celular usa um QR code antigo. No PC, clique no ícone do Stremio Controller perto do relógio, escolha \"Mostrar QR code\" e leia o código de novo.",
    lostText: "Confira se o PC está ligado e o Stremio Controller está aberto (ícone perto do relógio), se o celular está no mesmo Wi-Fi do PC e se o endereço do PC não mudou: se mudou, leia o QR code de novo.",
    updatedText: "O programa do PC foi atualizado. Ele já está voltando sozinho, espere alguns segundos.",
    scanQr: "Ler QR code",
    hdrSub: "Windows, no monitor do Stremio", hdrFailed: "Não deu para mudar o HDR: {{error}}",
    xplayerNext: "Vale a partir do próximo vídeo", xplayerFailed: "Não deu para trocar o player: {{error}}",
    accounts: "Contas", accAdd: "Adicionar conta", accCurrent: "Aberta no PC", accRelogin: "Entre de novo no Stremio",
    accHint: "As contas ficam salvas só no PC, criptografadas. \"Adicionar conta\" abre a tela de entrar do Stremio no PC.",
    accSwitching: "Trocando de conta no PC…", accSwitched: "Conta trocada: {{name}}",
    accInvalid: "A sessão dessa conta não vale mais: entre de novo no Stremio, no PC",
    accSwitchFailed: "Não deu para trocar: {{error}}", accAddHint: "Entre com a outra conta no Stremio, no PC. Ela fica salva aqui sozinha.",
    devices: "Aparelhos",
    devHint: "Para adicionar, leia o QR code do outro aparelho. A lista fica salva só neste celular.",
    devOff_PC: "Desligado ou fora da rede", devOff_TV: "Desligada ou fora da rede",
    devClosedApp_PC: "Ligado, com o Stremio Controller fechado", devClosedApp_TV: "Ligada, com o app fechado",
    devAskOff_PC: "{{name}} não respondeu. Confira se está ligado e na mesma rede do celular. Não precisa ler o QR code de novo.\n\nAbrir mesmo assim?",
    devAskOff_TV: "{{name}} não respondeu. Depois de muito tempo apagada, a TV se desliga de verdade e sai da rede: ligue pelo controle remoto. Não precisa ler o QR code de novo.\n\nAbrir mesmo assim?",
    devAskClosed_PC: "O Stremio Controller está fechado no PC. Abra ele lá e tente de novo. Não precisa ler o QR code de novo.\n\nAbrir mesmo assim?",
    devAskClosed_TV: "O app da TV está fechado. Na TV, abra o Stremio Controller TV e espere alguns segundos. Não precisa ler o QR code de novo.\n\nAbrir mesmo assim?",
    devForgetAsk: "Tirar {{name}} da lista deste celular?",
    accForget: "Esquecer", accForgetAsk: "Esquecer {{name}} neste PC?", accNone: "Nenhuma conta salva ainda",
    // App da TV: os textos que no PC vêm do Stremio (os mesmos do Stremio em português do Brasil)
    PLAYBACK_SPEED: "Velocidade", Board: "Painel", Library: "Biblioteca", SEARCH: "Buscar", STREMIO_TV_REMOTE: "Remoto",
    BOARD_CONTINUE_WATCHING: "Continuar assistindo", BOARD_CONTINUE_WATCHING_EMPTY: "Continuar assistindo está vazio!",
    LIBRARY_EMPTY: "Biblioteca vazia", SEARCH_NO_RESULTS: "Nenhum resultado encontrado", TYPE_movie: "Filmes", TYPE_series: "Séries",
    TYPE_channel: "Canais", TYPE_tv: "Canais de TV", CATALOG_com_linvo_cinemeta_top: "Populares",
    CATALOG_com_linvo_cinemeta_year: "Novidades", CATALOG_com_linvo_cinemeta_imdbRating: "Em destaque",
    WATCHED: "Visto", UPCOMING: "Próximos", SEASON_NUMBER: "Temporada {{season}}", SEASONS: "Temporadas", EPISODE: "Episódio",
    LIBRARY_RESUME: "Retomar", BACK: "Voltar", NO_STREAMS_FROM_ADDONS: "Nenhum addon forneceu streams.", BUTTON_SEE_ALL: "Ver tudo",
    ALL_ADDONS: "Todos", kind_movie: "Filme", kind_series: "Série",
    // … e os textos acima que falam do PC
    pcNotFound_tv: "TV não encontrada", playingOnPc_tv: "Tocando na TV", openingOnPc_tv: "Abrindo na TV…",
    login: "Entrar no Stremio", loginTitle: "Entre na sua conta do Stremio",
    loginText: "Para ver seus addons, sua biblioteca e o Continuar assistindo aqui, entre com a mesma conta que está no Stremio da TV. A senha é digitada só no site do Stremio, no celular.",
    loginOpenText: "O site do Stremio abre no celular. Entre com a sua conta e confirme o código. Depois volte para esta página.",
    loginCode: "Código: {{code}}", loginExpired: "O código venceu. Tente de novo.", loginFailed: "Não deu para entrar: {{error}}",
    updateText: "A versão {{ver}} do app da TV está pronta. A TV vai pedir a sua confirmação; no fim, escolha \"Abrir\".",
    updateBtn: "Atualizar", updateOnTv: "Confirme na TV e, no fim, escolha \"Abrir\"", updateFailed: "Não consegui abrir o instalador na TV",
    menuPlayer: "Player", menuOpening: "Lendo o menu do Stremio na TV…", menuAgain: "Tentar de novo",
    menuNote: "O menu do Stremio aparece na TV por um instante a cada troca, com o vídeo pausado. O Stremio não diz qual opção está em uso: a marca mostra a última escolha feita pelo celular.",
    menuNotFound: "Não achei esse menu na tela da TV. Deixe o vídeo aberto no Stremio e tente de novo.",
    menuChanged: "As opções mudaram na TV. Tente de novo.", menuBusy: "A TV ainda está no pedido anterior. Espere um instante.",
    menuNone: "Este vídeo não tem essa opção na TV.",
    menuOldTv: "Esta TV não deixa o app abrir esse menu: precisa do Android 12 ou mais novo.",
    permTitle: "Falta uma permissão na TV", permOpen: "Abrir na TV",
    needAccess: "Para mudar áudio, legenda e player, o app da TV precisa da Acessibilidade. Toque em **Abrir na TV** e, com o controle remoto, entre em **Stremio Controller TV** e ligue.",
    accessStuck: "A TV parou a Acessibilidade do app, mesmo mostrando ligada. Isso pode acontecer depois de uma atualização. Toque em **Abrir na TV** e, com o controle remoto, entre em **Stremio Controller TV**, desligue e ligue de novo.",
    needOverlay: "Para o celular abrir vídeos e acender a TV, ligue **Sobrepor a outros apps** para o **Stremio Controller TV**, com o controle remoto.",
    needInstall: "Para atualizar, a TV precisa deixar o **Stremio Controller TV** instalar apps. Ligue com o controle remoto e toque em Atualizar de novo.",
    permOnTv: "Abri na TV. Use o controle remoto.",
    permManual: "A TV não deixou abrir daqui. Na TV, abra o Stremio Controller TV e ligue por lá.",
    wakingTv: "Acordando a TV…", wakeFailed: "A TV não acendeu. Ligue pelo controle remoto e tente de novo.",
    pictureFix: "O Stremio voltou só com o som. Recarregando o vídeo…",
    pictureFailed: "O Stremio voltou sem imagem. Troque de player, ou saia do vídeo na TV e abra de novo.",
    openedDetail: "O Stremio não toca essa fonte direto: abri a página do título na TV", noStremio: "Não achei o Stremio na TV",
    accCurrent_tv: "Em uso", accRelogin_tv: "Entre de novo", accSwitching_tv: "Trocando de conta…",
    accHint_tv: "As contas ficam salvas só na TV, criptografadas. Trocar aqui não troca a conta do Stremio da TV: use a mesma nos dois.",
    accInvalid_tv: "A sessão dessa conta não vale mais: entre de novo", accForgetAsk_tv: "Sair de {{name}} nesta TV?",
    pairTitle_tv: "Parear com a TV",
    pairText_tv: "Na TV, abra o Stremio Controller TV e leia o QR code com a câmera do celular.",
    deniedTitle_tv: "QR code trocado na TV",
    deniedText_tv: "Este celular usa um QR code antigo. Na TV, abra o Stremio Controller TV e leia o código de novo.",
    lostText_tv: "Confira se a TV está ligada e se o celular está no mesmo Wi-Fi dela. Se estiver tudo certo, abra o Stremio Controller TV na TV e espere alguns segundos: algumas TVs fecham o app quando reiniciam. Se o endereço da TV mudou, leia o QR code de novo.",
    closedTitle_tv: "Falta uma permissão na TV",
    closedText_tv: "Na TV, ligue o **Acesso a notificações** para o **Stremio Controller TV**, com o controle remoto.",
    // Visual Cartaz
    brand: "Stremio Controle", navHome: "Início", navLib: "Biblioteca", navSearch: "Buscar",
    pairStep1: "No PC, clique no ícone do Stremio Controller, perto do relógio.", pairStep2: "Escolha **Mostrar QR code**.",
    pairStep3: "Toque no botão abaixo e aponte a câmera para o código.",
    pairHint: "Só precisa fazer isso uma vez. O celular e o PC têm que estar no mesmo Wi-Fi.",
    pairStep1_tv: "Na TV, abra o app **Stremio Controller TV**.", pairStep2_tv: "O QR code aparece na tela dele.",
    pairHint_tv: "Só precisa fazer isso uma vez. O celular e a TV têm que estar no mesmo Wi-Fi.",
    lostTitle: "Não achei o PC", lostTitle_tv: "Não achei a TV",
    lostTitleClosed: "O Stremio Controller está fechado no PC", lostTitleClosed_tv: "O app da TV está fechado",
    lostTitleOff: "O PC está desligado ou fora da rede", lostTitleOff_tv: "A TV está desligada ou fora da rede",
    lostCheck1Closed: "No PC, abra o Stremio Controller. Não precisa ler o QR code de novo.",
    lostCheck1Closed_tv: "Na TV, abra o Stremio Controller TV e espere alguns segundos. Não precisa ler o QR code de novo.",
    lostCheck1Off: "Ligue o PC. Não precisa ler o QR code de novo.",
    lostCheck1Off_tv: "Depois de muito tempo apagada, a TV se desliga de verdade e sai da rede. Ligue pelo controle remoto: esta página volta sozinha.",
    lostRetryIn: "Tento de novo sozinho em **{{s}}** s. Enquanto isso, confira:", lostRetrying: "Tentando de novo…",
    lostCheck1: "O PC está ligado e o Stremio Controller aberto (ícone perto do relógio).",
    lostCheck2: "O celular está no mesmo Wi-Fi do PC.", lostCheck3: "O endereço do PC não mudou. Se mudou, leia o QR code de novo.",
    lostCheck1_tv: "A TV está na tomada. Desligada há muito tempo, ela pode sair da rede: ligue pelo controle remoto. Se ela reiniciou, abra o Stremio Controller TV uma vez.",
    lostCheck2_tv: "O celular está no mesmo Wi-Fi da TV.", lostCheck3_tv: "O endereço da TV não mudou. Se mudou, leia o QR code de novo.",
    retryNow: "Tentar agora", waitTitle: "Conectando ao PC…", waitTitle_tv: "Conectando à TV…",
    closedTitle: "O Stremio está fechado no PC", closedText: "Abra o Stremio no PC, ou abra daqui com uma das contas.",
    openWith: "Abrir com {{name}}", openSub: "Abre o Stremio no PC", openingStremio: "Abrindo o Stremio no PC…",
    whereWatch: "Onde assistir", edit: "Editar", editDone: "Pronto",
    devHereOpen: "Conectado, com o Stremio aberto", devHereClosed: "Conectado, com o Stremio fechado", devHereOpen_tv: "Conectada",
    devHereWait: "Conectando", devOn: "Ligado. Tocar para usar", devChecking: "Procurando",
    devName: "Nome de {{name}}", devClose: "Fechar o Stremio no PC", devClose_tv: "Sair do Stremio na TV",
    devCloseAsk: "Fechar o Stremio no PC? Se tiver um vídeo tocando, ele para.", devCloseAsk_tv: "Sair do Stremio na TV? Se tiver um vídeo tocando, ele para.",
    devClosing: "Fechando o Stremio…", devClosing_tv: "Saindo do Stremio…", devClosed: "Stremio fechado no PC", devClosed_tv: "A TV saiu do Stremio",
    devCloseFailed: "Não consegui fechar o Stremio no PC", devCloseFailed_tv: "Não consegui sair do Stremio na TV",
    devUsing: "Usando", devSwitching: "Trocando de tela…", devAdd: "Adicionar outra tela pelo QR code",
    accTitle: "Contas do Stremio no PC", accTitle_tv: "Contas do Stremio na TV", accTap: "Tocar para trocar",
    accAddShort: "Adicionar", accAddSub: "Abre no PC", accAddSub_tv: "Pelo celular", accReloginShort: "Entrar de novo",
    accShortLogin: "Entrar", accLoading: "Carregando as contas",
    openCtl: "Abrir o controle", closeCtl: "Fechar o controle", playPause: "Tocar ou pausar", position: "Posição",
    back10: "Voltar 10 segundos", fwd10: "Avançar 10 segundos", volDown: "Diminuir volume", volUp: "Aumentar volume",
    fullscreen: "Tela cheia", speedShort: "Velocidade", nextShort: "Próximo", hdrOn: "ligado", hdrOff: "desligado",
    searchPh: "Buscar filmes e séries", searchClear: "Limpar a busca", recentSearches: "Buscas recentes",
    searchingPc: "Buscando no Stremio do PC…", searchingPc_tv: "Buscando no Stremio da TV…",
    pausedOnPc: "Pausado no PC", pausedOnPc_tv: "Pausado na TV", skippedFwd: "Avançou 10 segundos", skippedBack: "Voltou 10 segundos",
    volumeN: "Volume {{n}}", pcConnected: "PC conectado", pcConnected_tv: "TV conectada", sortRecent: "Recentes", sortAz: "A a Z",
    resumeEp: "Retomar {{ep}}", resume: "Retomar", moreSources: "Ver mais {{n}} fontes", sources: "Fontes", epShort: "T{{s}} E{{e}}",
    speedN: "Velocidade {{n}}", fsOn: "Tela cheia no PC", fsOff: "Saiu da tela cheia no PC", nextOn: "Indo para o próximo",
    hdrOnMsg: "HDR ligado", hdrOffMsg: "HDR desligado", seekTo: "Foi para {{t}}", all: "Todos", durOf: "de {{t}}",
    watchedShort: "Assistido", accSwitched2: "Conta trocada", others: "Outros"
  },
  en: {
    connecting: "Connecting…", reconnecting: "Reconnecting…", connected: "Connected", disconnected: "Disconnected",
    pcNotFound: "PC not found", pcUpdating: "Updating the PC…", qrChanged: "QR code changed", notPaired: "Not paired",
    stremioClosed: "Stremio is closed", nothingPlaying: "Nothing playing", playingOnPc: "Playing on the PC", paused: "Paused",
    pickSomething: "Pick something to watch", openingOnPc: "Opening on the PC…", loadError: "Could not load",
    noEpisodes: "No episodes", extras: "Extras",
    playFailed: "Could not play: {{error}}", alreadyOpen: "{{name}} is already open",
    closeOtherFirst: "Close {{name}} on the PC first (only one Stremio opens at a time)",
    notConfigured: "Path for {{name}} is not set on the PC (config.json)", exeNotFound: "Could not find {{name}} on the PC",
    openFailed: "Could not open {{name}}", opening: "Opening {{name}} on the PC…",
    pairTitle: "Pair with the PC",
    pairText: "On the PC, click the Stremio Controller icon next to the clock, choose \"Mostrar QR code\" and scan the code with the phone camera.",
    deniedTitle: "QR code changed on the PC",
    deniedText: "This phone uses an old QR code. On the PC, click the Stremio Controller icon next to the clock, choose \"Mostrar QR code\" and scan it again.",
    lostText: "Check that the PC is on and Stremio Controller is running (icon next to the clock), that the phone is on the same Wi-Fi as the PC, and that the PC address didn't change: if it did, scan the QR code again.",
    updatedText: "The PC program was updated. It is coming back by itself, wait a few seconds.",
    scanQr: "Scan QR code",
    hdrSub: "Windows, on the Stremio monitor", hdrFailed: "Could not change HDR: {{error}}",
    xplayerNext: "Applies from the next video", xplayerFailed: "Could not change the player: {{error}}",
    accounts: "Accounts", accAdd: "Add account", accCurrent: "Open on the PC", accRelogin: "Log in again in Stremio",
    accHint: "Accounts are saved only on the PC, encrypted. \"Add account\" opens the Stremio login screen on the PC.",
    accSwitching: "Switching account on the PC…", accSwitched: "Account switched: {{name}}",
    accInvalid: "This account's session is no longer valid: log in again in Stremio, on the PC",
    accSwitchFailed: "Could not switch: {{error}}", accAddHint: "Log in with the other account in Stremio, on the PC. It is saved here automatically.",
    devices: "Devices",
    devHint: "To add one, scan the other device's QR code. The list is saved only on this phone.",
    devOff_PC: "Off or not on the network", devOff_TV: "Off or not on the network",
    devClosedApp_PC: "On, but Stremio Controller is closed", devClosedApp_TV: "On, but the app is closed",
    devAskOff_PC: "{{name}} did not answer. Check that it is on and on the same network as the phone. No need to scan the QR code again.\n\nOpen anyway?",
    devAskOff_TV: "{{name}} did not answer. After a long time off, the TV shuts down for real and leaves the network: turn it on with the remote. No need to scan the QR code again.\n\nOpen anyway?",
    devAskClosed_PC: "Stremio Controller is closed on the PC. Open it there and try again. No need to scan the QR code again.\n\nOpen anyway?",
    devAskClosed_TV: "The TV app is closed. On the TV, open Stremio Controller TV and wait a few seconds. No need to scan the QR code again.\n\nOpen anyway?",
    devForgetAsk: "Remove {{name}} from this phone's list?",
    accForget: "Forget", accForgetAsk: "Forget {{name}} on this PC?", accNone: "No saved accounts yet",
    PLAYBACK_SPEED: "Playback speed", Board: "Board", Library: "Library", SEARCH: "search", STREMIO_TV_REMOTE: "Remote",
    BOARD_CONTINUE_WATCHING: "Continue watching", BOARD_CONTINUE_WATCHING_EMPTY: "Empty Continue Watching",
    LIBRARY_EMPTY: "Empty Library", SEARCH_NO_RESULTS: "No results were found", TYPE_movie: "Movie", TYPE_series: "Series",
    TYPE_channel: "Channel", TYPE_tv: "TV channel", CATALOG_com_linvo_cinemeta_top: "Popular",
    CATALOG_com_linvo_cinemeta_year: "New", CATALOG_com_linvo_cinemeta_imdbRating: "Featured",
    WATCHED: "Watched", UPCOMING: "Upcoming", SEASON_NUMBER: "Season {{season}}", SEASONS: "Seasons", EPISODE: "Episode",
    LIBRARY_RESUME: "Resume", BACK: "Back", NO_STREAMS_FROM_ADDONS: "No addons were able to provide streams.", BUTTON_SEE_ALL: "See All",
    ALL_ADDONS: "All", kind_movie: "Movie", kind_series: "Series",
    pcNotFound_tv: "TV not found", playingOnPc_tv: "Playing on the TV", openingOnPc_tv: "Opening on the TV…",
    login: "Log in to Stremio", loginTitle: "Log in to your Stremio account",
    loginText: "To see your addons, library and Continue watching here, log in with the same account used in Stremio on the TV. You type the password only on the Stremio website, on your phone.",
    loginOpenText: "The Stremio website opens on your phone. Log in and confirm the code. Then come back to this page.",
    loginCode: "Code: {{code}}", loginExpired: "The code expired. Try again.", loginFailed: "Could not log in: {{error}}",
    updateText: "Version {{ver}} of the TV app is ready. The TV will ask you to confirm; at the end, choose \"Open\".",
    updateBtn: "Update", updateOnTv: "Confirm on the TV and choose \"Open\" at the end", updateFailed: "Could not open the installer on the TV",
    menuPlayer: "Player", menuOpening: "Reading the Stremio menu on the TV…", menuAgain: "Try again",
    menuNote: "The Stremio menu shows up on the TV for a moment on each change, with the video paused. Stremio doesn't say which option is in use: the mark shows the last choice made on the phone.",
    menuNotFound: "Could not find that menu on the TV screen. Leave the video open in Stremio and try again.",
    menuChanged: "The options changed on the TV. Try again.", menuBusy: "The TV is still on the previous request. Wait a moment.",
    menuNone: "This video does not have that option on the TV.",
    menuOldTv: "This TV does not let the app open that menu: it needs Android 12 or newer.",
    permTitle: "A permission is missing on the TV", permOpen: "Open on the TV",
    needAccess: "To change audio, subtitles and player, the TV app needs Accessibility. Tap **Open on the TV** and, with the remote, go into **Stremio Controller TV** and turn it on.",
    accessStuck: "The TV stopped the app's Accessibility, even though it shows as on. This can happen after an update. Tap **Open on the TV** and, with the remote, go into **Stremio Controller TV** and turn it off and on again.",
    needOverlay: "For the phone to open videos and wake the TV, turn on **Display over other apps** for **Stremio Controller TV**, with the remote.",
    needInstall: "To update, the TV must let **Stremio Controller TV** install apps. Turn it on with the remote and tap Update again.",
    permOnTv: "Opened on the TV. Use the remote.",
    permManual: "The TV did not allow opening it from here. On the TV, open Stremio Controller TV and turn it on there.",
    wakingTv: "Waking the TV…", wakeFailed: "The TV did not turn on. Turn it on with the remote and try again.",
    pictureFix: "Stremio came back with sound only. Reloading the video…",
    pictureFailed: "Stremio came back without picture. Switch the player, or leave the video on the TV and open it again.",
    openedDetail: "Stremio can't play this source directly: I opened the title page on the TV", noStremio: "Could not find Stremio on the TV",
    accCurrent_tv: "In use", accRelogin_tv: "Log in again", accSwitching_tv: "Switching account…",
    accHint_tv: "Accounts are saved only on the TV, encrypted. Switching here does not switch the account in Stremio on the TV: use the same one in both.",
    accInvalid_tv: "This account's session is no longer valid: log in again", accForgetAsk_tv: "Log out of {{name}} on this TV?",
    pairTitle_tv: "Pair with the TV",
    pairText_tv: "On the TV, open Stremio Controller TV and scan the QR code with the phone camera.",
    deniedTitle_tv: "QR code changed on the TV",
    deniedText_tv: "This phone uses an old QR code. On the TV, open Stremio Controller TV and scan the code again.",
    lostText_tv: "Check that the TV is on and that the phone is on the same Wi-Fi. If so, open Stremio Controller TV on the TV and wait a few seconds: some TVs close the app when they restart. If the TV address changed, scan the QR code again.",
    closedTitle_tv: "A permission is missing on the TV",
    closedText_tv: "On the TV, turn on **Notification access** for **Stremio Controller TV**, with the remote.",
    brand: "Stremio Remote", navHome: "Home", navLib: "Library", navSearch: "Search",
    pairStep1: "On the PC, click the Stremio Controller icon next to the clock.", pairStep2: "Choose **Mostrar QR code**.",
    pairStep3: "Tap the button below and point the camera at the code.",
    pairHint: "You only need to do this once. The phone and the PC must be on the same Wi-Fi.",
    pairStep1_tv: "On the TV, open the **Stremio Controller TV** app.", pairStep2_tv: "The QR code shows up on its screen.",
    pairHint_tv: "You only need to do this once. The phone and the TV must be on the same Wi-Fi.",
    lostTitle: "Can't find the PC", lostTitle_tv: "Can't find the TV",
    lostTitleClosed: "Stremio Controller is closed on the PC", lostTitleClosed_tv: "The TV app is closed",
    lostTitleOff: "The PC is off or not on the network", lostTitleOff_tv: "The TV is off or not on the network",
    lostCheck1Closed: "On the PC, open Stremio Controller. No need to scan the QR code again.",
    lostCheck1Closed_tv: "On the TV, open Stremio Controller TV and wait a few seconds. No need to scan the QR code again.",
    lostCheck1Off: "Turn on the PC. No need to scan the QR code again.",
    lostCheck1Off_tv: "After a long time off, the TV shuts down for real and leaves the network. Turn it on with the remote: this page comes back by itself.",
    lostRetryIn: "Trying again by myself in **{{s}}** s. Meanwhile, check:", lostRetrying: "Trying again…",
    lostCheck1: "The PC is on and Stremio Controller is running (icon next to the clock).",
    lostCheck2: "The phone is on the same Wi-Fi as the PC.", lostCheck3: "The PC address didn't change. If it did, scan the QR code again.",
    lostCheck1_tv: "The TV is plugged in. After a long time off, it may leave the network: turn it on with the remote. If it restarted, open Stremio Controller TV once.",
    lostCheck2_tv: "The phone is on the same Wi-Fi as the TV.", lostCheck3_tv: "The TV address didn't change. If it did, scan the QR code again.",
    retryNow: "Try now", waitTitle: "Connecting to the PC…", waitTitle_tv: "Connecting to the TV…",
    closedTitle: "Stremio is closed on the PC", closedText: "Open Stremio on the PC, or open it from here with one of the accounts.",
    openWith: "Open with {{name}}", openSub: "Opens Stremio on the PC", openingStremio: "Opening Stremio on the PC…",
    whereWatch: "Where to watch", edit: "Edit", editDone: "Done",
    devHereOpen: "Connected, Stremio is open", devHereClosed: "Connected, Stremio is closed", devHereOpen_tv: "Connected",
    devHereWait: "Connecting", devOn: "On. Tap to use", devChecking: "Looking",
    devName: "Name of {{name}}", devClose: "Close Stremio on the PC", devClose_tv: "Exit Stremio on the TV",
    devCloseAsk: "Close Stremio on the PC? If a video is playing, it stops.", devCloseAsk_tv: "Exit Stremio on the TV? If a video is playing, it stops.",
    devClosing: "Closing Stremio…", devClosing_tv: "Exiting Stremio…", devClosed: "Stremio closed on the PC", devClosed_tv: "The TV left Stremio",
    devCloseFailed: "Could not close Stremio on the PC", devCloseFailed_tv: "Could not exit Stremio on the TV",
    devUsing: "In use", devSwitching: "Switching screen…", devAdd: "Add another screen with the QR code",
    accTitle: "Stremio accounts on the PC", accTitle_tv: "Stremio accounts on the TV", accTap: "Tap to switch",
    accAddShort: "Add", accAddSub: "Opens on the PC", accAddSub_tv: "From the phone", accReloginShort: "Log in again",
    accShortLogin: "Log in", accLoading: "Loading accounts",
    openCtl: "Open the remote", closeCtl: "Close the remote", playPause: "Play or pause", position: "Position",
    back10: "Back 10 seconds", fwd10: "Forward 10 seconds", volDown: "Volume down", volUp: "Volume up",
    fullscreen: "Full screen", speedShort: "Speed", nextShort: "Next", hdrOn: "on", hdrOff: "off",
    searchPh: "Search movies and series", searchClear: "Clear search", recentSearches: "Recent searches",
    searchingPc: "Searching Stremio on the PC…", searchingPc_tv: "Searching Stremio on the TV…",
    pausedOnPc: "Paused on the PC", pausedOnPc_tv: "Paused on the TV", skippedFwd: "Forward 10 seconds", skippedBack: "Back 10 seconds",
    volumeN: "Volume {{n}}", pcConnected: "PC connected", pcConnected_tv: "TV connected", sortRecent: "Recent", sortAz: "A to Z",
    resumeEp: "Resume {{ep}}", resume: "Resume", moreSources: "Show {{n}} more sources", sources: "Sources", epShort: "S{{s}} E{{e}}",
    speedN: "Speed {{n}}", fsOn: "Full screen on the PC", fsOff: "Left full screen on the PC", nextOn: "Going to the next one",
    hdrOnMsg: "HDR on", hdrOffMsg: "HDR off", seekTo: "Jumped to {{t}}", all: "All", durOf: "of {{t}}",
    watchedShort: "Watched", accSwitched2: "Account switched", others: "Other"
  }
};
const I18N_STORE = "strc-i18n";
let I18N = (() => { try { return JSON.parse(localStorage.getItem(I18N_STORE)) || null; } catch (err) { return null; } })() ||
  { lang: navigator.language || "en", dict: {} };
const ownTable = () => (/^(pt|por)/i.test(I18N.lang || "") ? OWN.pt : OWN.en);
// Texto: do Stremio (chave dele) ou deste controle (chave própria); {{var}} trocado por vars
function T(key, vars) {
  let s = (TV ? ownTable()[key + "_tv"] : undefined) ?? I18N.dict[key] ?? ownTable()[key] ?? OWN.en[key] ?? key;
  if (vars) for (const [k, v] of Object.entries(vars)) s = s.replaceAll(`{{${k}}}`, v);
  return s;
}
// Idioma válido para datas (o Stremio às vezes usa códigos como "eng")
function loc() {
  try { return new Intl.DateTimeFormat(I18N.lang).resolvedOptions().locale; } catch (err) { return undefined; }
}
const cap = (s) => (s ? s[0].toLocaleUpperCase() + s.slice(1) : s);
// **negrito** nos textos deste controle (o resto vira texto puro)
function rich(el, text) {
  el.replaceChildren(...String(text).split("**").map((part, i) => {
    if (!(i % 2)) return part;
    const b = document.createElement("strong");
    b.textContent = part;
    return b;
  }));
}
function applyI18n() {
  document.documentElement.lang = (I18N.lang || "en").replace(/^eng$/, "en");
  for (const el of document.querySelectorAll("[data-i18n]")) {
    if (el.hasAttribute("data-html")) rich(el, T(el.dataset.i18n));
    else el.textContent = cap(T(el.dataset.i18n));
  }
  for (const el of document.querySelectorAll("[data-i18n-ph]")) el.placeholder = cap(T(el.dataset.i18nPh));
  for (const el of document.querySelectorAll("[data-i18n-label]")) el.setAttribute("aria-label", cap(T(el.dataset.i18nLabel)));
  renderBar();
}
function onI18n(data) {
  if (!data || typeof data !== "object") return;
  I18N = { lang: String(data.lang || ""), dict: data.dict && typeof data.dict === "object" ? data.dict : {} };
  try { localStorage.setItem(I18N_STORE, JSON.stringify(I18N)); } catch (err) {}
  applyI18n();
  loaded.clear(); // listas com textos novos
  showTab(tab);
  render();
}

// ---------------------------------------------------------------------------------------------
// Pareamento
// ---------------------------------------------------------------------------------------------
function readKey() {
  const m = /[#&]k=([\w-]{40,})/.exec(location.hash);
  if (m) {
    try { localStorage.setItem(STORE, m[1]); } catch (err) {}
    addDevices(unpackDevices(/[#&]d=([\w-]+)/.exec(location.hash)?.[1]));
    history.replaceState(null, "", location.pathname + location.search);
    return m[1];
  }
  try { return localStorage.getItem(STORE) || ""; } catch (err) { return ""; }
}

// ---------------------------------------------------------------------------------------------
// Aparelhos (PC e TV): cada um serve a página no próprio endereço, e o navegador guarda os dados de
// cada endereço separados. Então a lista viaja junto: ao trocar de aparelho, vai depois do "#" (que o
// navegador não manda pela rede) e o outro junta com a dele. O leitor de QR (docs/) faz o mesmo.
// Cada item: k = chave, h = endereço, t = "pc" ou "tv", at = última vez usado, x = tirado da lista,
// n = nome dado pela pessoa ("" = o de fábrica) e na = quando foi dado.
// ---------------------------------------------------------------------------------------------
const DEV_STORE = "strc-devices";
const HOME = "https://brennergpcosta.github.io/Stremio-Controller/";
const LAN_HOST = /^(10|127|192\.168|169\.254|172\.(1[6-9]|2\d|3[01]))\.[\d.]+:\d+$/;
let devices = [];
try { devices = JSON.parse(localStorage.getItem(DEV_STORE)) || []; } catch (err) {}

// Junta outra lista com a daqui: mesma chave ou mesmo endereço é o mesmo aparelho, e vale o mais recente
function addDevices(list) {
  for (const d of Array.isArray(list) ? list : []) {
    if (!d || !/^[\w-]{40,}$/.test(d.k) || !LAN_HOST.test(d.h)) continue;
    const same = devices.filter((o) => o.k === d.k || o.h === d.h);
    const t = [d, ...same].map((o) => o.t).find((v) => v === "pc" || v === "tv") || "";
    // O nome tem data própria: usar um aparelho não desfaz o nome dado em outra página
    const name = [d, ...same.filter((o) => o.k === d.k || o.t === t)].filter((o) => o.na > 0).sort((a, b) => b.na - a.na)[0];
    const named = name && { n: String(name.n || "").slice(0, 24), na: Number(name.na) };
    const newer = same.find((o) => o.at >= (d.at || 0));
    if (newer) { Object.assign(newer, named); continue; }
    devices = [...devices.filter((o) => !same.includes(o)), { k: d.k, h: d.h, t, at: Number(d.at) || 0, ...(d.x && { x: 1 }), ...named }];
  }
  try { localStorage.setItem(DEV_STORE, JSON.stringify(devices)); } catch (err) {}
}
// O btoa só aceita letras simples: as outras (nomes com emoji) vão como \uXXXX
const packDevices = () => btoa(JSON.stringify(devices).replace(/[\u0080-\uffff]/g, (c) => "\\u" + c.charCodeAt(0).toString(16).padStart(4, "0"))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=/g, "");
function unpackDevices(text) {
  try { return JSON.parse(atob(text.replace(/-/g, "+").replace(/_/g, "/"))); } catch (err) { return []; }
}
const deviceKind = (d) => ({ pc: "PC", tv: "TV" })[d.t] || d.h;
const deviceLabel = (d) => d.n || deviceKind(d);

// ---------------------------------------------------------------------------------------------
// SHA-256 e HMAC em JS puro (em http na rede de casa o navegador não libera o crypto.subtle)
// ---------------------------------------------------------------------------------------------
const K256 = new Uint32Array([
  0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
  0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
  0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
  0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
  0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
  0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
  0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
  0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
]);
function sha256(bytes) {
  const l = bytes.length;
  const n = ((l + 9 + 63) >> 6) << 6;
  const m = new Uint8Array(n);
  m.set(bytes);
  m[l] = 0x80;
  const dv = new DataView(m.buffer);
  dv.setUint32(n - 4, l * 8);
  dv.setUint32(n - 8, Math.floor(l / 0x20000000));
  const h = new Uint32Array([0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19]);
  const w = new Uint32Array(64);
  const r = (x, k) => (x >>> k) | (x << (32 - k));
  for (let o = 0; o < n; o += 64) {
    for (let i = 0; i < 16; i++) w[i] = dv.getUint32(o + i * 4);
    for (let i = 16; i < 64; i++) {
      const s0 = r(w[i - 15], 7) ^ r(w[i - 15], 18) ^ (w[i - 15] >>> 3);
      const s1 = r(w[i - 2], 17) ^ r(w[i - 2], 19) ^ (w[i - 2] >>> 10);
      w[i] = (w[i - 16] + s0 + w[i - 7] + s1) | 0;
    }
    let [a, b, c, d, e, f, g, hh] = h;
    for (let i = 0; i < 64; i++) {
      const t1 = (hh + (r(e, 6) ^ r(e, 11) ^ r(e, 25)) + ((e & f) ^ (~e & g)) + K256[i] + w[i]) | 0;
      const t2 = ((r(a, 2) ^ r(a, 13) ^ r(a, 22)) + ((a & b) ^ (a & c) ^ (b & c))) | 0;
      hh = g; g = f; f = e; e = (d + t1) | 0; d = c; c = b; b = a; a = (t1 + t2) | 0;
    }
    h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e; h[5] += f; h[6] += g; h[7] += hh;
  }
  const out = new Uint8Array(32);
  const ov = new DataView(out.buffer);
  for (let i = 0; i < 8; i++) ov.setUint32(i * 4, h[i]);
  return out;
}
function hmacHex(keyStr, msgStr) {
  const enc = new TextEncoder();
  let key = enc.encode(keyStr);
  if (key.length > 64) key = sha256(key);
  const k = new Uint8Array(64);
  k.set(key);
  const msg = enc.encode(msgStr);
  const inner = new Uint8Array(64 + msg.length);
  const outer = new Uint8Array(64 + 32);
  for (let i = 0; i < 64; i++) { inner[i] = k[i] ^ 0x36; outer[i] = k[i] ^ 0x5c; }
  inner.set(msg, 64);
  outer.set(sha256(inner), 64);
  return Array.from(sha256(outer), (b) => b.toString(16).padStart(2, "0")).join("");
}

const deviceName = () => {
  const ua = navigator.userAgent;
  const m = /Android [\d.]+; ([^;)]+?)(?: Build|\))/.exec(ua);
  if (m && !/^K$/.test(m[1])) return m[1].trim();
  if (/iPhone/.test(ua)) return "iPhone";
  if (/Android/.test(ua)) return "Celular Android";
  return "Celular";
};

// ---------------------------------------------------------------------------------------------
// Conexão com o PC (WebSocket na rede de casa)
// ---------------------------------------------------------------------------------------------
let secret = "";
let ws = null;
let authed = false;
let everOn = false;   // já conectou alguma vez desde que a página abriu
let retryTimer = 0;
let retryAt = 0;
let fails = 0;
let denied = false;
let lastMsgAt = 0;
let pingTimer = 0;

// Estado da conexão: "on", "wait" ou "off", com a chave do texto (para trocar junto com o idioma)
let connKey = "connecting";
let connState = "wait";
function setConn(state, key) {
  connKey = key;
  connState = state;
  renderBar();
}

const connected = () => !!ws && ws.readyState === WebSocket.OPEN && authed;
const isLost = () => !connected() && fails > 3 && !pcUpdated && !denied;

function connect() {
  if (!secret || denied) return;
  if (ws && (ws.readyState === WebSocket.CONNECTING || ws.readyState === WebSocket.OPEN)) return;
  clearTimeout(retryTimer);
  retryAt = 0;
  setConn("wait", fails ? "reconnecting" : "connecting");
  const sock = new WebSocket(`ws://${location.host}/ws`);
  ws = sock;
  authed = false;
  const giveUp = setTimeout(() => { if (ws === sock && !authed) sock.close(); }, 8000);
  sock.onmessage = (e) => {
    if (ws !== sock) return;
    lastMsgAt = Date.now();
    let m;
    try { m = JSON.parse(e.data); } catch (err) { return; }
    if (m.t === "challenge") {
      sock.send(JSON.stringify({ c: "auth", mac: hmacHex(secret, m.nonce), name: deviceName() }));
      return;
    }
    if (m.t === "denied") { denied = true; showDenied(); return; }
    if (m.t === "ok") {
      clearTimeout(giveUp);
      authed = true;
      if (fails > 1 && everOn) toast(T("pcConnected"));
      fails = 0;
      everOn = true;
      addDevices([{ k: secret, h: location.host, t: TV ? "tv" : "pc", at: Date.now() }]);
      setConn("on", "connected");
      setUpdated(false);
      send({ c: "i18n", keys: STREMIO_KEYS });
      loaded.clear();
      showTab(tab);
      render();
      if (isOpen("telas")) openTelas();
      return;
    }
    onMessage(m);
  };
  sock.onclose = () => {
    clearTimeout(giveUp);
    if (ws !== sock) return;
    ws = null;
    const was = authed;
    authed = false;
    if (st.waking) { st.waking = false; wakingChanged(); }
    if (denied) { render(); return; }
    fails++;
    setConn(fails > 3 && !pcUpdated ? "off" : "wait", pcUpdated ? "pcUpdating" : fails > 3 ? "pcNotFound" : "reconnecting");
    scheduleRetry(was);
    render();
    if (isLost()) explainLost();
  };
}

// Sem o PC: tenta de novo em 1, 2, 4… até 15 s, enquanto a página estiver à vista
function scheduleRetry(soon) {
  clearTimeout(retryTimer);
  retryAt = 0;
  if (document.hidden) return;
  const s = soon ? 0.5 : Math.min(15, 2 ** Math.min(fails - 1, 4));
  retryAt = Date.now() + s * 1000;
  retryTimer = setTimeout(connect, s * 1000);
}

// A página ficou parada (celular trancado): confere a conexão com um ping; sem resposta, refaz
function check() {
  if (document.hidden) return;
  if (!connected()) { if (!ws) connect(); return; }
  if (Date.now() - lastMsgAt < 4000 || pingTimer) return;
  const sentAt = Date.now();
  send({ c: "ping" });
  pingTimer = setTimeout(() => {
    pingTimer = 0;
    if (lastMsgAt < sentAt && ws) ws.close();
  }, 2500);
}

function showDenied() {
  setConn("off", "qrChanged");
  render();
}

function send(obj) {
  if (connected()) { ws.send(JSON.stringify(obj)); return true; }
  connect();
  return false;
}

document.addEventListener("visibilitychange", () => { if (!document.hidden) check(); });
window.addEventListener("pageshow", check);
window.addEventListener("online", () => { fails = Math.min(fails, 1); check(); });
window.addEventListener("focus", check);
setInterval(check, 3000);

// "on", "closed" (o aparelho está ligado e recusa na hora, porque o programa está fechado) ou "off" (ninguém responde)
async function probe(host, ms = 2500) {
  const t0 = performance.now();
  try {
    await fetch(`http://${host}/manifest.webmanifest`, { mode: "no-cors", cache: "no-store", signal: AbortSignal.timeout(ms) });
    return "on";
  } catch (err) {
    return navigator.onLine && performance.now() - t0 < 1200 ? "closed" : "off";
  }
}

// O motivo, na tela "Não achei o PC"
async function explainLost() {
  const why = isLost() ? await probe(location.host) : "on";
  const end = { closed: "Closed", off: "Off" }[why] || "";
  for (const [id, key] of [["lostTitle", "lostTitle"], ["lostCheck1", "lostCheck1"]]) {
    $(id).dataset.i18n = key + end;
    $(id).textContent = T(key + end);
  }
}

// "Não achei o PC": conta os segundos até a próxima tentativa
function tickLost() {
  if ($("lostView").hidden) return;
  const trying = ws && ws.readyState === WebSocket.CONNECTING;
  const s = Math.max(1, Math.ceil((retryAt - Date.now()) / 1000));
  rich($("lostRetry"), trying || !retryAt ? T("lostRetrying") : T("lostRetryIn", { s }));
}
setInterval(tickLost, 250);
$("retryNow").addEventListener("click", () => {
  toast(T("lostRetrying"), { spin: true });
  clearTimeout(retryTimer);
  retryAt = 0;
  connect();
  tickLost();
});

$("tvUpdateBtn").addEventListener("click", () => send({ c: "update" }));

let pcUpdated = false;
function setUpdated(on) {
  pcUpdated = on;
  $("updNotice").hidden = !on;
}

// ---------------------------------------------------------------------------------------------
// Estado do PC
// ---------------------------------------------------------------------------------------------
let st = { stremio: null, player: null };
let stAt = 0;
let seeking = false;
let volDragging = false;
let volHoldUntil = 0;
let tab = "home";
const loaded = new Set(); // abas já carregadas nesta conexão
let lastQuery = "";
let toggledAt = 0;        // quando o celular mandou tocar/pausar (o aviso já saiu na hora)

const fmt = (s) => {
  s = Math.max(0, Math.floor(s || 0));
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60;
  return h ? `${h}:${String(m).padStart(2, "0")}:${String(x).padStart(2, "0")}` : `${m}:${String(x).padStart(2, "0")}`;
};
const setFill = (input) => input.style.setProperty("--p", `${(input.value - input.min) / (input.max - input.min) * 100}%`);
const safeImg = (u) => (typeof u === "string" && (/^https:\/\//.test(u) || (TV && /^\/poster\/\w+$/.test(u))) ? u : "");
const el = (tag, cls, text) => {
  const e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text !== undefined) e.textContent = text;
  return e;
};
const icon = (id, cls = "i") => {
  const s = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  s.setAttribute("class", cls);
  s.setAttribute("aria-hidden", "true");
  const u = document.createElementNS("http://www.w3.org/2000/svg", "use");
  u.setAttribute("href", `#${id}`);
  s.append(u);
  return s;
};

// Cartaz tipográfico: cada título tem sempre a mesma cor e a primeira letra grande ao fundo
const PALETTE = ["#8a2f56", "#0f6e6e", "#2757a8", "#b5532a", "#2c7a4b", "#6a3fa0", "#7d6010", "#1f5f8a", "#595f74"];
function posterColor(text) {
  let h = 7;
  for (const ch of String(text || "")) h = (h * 31 + ch.codePointAt(0)) >>> 0;
  return PALETTE[h % PALETTE.length];
}
function initial(name) {
  const w = String(name || "").trim().replace(/^(the|an?|o|os|as|um|uma|el|la|los|las|le|les|der|die|das)\s+(?=\S)/i, "");
  return ((w.match(/[\p{L}\p{N}]/u) || ["?"])[0]).toLocaleUpperCase();
}
// Tamanho do título pelo comprimento (as letras grandes não cabem em títulos longos)
const sizeClass = (text, m, s) => { const n = String(text || "").length; return n > s ? "s" : n > m ? "m" : ""; };
function imgEl(url, cls) {
  if (!url) return null;
  const im = new Image();
  im.alt = "";
  im.decoding = "async";
  im.loading = "lazy";
  if (cls) im.className = cls;
  im.onload = () => im.classList.add("ok");
  im.onerror = () => im.remove();
  im.src = url;
  return im;
}
// Troca a imagem de um <img> fixo, com o mesmo efeito de aparecer
function setImg(img, url) {
  url = url || "";
  if (img.dataset.src === url) return;
  img.dataset.src = url;
  img.classList.remove("ok");
  img.onload = () => img.classList.add("ok");
  img.onerror = () => img.classList.remove("ok");
  if (url) img.src = url; else img.removeAttribute("src");
}
// "2x4" (como o Stremio escreve) → "T2 E4"
const epText = (s, e) => T("epShort", { s, e });
const epFromInfo = (info) => { const m = /^(\d+)x(\d+)$/.exec(info || ""); return m ? epText(m[1], m[2]) : info || ""; };
// Título do player ("Série - 2x4 Episódio" no PC, "Título · Artista" na TV) → nome e linha de baixo
function splitTitle(t) {
  t = String(t || "").trim();
  const m = /^(.*?)[\s:(\-–]*\b(\d{1,2})x(\d{1,3})\b[\s:)\-–]*(.*)$/.exec(t);
  if (m && m[1].trim()) return { name: m[1].trim(), sub: [epText(m[2], m[3]), m[4].trim()].filter(Boolean).join(", ") };
  const i = t.indexOf(" · ");
  if (i > 0) return { name: t.slice(0, i), sub: t.slice(i + 3) };
  return { name: t, sub: "" };
}
const shortName = (email) => String(email || "").split("@")[0] || "Stremio";
const typeTitle = (type) => { const k = `TYPE_${type}_PL`; const s = T(k); return s !== k ? cap(s) : cap(T(`TYPE_${type}`)); };

// A conta aberta: no PC, trocar de conta mantém o mesmo perfil (a mesma instalação do Stremio) e só muda o e-mail
const accountOf = (s) => s.stremio ? `${s.stremio.profile}|${s.stremio.email || ""}` : "";

function onMessage(m) {
  switch (m.t) {
    case "pong": return;
    case "state": {
      const hadStremio = !!st.stremio;
      const oldAccount = accountOf(st);
      const old = st.player;
      const wasWaking = !!st.waking;
      st = m;
      stAt = performance.now();
      showVersion(m.ver);
      // O programa do PC foi atualizado: a página também (vem dele), então recarrega
      if (/^\d/.test(PAGE_VER) && m.ver && m.ver !== PAGE_VER) { location.reload(); return; }
      if (!!m.stremio !== hadStremio || accountOf(m) !== oldAccount) {
        loaded.clear();
        // Outra conta: nada da anterior fica na tela
        if (hadStremio && m.stremio) { clearLists(); toast(T("accSwitched2")); if (isOpen("telas")) closeLayer(); }
        if (m.stremio) showTab(tab);
        if (TV && loginFrom !== null && m.stremio?.login && m.stremio.profile !== loginFrom) $("loginSheet").close();
      }
      playerChanged(old, m.player);
      if (!!m.waking !== wasWaking) wakingChanged();
      render();
      return;
    }
    case "list": onList(m); return;
    case "board": onBoard(m); return;
    case "popts": onPopts(m.data); return;
    case "menu": onMenu(m); return;
    case "hdr": onHdr(m.data); return;
    case "xplayer": onXplayer(m.data); return;
    case "accounts": renderAccountsList(m.list); return;
    case "login": onLogin(m); return;
    case "catalog": onCatalog(m); return;
    case "meta": onMeta(m); return;
    case "streams": onStreams(m); return;
    case "toast": {
      stopOpening(false);
      clearBusy();
      if (PERMS[m.key]) { openPerm(m.key); return; }
      const note = [...document.querySelectorAll(".perm-note")].find((n) => n.offsetParent);
      if (note && m.key) { note.textContent = T(m.key, m.vars); return; }
      toast(m.key ? T(m.key, m.vars) : m.text);
      return;
    }
    case "i18n": onI18n(m.data); return;
    case "updated": setUpdated(true); render(); return;
    case "closed":
      toast(T(m.ok ? "devClosed" : "devCloseFailed"));
      if (m.ok && isOpen("telas")) closeLayer();
      return;
  }
}

// Permissão que falta na TV: o botão abre lá a tela de configurações dela, para só ligar com o controle remoto
const PERMS = { needAccess: "access", accessStuck: "access", needOverlay: "overlay", needInstall: "install" };
function permButton(what) {
  const b = el("button", "btn", T("permOpen"));
  const note = el("p", "hint perm-note"); // a resposta da TV: um aviso comum ficaria atrás da folha
  b.addEventListener("click", () => { note.textContent = ""; send({ c: "perm", what }); });
  const box = el("div");
  box.append(b, note);
  return box;
}
function permText(key) {
  const p = el("p", "lead");
  rich(p, T(key));
  return p;
}
function openPerm(key) {
  $("optSheet").dataset.kind = "perm";
  $("optTitle").textContent = T("permTitle");
  $("optBody").classList.remove("menu-busy");
  $("optBody").replaceChildren(permText(key), permButton(PERMS[key]));
  if (!$("optSheet").open) $("optSheet").showModal();
}

// A TV estava com a tela apagada e está acendendo para tocar
function wakingChanged() {
  if (!connected()) { if (toastText === T("wakingTv")) hideToast(); return; }
  if (st.waking) { toast(T("wakingTv"), { spin: true, hold: true }); return; }
  if (opening) { opening.at = performance.now(); toast(T("openingOnPc"), { spin: true, hold: true }); }
  else if (st.player && !st.player.paused) toast(T("playingOnPc"));
  else if (toastText === T("wakingTv")) hideToast(); // senão, o aviso novo já está lá
}

// Avisos de quando o vídeo muda sozinho no PC (pausado pelo teclado, outro vídeo, etc.)
function playerChanged(old, p) {
  if (opening && p && !st.waking) {
    const key = `${p.title}|${Math.round(p.duration || 0)}`;
    if (key !== opening.from || performance.now() - opening.at > 4000) { stopOpening(true); return; }
  }
  if (old && p && !!old.paused !== !!p.paused && performance.now() - toggledAt > 2500 && p.paused !== null && old.paused !== null) {
    toast(T(p.paused ? "pausedOnPc" : "playingOnPc"));
  }
}

function showVersion(ver) {
  if (typeof ver !== "string" || !/^[\d.]{1,20}$/.test(ver)) return;
  $("pcVer").textContent = `Stremio Controller${TV ? " TV" : ""} v${ver}`;
}

function render() {
  const s = st.stremio;
  const on = connected();
  const lost = isLost();
  const showMain = !denied && !lost && !!s && (on || everOn);
  $("deniedView").hidden = !denied;
  $("lostView").hidden = !lost;
  $("closedView").hidden = !on || !!s || denied;
  $("devClose").hidden = !on || !s;
  $("waitView").hidden = denied || lost || on || (everOn && !!s);
  $("mainView").hidden = !showMain;
  $("tabs").hidden = !showMain;
  $("bar").hidden = denied;
  document.body.classList.toggle("no-bar", denied);
  if (lost || denied) closeAllLayers();
  else if (!showMain && isOpen("detail")) closeAllLayers();
  renderClosed();
  const update = on && /^[\d.]{1,20}$/.test(st.update || "") ? st.update : "";
  $("tvUpdate").hidden = !update;
  if (update) $("tvUpdateText").textContent = T("updateText", { ver: update });
  tickLost();
  renderPlayer();
}

// Barra de baixo: o que toca (ou o estado da conexão), PC/TV e a conta
function renderBar() {
  const p = st.player;
  const s = st.stremio;
  const on = connected();
  const playing = !!p && !p.paused;
  $("bar").classList.toggle("playing", playing && on);
  const pt = splitTitle(p?.title);
  $("nowTitle").textContent = p && on ? pt.name || "…" : on || !isLost() ? T("nothingPlaying") : T("disconnected");
  $("nowSub").textContent = st.waking && on ? T("wakingTv") : opening ? T("openingOnPc")
    : p && on ? (pt.sub || (p.paused ? T("paused") : T("playingOnPc")))
    : !on ? T(connKey)
    : s ? T("pcConnected") : T("stremioClosed");
  const here = devices.find((d) => d.h === location.host);
  const name = here ? deviceLabel(here) : TV ? "TV" : "PC";
  $("devLabel").textContent = name;
  for (const led of [$("devLed"), $("ctlLed")]) led.dataset.state = on ? "on" : "wait";
  $("devBtn").setAttribute("aria-label", `${T("whereWatch")}: ${name}`);
  const av = $("accAv");
  const email = s?.email || "";
  const logged = !!s && (!TV || !!s.login);
  av.classList.toggle("off", !logged);
  av.textContent = logged ? initial(email || "S") : "?";
  $("accLabel").textContent = logged ? shortName(email) : TV && s ? T("accShortLogin") : T("accounts");
  $("accBtn").setAttribute("aria-label", `${T("accounts")}: ${logged ? email : "-"}`);
  for (const b of [$("btnPlay"), $("btnPlay2")]) {
    b.disabled = !on || !p;
    b.classList.toggle("has", !!p && on);
    b.classList.toggle("playing", playing);
  }
  $("btnPlay").classList.toggle("opening", !!opening);
  $("btnPlay").classList.toggle("lost", !on && connState === "off");
}

// Stremio fechado: um botão por conta (perfil) que dá para abrir no PC
let accountsKey = "";
function renderClosed() {
  const list = Array.isArray(st.accounts) ? st.accounts : [];
  const key = JSON.stringify(list) + I18N.lang;
  if (key === accountsKey) return;
  accountsKey = key;
  if (TV) { $("closedBtns").replaceChildren(permButton("notif")); return; }
  $("closedBtns").replaceChildren(...list.map((acc, i) => {
    const b = el("button", "open-acc");
    b.dataset.open = acc.p;
    const av = el("span", "av" + (i ? "" : " cream"), initial(acc.email || "S"));
    const tx = el("span", "tx");
    tx.append(el("b", "", T("openWith", { name: shortName(acc.email) })), el("span", "", T("openSub")));
    const go = el("span", "go" + (i ? " alt" : ""));
    go.append(icon("i-chev"), el("span", "spin"), icon("i-check", "i ok"));
    b.append(av, tx, go);
    return b;
  }));
}
$("closedView").addEventListener("click", (e) => {
  const b = e.target.closest("button[data-open]");
  if (!b || b.classList.contains("busy")) return;
  if (!send({ c: "open", p: b.dataset.open })) return; // o PC responde com o aviso
  b.classList.add("busy");
  toast(T("openingStremio"), { spin: true });
  setTimeout(() => b.classList.remove("busy"), 15000);
});

function renderPlayer() {
  const p = st.player;
  const has = !!p;
  renderBar();
  const pt = splitTitle(p?.title);
  const title = has ? pt.name || "…" : T("nothingPlaying");
  const ctl = $("ctl");
  ctl.style.setProperty("--pc", has ? posterColor(pt.name) : "#332d78");
  $("ctlLetter").textContent = has ? initial(pt.name) : "";
  const t = $("ctlTitle");
  if (t.textContent !== title) {
    t.textContent = title;
    t.className = "ctl-title " + sizeClass(title, 14, 30);
  }
  $("ctlSub").textContent = has ? pt.sub : T("pickSomething");
  $("ctlState").textContent = st.waking && connected() ? T("wakingTv") : opening ? T("openingOnPc") : !connected() ? T(connKey) : has ? T(p.paused ? "pausedOnPc" : "playingOnPc") : st.stremio ? T("nothingPlaying") : T("stremioClosed");
  ctl.classList.toggle("playing", has && !p.paused && connected());
  setImg($("ctlPoster"), has ? safeImg(p.poster) : "");
  for (const b of document.querySelectorAll(".controls .rb")) b.disabled = !has;
  $("seek").disabled = !has;
  if (TV && has) volFromTv(p);
  volEnable(has && (!TV || typeof p.volume === "number")); // na TV, null é volume fixo
  if (has && !volDragging && performance.now() > volHoldUntil && typeof p.volume === "number") volFromPc(p.volume);
  $("tDur").textContent = has && p.duration ? T("durOf", { t: fmt(p.duration) }) : "";
  $("btnFs").hidden = !has;
  $("btnFs").setAttribute("aria-pressed", String(has && !!p.fs));
  renderPopts();
  renderHdr();
  renderXplayer();
  drawArcs();
}

function curTime() {
  const p = st.player;
  if (!p) return 0;
  let t = p.time || 0;
  if (!p.paused) t += (performance.now() - stAt) / 1000;
  return Math.min(t, p.duration || t);
}

function frame() {
  tickTime();
  requestAnimationFrame(frame);
}

function tickTime() {
  const p = st.player;
  const seek = $("seek");
  if (p && !seeking) {
    const t = curTime();
    const txt = fmt(t);
    const cur = $("tCur");
    if (cur.textContent !== txt) { cur.textContent = txt; cur.classList.toggle("h", txt.length > 5); }
    seek.value = p.duration ? Math.round(t / p.duration * 1000) : 0;
    setFill(seek);
  } else if (!p) {
    $("tCur").textContent = "0:00";
    seek.value = 0;
    setFill(seek);
  }
}

// Anel em volta do play: quanto do vídeo já foi
function drawArcs() {
  const p = st.player;
  const k = p && p.duration ? Math.min(1, curTime() / p.duration) : 0;
  const d = `${Math.round(k * 1000)} 1000`;
  for (const a of [$("barArc"), $("ctlArc")]) { a.style.strokeDasharray = d; a.style.opacity = k > 0.002 ? "1" : "0"; }
}

// ---------------------------------------------------------------------------------------------
// Telas por cima (Detalhe, Onde assistir, Controle). O "voltar" do celular fecha a de cima.
// ---------------------------------------------------------------------------------------------
const layers = [];
const isOpen = (id) => layers.some((l) => l.id === id);
function openLayer(layer) {
  if (layers.includes(layer)) {
    if (layers[layers.length - 1] === layer) return;
    layers.splice(layers.indexOf(layer), 1); // já aberta por baixo: vem para cima
  } else history.pushState({ layer: layer.id }, "");
  layer.hidden = false;
  layer.classList.remove("out");
  layer.style.zIndex = String(layerZ(layer));
  layers.push(layer);
  syncLayers();
}
// O controle cobre a barra de baixo; Detalhe e Onde assistir ficam embaixo dela (a não ser por cima do controle)
const layerZ = (layer) => (layer.id === "ctl" || isOpen("ctl") ? 50 : 30) + layers.length;
function closeLayer() {
  if (layers.length) history.back();
}
function closeAllLayers() {
  if (!layers.length) return;
  const n = layers.length;
  while (layers.length) hideLayer(layers.pop());
  ignorePops += 1;
  history.go(-n);
  syncLayers();
}
// Fecha a de cima e abre outra no lugar dela (sem mexer no "voltar")
function swapLayer(next) {
  const top = layers.pop();
  if (top) hideLayer(top);
  history.replaceState({ layer: next.id }, "");
  next.hidden = false;
  next.classList.remove("out");
  next.style.zIndex = String(layerZ(next));
  layers.push(next);
  syncLayers();
}
let ignorePops = 0;
window.addEventListener("popstate", () => {
  if (ignorePops) { ignorePops--; return; }
  const top = layers.pop();
  if (!top) return;
  hideLayer(top);
  syncLayers();
});
function hideLayer(layer) {
  layer.classList.add("out");
  setTimeout(() => { if (!layers.includes(layer)) { layer.hidden = true; layer.classList.remove("out"); } }, 250);
  if (layer.id === "detail") { detail = null; streamsFor = ""; }
}
function syncLayers() {
  const top = layers[layers.length - 1];
  document.documentElement.classList.toggle("locked", layers.length > 0);
  document.documentElement.classList.toggle("ctl-open", top?.id === "ctl");
  const meta = document.querySelector('meta[name="theme-color"]');
  meta.content = top?.id === "ctl" ? getComputedStyle($("ctl")).getPropertyValue("--pc").trim() || "#1a173e" : "#1a173e";
}
for (const b of document.querySelectorAll("[data-close]")) b.addEventListener("click", closeLayer);

function openCtl() {
  openLayer($("ctl"));
  send({ c: "popts" });
  if (!TV) { send({ c: "hdr" }); send({ c: "xplayer" }); }
  syncLayers();
}
$("nowBtn").addEventListener("click", openCtl);

// ---------------------------------------------------------------------------------------------
// Seções e listas
// ---------------------------------------------------------------------------------------------
const tabScroll = {};
function showTab(name) {
  if (name === "ctl") { openCtl(); return; }
  if (name !== tab) { tabScroll[tab] = window.scrollY; }
  const changed = name !== tab;
  tab = name;
  for (const b of $("tabs").children) b.classList.toggle("on", b.dataset.tab === (name === "all" ? "home" : name));
  const login = needLogin();
  $("loginView").hidden = !login;
  for (const k of ["home", "all", "lib", "search"]) $(`pane-${k}`).hidden = k !== name || login;
  if (changed) window.scrollTo({ top: tabScroll[name] || 0 });
  if (!st.stremio || !connected() || login) return;
  if (name === "home" && !loaded.has("home")) {
    loaded.add("home");
    if (!$("homeRows").children.length) $("homeRows").replaceChildren(loadingEl());
    send({ c: "list", which: "cw" });
    send({ c: "board" });
  }
  if (name === "lib" && !loaded.has(name)) {
    loaded.add(name);
    if (!$("grid-lib").children.length) $("grid-lib").replaceChildren(...skeleton(2));
    send({ c: "list", which: name });
  }
  if (name === "search") { renderRecent(); if (!lastQuery && changed) setTimeout(() => $("searchInput").focus(), 50); }
}
// Na TV, os catálogos precisam da conta do Stremio; o controle não
const needLogin = () => TV && !!st.stremio && !st.stremio.login;
function clearLists() {
  cwItems = [];
  cwLoaded = false;
  boardSections = null;
  libItems = null;
  lastQuery = "";
  $("searchInput").value = "";
  $("searchClear").hidden = true;
  for (const id of ["homeRows", "grid-lib", "grid-search"]) $(id).replaceChildren();
  if (isOpen("detail")) closeAllLayers(); // episódios e progresso eram da conta anterior
  if (tab === "all") showTab("home");
}
$("tabs").addEventListener("click", (e) => {
  const b = e.target.closest("button[data-tab]");
  if (!b) return;
  if (b.dataset.tab === tab || (tab === "all" && b.dataset.tab === "home")) { window.scrollTo({ top: 0, behavior: "smooth" }); if (tab === "all") showTab("home"); return; }
  showTab(b.dataset.tab);
});
$("allBack").addEventListener("click", () => showTab("home"));

function loadingEl() {
  const d = el("div", "loading");
  d.setAttribute("aria-hidden", "true");
  d.append(el("span", "dots"));
  d.firstChild.append(el("i"), el("i"), el("i"));
  return d;
}
function emptyEl(text) { return el("div", "empty", text); }
function skeleton(rows) {
  return Array.from({ length: rows }, () => { const r = el("div", "sk-row"); r.append(el("span", "sk"), el("span", "sk"), el("span", "sk")); return r; });
}

function cardEl(it, i = 0) {
  const b = el("button", "card");
  b.style.animationDelay = `${Math.min(i, 18) * 30}ms`;
  b.style.setProperty("--pc", posterColor(it.name));
  const box = el("span", "poster");
  box.append(el("span", "hl", initial(it.name)), el("b", "", it.name || ""));
  const img = imgEl(safeImg(it.poster));
  if (img) box.append(img);
  if (it.progress > 0) {
    const bar = el("span", "bar-p");
    const fill = el("u");
    fill.style.width = `${Math.min(100, it.progress)}%`;
    bar.append(fill);
    box.append(bar);
  }
  if (it.badge) box.append(el("span", "badge", String(it.badge)));
  b.append(box, el("span", "name", it.name || ""));
  const info = epFromInfo(it.info);
  if (info) b.append(el("span", "info", info));
  b.setAttribute("aria-label", [it.name, info].filter(Boolean).join(", "));
  b.addEventListener("click", () => openDetail(it));
  return b;
}

// Continuar assistindo: cartaz largo, com a capa à direita
function heroEl(it, i) {
  const b = el("button", "hero");
  b.style.setProperty("--pc", posterColor(it.name));
  b.style.animationDelay = `${Math.min(i, 4) * 80}ms`;
  b.append(el("span", "hl", initial(it.name)));
  const img = imgEl(safeImg(it.poster));
  if (img) b.append(img);
  b.append(el("b", sizeClass(it.name, 12, 22), it.name || ""));
  const sub = epFromInfo(it.info);
  if (sub) b.append(el("span", "sub", sub));
  const go = el("span", "hero-go");
  go.append(icon("s-play", "ico"));
  b.append(go);
  if (it.progress > 0) {
    const bar = el("span", "bar-p");
    const fill = el("u");
    fill.style.width = `${Math.min(100, it.progress)}%`;
    bar.append(fill);
    b.append(bar);
  }
  b.setAttribute("aria-label", [it.name, sub].filter(Boolean).join(", "));
  b.addEventListener("click", () => openDetail(it, true));
  return b;
}

let libItems = null;
let libType = "";
let libSort = "recent";
function onList(m) {
  // Lista que chegou sozinha antes da resposta do pedido feito ao trocar de conta: pode ser da conta anterior
  if (m.which === "cw" && m.auto && !cwLoaded) return;
  if (m.which === "cw") { cwItems = m.items || []; cwLoaded = true; renderHome(); if (allView?.kind === "cw") renderAllCw(); return; }
  if (m.which === "lib") {
    libItems = m.items || [];
    if (m.error && !libItems.length) { $("grid-lib").replaceChildren(emptyEl(`${T("loadError")}: ${m.error}`)); return; }
    renderLib();
    return;
  }
  if (m.which === "search") { onSearch(m); return; }
}

function renderLib() {
  for (const b of $("libChips").children) b.setAttribute("aria-pressed", String(b.dataset.type === libType));
  $("libSortText").textContent = T(libSort === "az" ? "sortAz" : "sortRecent");
  $("libSort").classList.toggle("az", libSort === "az");
  if (!libItems) return;
  let items = libItems.filter((it) => !libType || it.type === libType);
  if (libSort === "az") items = [...items].sort((a, b) => String(a.name).localeCompare(String(b.name), loc()));
  $("grid-lib").replaceChildren(...(items.length ? items.map(cardEl) : [emptyEl(T("LIBRARY_EMPTY"))]));
}
$("libChips").addEventListener("click", (e) => {
  const b = e.target.closest("button[data-type]");
  if (!b) return;
  libType = b.dataset.type;
  renderLib();
});
$("libSort").addEventListener("click", () => { libSort = libSort === "az" ? "recent" : "az"; renderLib(); });
function labelLibChips() {
  for (const b of $("libChips").children) b.textContent = b.dataset.type ? typeTitle(b.dataset.type) : T("all");
}

// ---------------------------------------------------------------------------------------------
// Início como o Board do Stremio: Continuar assistindo e as seções do board, na mesma ordem, em
// carrosséis; "Ver tudo" abre a grade completa (com mais páginas ao rolar)
// ---------------------------------------------------------------------------------------------
let cwItems = [];
let cwLoaded = false;
let boardSections = null; // null: carregando
let allView = null;       // { kind: "cw" } ou { kind: "catalog", key, skip, done, loading }

function rowSection(title, items, onSeeAll, emptyText, make = cardEl) {
  const sec = el("section", "home-sec");
  const head = el("div", "home-head");
  head.append(el("h3", "", title));
  if (onSeeAll && items.length) {
    const b = el("button", "see-all", cap(T("BUTTON_SEE_ALL")));
    b.addEventListener("click", onSeeAll);
    head.append(b);
  }
  const row = el("div", "carousel");
  if (items.length) row.append(...items.slice(0, 20).map(make));
  else row.append(emptyText ? emptyEl(emptyText) : loadingEl());
  sec.append(head, row);
  return sec;
}

function renderHome() {
  const rows = [];
  rows.push(rowSection(cap(T("BOARD_CONTINUE_WATCHING")), cwItems, () => openAll({ kind: "cw", title: cap(T("BOARD_CONTINUE_WATCHING")) }),
    cwLoaded ? T("BOARD_CONTINUE_WATCHING_EMPTY") : "", heroEl));
  if (boardSections === null) rows.push(loadingEl());
  else for (const s of boardSections) {
    rows.push(rowSection(s.title, s.items || [], () => openAll({ kind: "catalog", key: s.key, title: s.title, first: s.items || [] }), T("SEARCH_NO_RESULTS")));
  }
  // Guarda a posição de rolagem de cada carrossel
  const old = [...$("homeRows").querySelectorAll(".carousel")].map((c) => c.scrollLeft);
  $("homeRows").replaceChildren(...rows);
  [...$("homeRows").querySelectorAll(".carousel")].forEach((c, i) => { if (old[i]) c.scrollLeft = old[i]; });
}

function onBoard(m) {
  boardSections = Array.isArray(m.sections) ? m.sections : [];
  // A TV manda as partes do título; o PC já manda pronto, traduzido pelo Stremio
  const tr = (key, name) => { const s = T(key); return s === key ? cap(name) : s; };
  const id = (s) => String(s).replace(/[^\w]/g, "_");
  for (const s of boardSections) s.title ??= `${tr(`CATALOG_${id(s.addon)}_${id(s.catalog)}`, s.name)} - ${tr(`TYPE_${s.type}`, s.type)}`;
  if (m.error && !boardSections.length) toast(`${T("loadError")}: ${m.error}`);
  renderHome();
}

function openAll(v) {
  allView = { ...v, skip: 0, done: false, loading: false };
  $("allTitle").textContent = v.title;
  $("grid-all").replaceChildren();
  tabScroll.all = 0;
  showTab("all");
  window.scrollTo({ top: 0 });
  if (v.kind === "cw") { renderAllCw(); return; }
  loadMore();
}

function renderAllCw() {
  $("grid-all").replaceChildren(...(cwItems.length ? cwItems.map(cardEl) : [emptyEl(T("BOARD_CONTINUE_WATCHING_EMPTY"))]));
  $("allMore").replaceChildren();
}

function loadMore() {
  const v = allView;
  if (!v || v.kind !== "catalog" || v.done || v.loading || tab !== "all") return;
  v.loading = true;
  $("allMore").replaceChildren(v.skip ? loadingEl() : "", ...(v.skip ? [] : skeleton(2)));
  send({ c: "catalog", key: v.key, skip: v.skip });
}

function onCatalog(m) {
  const v = allView;
  if (!v || v.kind !== "catalog" || m.key !== v.key || m.skip !== v.skip) return;
  v.loading = false;
  const items = m.data?.items || [];
  if (m.error && !items.length) { v.done = true; $("allMore").replaceChildren(v.skip ? "" : emptyEl(`${T("loadError")}: ${m.error}`)); return; }
  // Alguns addons devolvem a mesma página de novo: para quando nada novo chega
  const seen = new Set([...$("grid-all").querySelectorAll(".card")].map((c) => c.dataset.id));
  const fresh = items.filter((it) => !seen.has(it.id));
  $("grid-all").append(...fresh.map((it, i) => { const c = cardEl(it, i); c.dataset.id = it.id; return c; }));
  v.skip += items.length;
  if (!fresh.length || !m.data?.more) v.done = true;
  $("allMore").replaceChildren();
  if (!$("grid-all").children.length) $("grid-all").replaceChildren(emptyEl(T("SEARCH_NO_RESULTS")));
}

// Mais páginas ao chegar perto do fim da grade
const moreObs = new IntersectionObserver((es) => { if (es.some((e) => e.isIntersecting)) loadMore(); }, { rootMargin: "600px" });
moreObs.observe($("allMore"));
window.addEventListener("scroll", () => {
  if (tab === "all" && window.innerHeight + window.scrollY > document.body.scrollHeight - 800) loadMore();
}, { passive: true });

// ---------------------------------------------------------------------------------------------
// Buscar: enquanto digita (espera uma pausa curta), com as buscas recentes guardadas só aqui
// ---------------------------------------------------------------------------------------------
const RECENT_STORE = "strc-recent";
let searchTimer = 0;
let searching = false;
const recentList = () => { try { return JSON.parse(localStorage.getItem(RECENT_STORE)) || []; } catch (err) { return []; } };
function remember(q) {
  const list = [q, ...recentList().filter((x) => x.toLocaleLowerCase() !== q.toLocaleLowerCase())].slice(0, 6);
  try { localStorage.setItem(RECENT_STORE, JSON.stringify(list)); } catch (err) {}
}
function renderRecent() {
  const show = !$("searchInput").value.trim();
  const list = show ? recentList() : [];
  if (!list.length) { $("searchRecent").replaceChildren(); return; }
  const box = el("div", "recent");
  box.append(el("h2", "sec-h", T("recentSearches")));
  box.firstChild.style.padding = "0 0 10px";
  for (const q of list) {
    const b = el("button", "rc");
    b.append(icon("i-clock"), el("span", "", q));
    b.addEventListener("click", () => { $("searchInput").value = q; $("searchClear").hidden = false; runSearch(); });
    box.append(b);
  }
  $("searchRecent").replaceChildren(box);
}
function runSearch() {
  clearTimeout(searchTimer);
  const q = $("searchInput").value.trim();
  if (q === lastQuery) return;
  lastQuery = q;
  renderRecent();
  if (q.length < 2) { setSearching(false); $("grid-search").replaceChildren(); return; }
  setSearching(true);
  $("grid-search").replaceChildren(el("p", "search-note", T("searchingPc")), ...skeleton(2));
  send({ c: "search", q });
}
function setSearching(on) {
  searching = on;
  $("searchForm").classList.toggle("loading", on);
}
function onSearch(m) {
  if (m.q !== lastQuery) return;
  setSearching(false);
  const items = m.items || [];
  if (m.error && !items.length) { $("grid-search").replaceChildren(emptyEl(`${T("loadError")}: ${m.error}`)); return; }
  if (!items.length) { $("grid-search").replaceChildren(emptyEl(T("SEARCH_NO_RESULTS"))); return; }
  remember(m.q);
  // Separados por tipo, como no Stremio (séries e filmes)
  const order = ["series", "movie"];
  const types = [...new Set(items.map((it) => it.type))].sort((a, b) => ((order.indexOf(a) + 1) || 9) - ((order.indexOf(b) + 1) || 9));
  const out = [];
  types.forEach((type, k) => {
    out.push(el("h2", "sec-h" + (k ? " gap" : ""), typeTitle(type)));
    const grid = el("div", "grid");
    grid.append(...items.filter((it) => it.type === type).map((it, i) => cardEl({ ...it, info: (it.info || "").replace(/^(Filme|Série|Movie|Series) · /, "") }, i)));
    out.push(grid);
  });
  $("grid-search").replaceChildren(...out);
}
$("searchInput").addEventListener("input", () => {
  $("searchClear").hidden = !$("searchInput").value;
  clearTimeout(searchTimer);
  searchTimer = setTimeout(runSearch, 450);
  if (!$("searchInput").value.trim()) { lastQuery = ""; setSearching(false); $("grid-search").replaceChildren(); renderRecent(); }
});
$("searchForm").addEventListener("submit", (e) => {
  e.preventDefault();
  $("searchInput").blur();
  runSearch();
});
$("searchClear").addEventListener("click", () => {
  $("searchInput").value = "";
  $("searchClear").hidden = true;
  lastQuery = "";
  setSearching(false);
  $("grid-search").replaceChildren();
  renderRecent();
  $("searchInput").focus();
});

// ---------------------------------------------------------------------------------------------
// Detalhe: temporadas, episódios e fontes (abrem ali mesmo, embaixo do episódio)
// ---------------------------------------------------------------------------------------------
let detail = null; // { type, id, name, poster, videoId, meta, season, open }
let streamsFor = ""; // videoId das fontes mostradas

function paintHead(name, sub, poster) {
  const head = $("dHead");
  $("detail").style.setProperty("--pc", posterColor(name));
  head.style.setProperty("--pc", posterColor(name));
  $("dLetter").textContent = initial(name);
  const t = $("dTitle");
  t.textContent = name || "";
  t.className = "d-title " + sizeClass(name, 11, 20);
  $("dSub").textContent = sub || "";
  setImg($("dPoster"), safeImg(poster));
}

function openDetail(it, resume = false) {
  detail = { type: it.type, id: it.id, name: it.name, poster: it.poster, videoId: it.videoId || "", meta: null, season: null, open: "", resume };
  streamsFor = "";
  paintHead(it.name, cap(T(it.type === "movie" ? "kind_movie" : it.type === "series" ? "kind_series" : `TYPE_${it.type}`)), it.poster);
  $("dResume").hidden = true;
  $("dBody").replaceChildren(loadingEl());
  openLayer($("detail"));
  $("detail").scrollTop = 0;
  if (it.type === "movie") { renderMovie(); return; }
  send({ c: "meta", type: it.type, id: it.id });
}

function renderMovie() {
  const box = el("div", "movie-srcs");
  box.append(el("h2", "sec-h", T("sources")));
  const srcs = el("div", "srcs");
  box.append(srcs);
  $("dBody").replaceChildren(box);
  askStreams(detail.id, srcs);
}

function onMeta(m) {
  if (!detail || m.id !== detail.id) return;
  if (m.error || !m.meta) { $("dBody").replaceChildren(emptyEl(`${T("loadError")}${m.error ? ": " + m.error : ""}`)); return; }
  detail.meta = m.meta;
  const videos = m.meta.videos || [];
  const seasons = [...new Set(videos.map((v) => v.season))].sort((a, b) => (a === 0) - (b === 0) || a - b);
  const real = seasons.filter((s) => s > 0);
  const kind = cap(T(detail.type === "series" ? "kind_series" : "kind_movie"));
  const sub = [kind, m.meta.year, real.length > 1 ? `${real.length} ${T("SEASONS").toLocaleLowerCase()}` : ""].filter(Boolean).join(", ");
  paintHead(m.meta.name || detail.name, sub, m.meta.poster || detail.poster);
  const cur = videos.find((v) => v.id === detail.videoId);
  detail.season = cur ? cur.season : real[0] ?? seasons[0];
  if (cur) {
    $("dResumeText").textContent = T("resumeEp", { ep: epText(cur.season, cur.episode) });
    $("dResume").hidden = false;
  }
  if (cur && detail.resume) { detail.open = cur.id; }
  renderEpisodes();
  if (detail.open) $("dBody").querySelector(".ep.open")?.scrollIntoView({ block: "center" });
}
$("dResume").addEventListener("click", () => {
  if (!detail?.meta) return;
  const cur = (detail.meta.videos || []).find((v) => v.id === detail.videoId);
  if (!cur) return;
  detail.season = cur.season;
  detail.open = cur.id;
  renderEpisodes();
  $("dBody").querySelector(".ep.open")?.scrollIntoView({ behavior: "smooth", block: "center" });
});

function renderEpisodes() {
  const meta = detail.meta;
  const videos = meta.videos || [];
  const body = [];
  const seasons = [...new Set(videos.map((v) => v.season))].sort((a, b) => (a === 0) - (b === 0) || a - b);
  if (seasons.length > 1) {
    const bar = el("div", "seasons");
    bar.setAttribute("role", "tablist");
    for (const s of seasons) {
      const b = el("button", "", s === 0 ? T("extras") : T("SEASON_NUMBER", { season: s }));
      b.setAttribute("role", "tab");
      b.setAttribute("aria-selected", String(s === detail.season));
      b.classList.toggle("on", s === detail.season);
      b.addEventListener("click", () => { if (detail.season === s) return; detail.season = s; renderEpisodes(); });
      bar.append(b);
    }
    body.push(bar);
  }
  const eps = videos.filter((v) => v.season === detail.season).sort((a, b) => a.episode - b.episode);
  if (!eps.length) body.push(emptyEl(T("noEpisodes")));
  eps.forEach((v, i) => body.push(epEl(v, i)));
  $("dBody").replaceChildren(...body);
  $("dBody").querySelector(".seasons .on")?.scrollIntoView({ inline: "center", block: "nearest" });
}

// Episódio como no Stremio: número, título, data, ASSISTIDO e EM BREVE, e a barra do quanto já viu
function epEl(v, i) {
  const wrap = el("div", "ep" + (v.id === detail.open ? " open" : ""));
  const b = el("button", "er" + (v.id === detail.videoId ? " cur" : ""));
  b.style.animationDelay = `${Math.min(i, 12) * 25}ms`;
  b.setAttribute("aria-expanded", String(v.id === detail.open));
  b.append(el("span", "nu", String(v.episode)));
  const tx = el("span", "tx");
  tx.append(el("b", "", v.title || `${T("EPISODE")} ${v.episode}`));
  const line = el("span");
  const bits = [];
  if (v.released) {
    const d = new Date(v.released);
    if (!isNaN(d)) bits.push(d.toLocaleDateString(loc(), { day: "numeric", month: "short", year: "numeric" }));
  }
  line.append(bits.join(""));
  if (v.watched) { if (bits.length) line.append(". "); line.append(el("span", "tag", cap(T("WATCHED")))); }
  if (v.upcoming) { if (bits.length) line.append(". "); line.append(el("span", "tag", cap(T("UPCOMING")))); }
  tx.append(line);
  b.append(tx);
  if (v.watched && v.id !== detail.open) b.append(icon("i-check"));
  else b.append(icon("i-down", "i arrow"));
  wrap.append(b);
  if (v.progress > 0 && !v.upcoming) {
    const bar = el("span", "ep-bar");
    const fill = el("u");
    fill.style.width = `${Math.min(100, v.progress)}%`;
    bar.append(fill);
    wrap.append(bar);
  }
  if (v.id === detail.open) {
    const srcs = el("div", "srcs");
    wrap.append(srcs);
    if (streamsFor === v.id && streamBox) { streamBox = srcs; renderStreams(); } else askStreams(v.id, srcs);
  }
  b.addEventListener("click", () => {
    detail.open = detail.open === v.id ? "" : v.id;
    if (!detail.open) streamsFor = "";
    renderEpisodes();
    if (detail.open) setTimeout(() => wrap.isConnected || $("dBody").querySelector(".ep.open")?.scrollIntoView({ behavior: "smooth", block: "nearest" }), 60);
  });
  return wrap;
}

let streamGroups = new Map(); // addon → itens
let streamsPending = 0;
let streamFilter = "all";     // addon escolhido no filtro (como o seletor de addons do Stremio)
let streamBox = null;         // onde as fontes aparecem
let streamsAll = false;       // "Ver mais fontes"
const FIRST_SOURCES = 4;
function askStreams(videoId, box) {
  streamsFor = videoId;
  streamGroups = new Map();
  streamsPending = 1;
  streamFilter = "all";
  streamsAll = false;
  streamBox = box;
  box.replaceChildren(loadingEl());
  send({ c: "streams", type: detail.type, id: detail.id, videoId });
}

function onStreams(m) {
  if (!detail || m.videoId !== streamsFor) return;
  if (m.addon) streamGroups.set(String(m.key ?? m.addon), { name: m.addon, items: m.items || [] });
  streamsPending = m.pending || 0;
  renderStreams();
}

function renderStreams() {
  const box = streamBox;
  if (!box || !box.isConnected) return;
  const groups = [...streamGroups.entries()].sort((a, b) => (Number(a[0]) || 0) - (Number(b[0]) || 0)).filter((e) => e[1].items.length);
  const out = [];
  if (groups.length > 1) {
    // Filtro por addon: Todos ou um addon
    if (streamFilter !== "all" && !streamGroups.has(streamFilter)) streamFilter = "all";
    const chips = el("div", "chips");
    const chip = (key, text) => {
      const c = el("button", "chip", text);
      c.setAttribute("aria-pressed", String(streamFilter === key));
      c.addEventListener("click", () => { streamFilter = key; streamsAll = false; renderStreams(); });
      return c;
    };
    chips.append(chip("all", T("all")), ...groups.map(([k, g]) => chip(k, g.name)));
    out.push(chips);
  }
  const list = [];
  for (const [k, { name: addon, items }] of groups) {
    if (streamFilter !== "all" && k !== streamFilter) continue;
    for (const s of items) list.push({ s, addon });
  }
  const shown = streamsAll ? list : list.slice(0, FIRST_SOURCES);
  shown.forEach(({ s, addon }, i) => {
    const b = el("button", "src");
    b.dataset.sid = s.sid;
    if (s.sid === busySid) b.classList.add(opening ? "busy" : "done");
    b.style.animationDelay = `${Math.min(i, 8) * 30}ms`;
    const tx = el("span", "tx");
    tx.append(el("b", "", s.name || addon));
    if (s.title) tx.append(el("span", "", s.title));
    if (s.name && groups.length > 1) tx.append(el("i", "", addon));
    const go = el("span", "go");
    go.append(icon("s-play", "ico"), el("span", "spin"), icon("i-check", "i ok"));
    b.append(tx, go);
    b.addEventListener("click", () => playSource(s, b));
    out.push(b);
  });
  if (list.length > shown.length) {
    const more = el("button", "more-src", T("moreSources", { n: list.length - shown.length }));
    more.addEventListener("click", () => { streamsAll = true; renderStreams(); });
    out.push(more);
  }
  if (streamsPending) out.push(loadingEl());
  else if (!list.length) out.push(emptyEl(T("NO_STREAMS_FROM_ADDONS")));
  box.replaceChildren(...out);
}

// Tocar uma fonte: a bolinha gira até o vídeo abrir no PC, aí vira um "pronto" e o controle abre
let opening = null; // { at, from }
let busySid = "";
let openingTimer = 0;
function playSource(s, b) {
  if (opening) return;
  if (!send({ c: "play", sid: s.sid })) return;
  busySid = s.sid;
  b.classList.add("busy");
  const p = st.player;
  opening = { at: performance.now(), from: p ? `${p.title}|${Math.round(p.duration || 0)}` : "" };
  toast(T("openingOnPc"), { spin: true, hold: true });
  clearTimeout(openingTimer);
  openingTimer = setTimeout(() => stopOpening(false), 25000);
  renderPlayer();
}
function stopOpening(ok) {
  if (!opening) return;
  opening = null;
  clearTimeout(openingTimer);
  for (const b of document.querySelectorAll(".src.busy")) { b.classList.remove("busy"); if (ok) b.classList.add("done"); }
  if (!ok) busySid = "";
  if (ok) {
    toast(T("playingOnPc"));
    setTimeout(() => {
      busySid = "";
      if (layers[layers.length - 1]?.id === "detail") { swapLayer($("ctl")); openCtl(); } else if (!isOpen("ctl")) openCtl();
    }, 650);
  } else hideToast();
  renderPlayer();
}
function clearBusy() {
  for (const b of document.querySelectorAll(".busy")) b.classList.remove("busy");
}

// ---------------------------------------------------------------------------------------------
// Controle
// ---------------------------------------------------------------------------------------------
function togglePlay() {
  if (!st.player || !connected()) return;
  send({ c: "toggle" });
  toggledAt = performance.now();
  st.player.time = curTime();
  stAt = performance.now();
  st.player.paused = !st.player.paused;
  toast(T(st.player.paused ? "pausedOnPc" : "playingOnPc"));
  $("btnPlay").classList.remove("bump");
  void $("btnPlay").offsetWidth;
  $("btnPlay").classList.add("bump");
  if (navigator.vibrate) navigator.vibrate(8);
  renderPlayer();
}
$("btnPlay").addEventListener("click", togglePlay);
document.querySelector(".controls").addEventListener("click", (e) => {
  const b = e.target.closest("button[data-cmd]");
  if (!b || !st.player) return;
  const cmd = b.dataset.cmd;
  if (cmd === "toggle") { togglePlay(); return; }
  const by = cmd === "fwd" ? 10 : -10;
  if (!send({ c: "skip", by })) return;
  st.player.time = Math.max(0, curTime() + by);
  stAt = performance.now();
  b.style.setProperty("--k", by > 0 ? "30deg" : "-30deg");
  b.classList.remove("kick");
  void b.offsetWidth;
  b.classList.add("kick");
  toast(T(by > 0 ? "skippedFwd" : "skippedBack"));
});

const seek = $("seek");
seek.addEventListener("input", () => {
  seeking = true;
  setFill(seek);
  if (st.player) $("tCur").textContent = fmt(seek.value / 1000 * st.player.duration);
});
seek.addEventListener("change", () => {
  if (st.player?.duration) {
    const time = seek.value / 1000 * st.player.duration;
    send({ c: "seek", time });
    st.player.time = time;
    stAt = performance.now();
    toast(T("seekTo", { t: fmt(time) }));
  }
  seeking = false;
});
// ---------------------------------------------------------------------------------------------
// Volume: roda deitada (0 a 200, como o Stremio). Arrastar para os lados gira a roda; soltar com
// força deixa ela girar mais um pouco. Os botões - e + mudam de 5 em 5 (segurar repete).
// Na TV o volume é o da própria TV (0 ao máximo dela): passos de 1 e a roda para quando o dedo solta.
// Uma soundbar anda 1 ponto por vez: até ela chegar, aparece "volume de agora → volume pedido".
// ---------------------------------------------------------------------------------------------
const RIDGE_DEG = 12;      // graus entre ranhuras
let volMax = 200;
let volNow = null;         // na TV: o volume de verdade neste momento
const VOL_DEG = TV ? RIDGE_DEG : 2.2; // graus da roda por ponto de volume (na TV, uma ranhura)
const VOL_STEP = TV ? 1 : 5;
const wheel = $("volWheel");
const ridges = [];
for (let i = 0; i < 360 / RIDGE_DEG; i++) ridges.push($("volRidges").appendChild(document.createElement("i")));
let volVal = 100;          // volume mostrado (pode ter fração durante o arrasto)
let volShown = -1;
let volSent = -1;
let volTimer = 0;
let volAnim = 0;

function drawWheel() {
  const w = wheel.clientWidth || 200;
  const r = w / 2 - 2;
  const rot = volVal * VOL_DEG;
  for (let i = 0; i < ridges.length; i++) {
    let a = ((i * RIDGE_DEG - rot) % 360 + 540) % 360 - 180; // -180..180, 0 = de frente
    const el = ridges[i];
    if (Math.abs(a) >= 88) { el.style.opacity = "0"; continue; }
    const rad = a * Math.PI / 180;
    const c = Math.cos(rad);
    el.style.opacity = (0.2 + 0.8 * c).toFixed(3);
    el.style.transform = `translateX(${(Math.sin(rad) * r).toFixed(1)}px) scaleX(${Math.max(0.25, c).toFixed(3)})`;
  }
  // Ponto na face de cima: dá a volta junto com a roda
  const rad = rot * Math.PI / 180;
  const dot = $("volDot");
  dot.style.transform = `translate(${(Math.sin(rad) * (r - 14)).toFixed(1)}px, ${(Math.cos(rad) * 7).toFixed(1)}px)`;
  dot.style.opacity = (0.45 + 0.55 * (Math.cos(rad) + 1) / 2).toFixed(3);
  const n = Math.round(volVal);
  if (TV) $("volNum").textContent = volNow === null || volNow === n ? n : `${volNow} → ${n}`;
  if (n !== volShown) {
    volShown = n;
    if (!TV) $("volNum").textContent = n;
    $("volLevel").style.width = (n / volMax * 100) + "%";
    wheel.setAttribute("aria-valuenow", n);
  }
}

// Volume máximo e volume de agora da TV
function volFromTv(p) {
  if (p.volMax > 0 && p.volMax !== volMax) {
    volMax = p.volMax;
    volShown = -1;
    wheel.setAttribute("aria-valuemax", volMax);
  }
  volNow = p.volNow ?? null;
  drawWheel();
}

// Manda para o PC (no máximo a cada 120 ms durante o arrasto) e vibra a cada passo
function volSet(v, { now = false } = {}) {
  const before = Math.round(volVal);
  volVal = Math.max(0, Math.min(volMax, v));
  const n = Math.round(volVal);
  if (Math.floor(n / VOL_STEP) !== Math.floor(before / VOL_STEP) && navigator.vibrate) navigator.vibrate(4);
  drawWheel();
  volHoldUntil = performance.now() + 2500;
  if (!st.player) return;
  st.player.volume = n;
  const flush = () => { volTimer = 0; if (n !== volSent) { volSent = n; send({ c: "volume", level: n }); } };
  if (now) { clearTimeout(volTimer); flush(); volToast(n); } else if (!volTimer) volTimer = setTimeout(() => flush(), 120);
}

// Valor vindo do PC: gira até lá com animação curta
function volFromPc(v) {
  volSent = v;
  if (Math.round(volVal) === v) return;
  volTo(v, false);
}

function volTo(target, sendIt) {
  cancelAnimationFrame(volAnim);
  const from = volVal;
  const t0 = performance.now();
  if (sendIt) volSet(target, { now: true }); // manda já o valor final
  const step = (t) => {
    const k = Math.min(1, (t - t0) / 180);
    volVal = from + (target - from) * (1 - Math.pow(1 - k, 3));
    drawWheel();
    if (k < 1) volAnim = requestAnimationFrame(step);
  };
  volAnim = requestAnimationFrame(step);
}

function volEnable(on) {
  wheel.classList.toggle("off", !on);
  $("volDown").disabled = !on;
  $("volUp").disabled = !on;
}

// Arrastar
{
  let lastX = 0, lastT = 0, speed = 0, moved = 0, pid = null;
  const end = () => {
    if (pid === null) return;
    pid = null;
    wheel.classList.remove("drag");
    // Soltou com força: continua girando e vai parando
    if (!TV && Math.abs(speed) > 0.04 && moved > 6) {
      let v = Math.max(-0.12, Math.min(0.12, speed)) * 16; // no máximo uns 20 pontos a mais
      let prev = performance.now();
      const glide = (t) => {
        const dt = Math.min(48, t - prev);
        prev = t;
        v *= Math.pow(0.9, dt / 16);
        volSet(volVal + v * dt / 16);
        if (Math.abs(v) > 0.05 && volVal > 0 && volVal < volMax && !volDragging) volAnim = requestAnimationFrame(glide);
        else volSet(Math.round(volVal), { now: true });
      };
      volAnim = requestAnimationFrame(glide);
    } else volSet(Math.round(volVal), { now: true });
    volDragging = false;
  };
  wheel.addEventListener("pointerdown", (e) => {
    if (!st.player) return;
    cancelAnimationFrame(volAnim);
    pid = e.pointerId;
    lastX = e.clientX;
    lastT = performance.now();
    speed = 0;
    moved = 0;
    wheel.classList.add("drag");
    volDragging = true;
    try { wheel.setPointerCapture(pid); } catch (err) {}
  });
  wheel.addEventListener("pointermove", (e) => {
    if (e.pointerId !== pid) return;
    const dx = e.clientX - lastX;
    const t = performance.now();
    lastX = e.clientX;
    moved += Math.abs(dx);
    // A borda da roda anda junto com o dedo: dx pixels = dx / raio radianos
    const r = Math.max(40, wheel.clientWidth / 2);
    const dv = (dx / r) * (180 / Math.PI) / VOL_DEG;
    const dt = Math.max(1, t - lastT);
    lastT = t;
    speed = 0.7 * speed + 0.3 * (dv / dt);
    volSet(volVal + dv);
  });
  wheel.addEventListener("pointerup", (e) => {
    // Toque sem arrastar: metade esquerda diminui, direita aumenta
    if (e.pointerId === pid && moved < 6) {
      const b = wheel.getBoundingClientRect();
      pid = null;
      wheel.classList.remove("drag");
      volDragging = false;
      volStep(e.clientX < b.left + b.width / 2 ? -VOL_STEP : VOL_STEP);
      return;
    }
    end();
  });
  wheel.addEventListener("pointercancel", end);
  wheel.addEventListener("lostpointercapture", end);
  wheel.addEventListener("keydown", (e) => {
    const d = { ArrowLeft: -VOL_STEP, ArrowDown: -VOL_STEP, ArrowRight: VOL_STEP, ArrowUp: VOL_STEP }[e.key];
    if (d) { e.preventDefault(); volStep(d); }
  });
}

function volStep(d) {
  if (!st.player) return;
  const base = (d < 0 ? Math.ceil(volVal / VOL_STEP - 0.01) : Math.floor(volVal / VOL_STEP + 0.01)) * VOL_STEP;
  const target = Math.max(0, Math.min(volMax, base + d));
  if (navigator.vibrate) navigator.vibrate(6);
  volTo(target, true);
}

// Botões - e +: tocar muda 5; segurar repete
for (const [id, d] of [["volDown", -VOL_STEP], ["volUp", VOL_STEP]]) {
  const b = $(id);
  let hold = 0, rep = 0;
  const stop = () => { clearTimeout(hold); clearInterval(rep); };
  b.addEventListener("pointerdown", (e) => {
    if (b.disabled) return;
    e.preventDefault();
    volStep(d);
    stop();
    hold = setTimeout(() => { rep = setInterval(() => volStep(d), TV ? 220 : 110); }, 400);
  });
  for (const ev of ["pointerup", "pointerleave", "pointercancel"]) b.addEventListener(ev, stop);
  b.addEventListener("keydown", (e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); volStep(d); } });
}
new ResizeObserver(() => drawWheel()).observe(wheel);

// Aviso do volume, uma vez quando o valor para de mudar
let volToastTimer = 0;
function volToast(n) {
  clearTimeout(volToastTimer);
  volToastTimer = setTimeout(() => toast(T("volumeN", { n: TV && volNow !== null && volNow !== n ? `${volNow} → ${n}` : n })), 350);
}

$("btnFs").addEventListener("click", () => {
  if (!st.player) return;
  if (!send({ c: "fs", on: !st.player.fs })) return;
  st.player.fs = !st.player.fs;
  toast(T(st.player.fs ? "fsOn" : "fsOff"));
  renderPlayer();
});

// ---------------------------------------------------------------------------------------------
// Opções do player (as dos menus do player do Stremio): legendas, áudio, velocidade, atraso,
// tamanho e posição da legenda, escala da imagem e próximo episódio
// ---------------------------------------------------------------------------------------------
let popts = null;
let subLang = null; // idioma aberto na lista de legendas
const SPEEDS = [0.5, 1, 1.25, 1.5, 1.75, 2, 4]; // os mesmos atalhos do player do Stremio
const speedText = (s) => `${Math.round(s * 100) / 100}x`; // como o Stremio mostra (1x, 1.25x)
let speedDragging = false;
let speedHoldUntil = 0;
// Nome do idioma no idioma do Stremio (os addons usam códigos de 3 letras, como "eng" e "pob")
const LANG3 = { pob: "pt-BR", pb: "pt-BR", por: "pt", eng: "en", spa: "es", spn: "es", fre: "fr", fra: "fr", ger: "de", deu: "de", ita: "it", jpn: "ja", kor: "ko", chi: "zh", zho: "zh", rus: "ru", ara: "ar", dut: "nl", nld: "nl", pol: "pl", tur: "tr", swe: "sv", nor: "no", dan: "da", fin: "fi", gre: "el", ell: "el", heb: "he", hin: "hi", hun: "hu", cze: "cs", ces: "cs", rum: "ro", ron: "ro", ukr: "uk", vie: "vi", tha: "th", ind: "id", may: "ms", msa: "ms", bul: "bg", hrv: "hr", srp: "sr", slv: "sl", slo: "sk", slk: "sk", per: "fa", fas: "fa", cat: "ca", est: "et", lav: "lv", lit: "lt", ice: "is", isl: "is" };
const normLang = (code) => LANG3[String(code || "").toLowerCase()] || String(code || "").toLowerCase();
const langName = (code) => {
  if (!code) return "?";
  const c = LANG3[String(code).toLowerCase()] || code;
  try { return cap(new Intl.DisplayNames([loc() || "en"], { type: "language" }).of(c)); } catch (err) { return code; }
};
const numFmt = (n) => n.toLocaleString(loc());

function onPopts(o) {
  popts = o && typeof o === "object" ? o : null;
  renderPopts();
  if ($("optSheet").open) renderOptSheet();
}

function renderPopts() {
  const o = popts;
  const has = !!o && !!st.player;
  for (const id of ["btnSubs", "btnAudio", "btnSpeed", "btnScale", "btnNext"]) $(id).hidden = !has;
  for (const b of document.querySelectorAll("[data-menu]")) b.hidden = !st.player;
  if (!has) { if ($("speedSheet").open) $("speedSheet").close(); return; }
  const sel = o.subs[o.subSel];
  $("subsVal").textContent = sel ? langName(sel.lang) : T("SUBTITLES_DISABLED");
  $("btnSubs").disabled = !o.can.sub;
  const au = o.audio[o.audioSel];
  $("audioVal").textContent = au ? langName(au.lang) + (au.label ? " " + au.label : "") : "";
  $("btnAudio").disabled = !o.can.audio || o.audio.length < 2;
  $("scaleVal").textContent = o.scale || "";
  $("btnScale").hidden = !o.scale;
  $("btnNext").hidden = !o.next;
  if (o.next) $("nextVal").textContent = o.next.season != null ? epText(o.next.season, o.next.episode) : o.next.title || "";
  $("btnSpeed").hidden = !o.can.speed && !o.speed;
  $("btnSpeed").disabled = !o.can.speed;
  // Enquanto arrasta (ou logo depois), o valor do celular manda; depois, o do PC
  if (!speedDragging && performance.now() > speedHoldUntil) {
    $("speedSlider").value = o.speed;
    $("speedVal").textContent = speedText(o.speed);
    setFill($("speedSlider"));
  }
  $("speedChip").textContent = speedText(Number($("speedSlider").value));
  $("speedSlider").disabled = !o.can.speed;
  const shown = Number($("speedSlider").value);
  $("speeds").replaceChildren(...SPEEDS.map((s) => {
    const b = el("button", "chip", speedText(s));
    b.setAttribute("aria-pressed", String(Math.abs(s - shown) < 0.001));
    b.disabled = !o.can.speed;
    b.addEventListener("click", () => setSpeed(s));
    return b;
  }));
}

function setSpeed(s) {
  s = Math.round(Math.max(0.1, Math.min(4, s)) * 20) / 20;
  $("speedSlider").value = s;
  $("speedVal").textContent = speedText(s);
  setFill($("speedSlider"));
  speedHoldUntil = performance.now() + 2500;
  pset("speed", s);
}
let speedTimer = 0;
$("speedSlider").addEventListener("input", () => {
  speedDragging = true;
  const s = Number($("speedSlider").value);
  $("speedVal").textContent = speedText(s);
  setFill($("speedSlider"));
  for (const b of $("speeds").children) b.setAttribute("aria-pressed", String(b.textContent === speedText(s)));
  clearTimeout(speedTimer);
  speedTimer = setTimeout(() => pset("speed", s), 150);
});
$("speedSlider").addEventListener("change", () => {
  clearTimeout(speedTimer);
  speedDragging = false;
  setSpeed(Number($("speedSlider").value));
});
$("btnSpeed").addEventListener("click", () => { if (popts) { renderPopts(); $("speedSheet").showModal(); } });

function pset(what, value) {
  if (popts && what === "speed") { popts.speed = value; renderPopts(); }
  send({ c: "pset", what, value });
}

function openOpt(kind) {
  if (!popts) return;
  $("optSheet").dataset.kind = kind;
  const sel = popts.subs[popts.subSel];
  subLang = kind === "subs" ? (sel ? normLang(sel.lang) : null) : null;
  renderOptSheet();
  if (!$("optSheet").open) $("optSheet").showModal();
}

// Uma opção da lista, com a marca verde na escolhida
function optRow(text, sub, on, onTap, i = 0) {
  const b = el("button", "opt" + (on ? " on" : ""));
  b.style.animationDelay = `${Math.min(i, 10) * 20}ms`;
  b.setAttribute("aria-pressed", String(!!on));
  const tx = el("span", "tx");
  tx.append(el("b", "", text));
  if (sub) tx.append(el("span", "", sub));
  const mark = el("span", "mark");
  if (on) mark.append(icon("i-check"));
  b.append(tx, mark);
  b.addEventListener("click", onTap);
  return b;
}

function stepper(label, value, onMinus, onPlus) {
  const d = el("div", "stepper");
  const minus = el("button");
  minus.append(icon("i-minus"));
  minus.setAttribute("aria-label", `${label} -`);
  minus.addEventListener("click", onMinus);
  const plus = el("button");
  plus.append(icon("i-plus"));
  plus.setAttribute("aria-label", `${label} +`);
  plus.addEventListener("click", onPlus);
  d.append(el("span", "stepper-l", label), minus, el("span", "stepper-v", value), plus);
  return d;
}

function chipRow(items) {
  const chips = el("div", "chips opt-chips");
  for (const [text, on, onTap] of items) {
    const b = el("button", "chip", text);
    b.setAttribute("aria-pressed", String(!!on));
    b.addEventListener("click", onTap);
    chips.append(b);
  }
  return chips;
}

function renderOptSheet() {
  const o = popts;
  const kind = $("optSheet").dataset.kind;
  if (kind === "xplayer") { renderXplayerSheet(); return; }
  if (kind === "menu" || kind === "perm") return; // TV: só muda quando ela responde
  if (!o) { $("optSheet").close(); return; }
  const body = [];
  if (kind === "audio") {
    $("optTitle").textContent = cap(T("AUDIO"));
    o.audio.forEach((t, i) => body.push(optRow(langName(t.lang), t.label, t.i === o.audioSel, () => pset("audio", t.i), i)));
  } else {
    $("optTitle").textContent = cap(T("SUBTITLES"));
    // Como no menu do Stremio: idiomas, depois as variantes do idioma escolhido
    const langs = [...new Set(o.subs.map((s) => normLang(s.lang)))];
    if (o.subSel >= 0) {
      const set = el("div", "steppers");
      if (o.can.delay) set.append(stepper(cap(T("SUBSPICKER_DELAY")), numFmt(Math.round(o.delay / 10) / 100) + "s", () => pset("delay", o.delay - 250), () => pset("delay", o.delay + 250)));
      if (o.can.size) set.append(stepper(cap(T("SUBSPICKER_SIZE")), o.size + "%", () => pset("size", o.size - 25), () => pset("size", o.size + 25)));
      if (o.can.offset) set.append(stepper("↕", o.offset + "%", () => pset("offset", o.offset - 1), () => pset("offset", o.offset + 1)));
      if (set.children.length) body.push(set);
    }
    body.push(chipRow([[T("SUBTITLES_DISABLED"), o.subSel < 0, () => pset("sub", -1)],
      ...langs.map((l) => [langName(l), subLang === l, () => { subLang = l; renderOptSheet(); }])]));
    if (subLang !== null) {
      o.subs.filter((x) => normLang(x.lang) === subLang).forEach((s, i) => body.push(optRow(s.label || langName(s.lang), s.origin, s.i === o.subSel, () => pset("sub", s.i), i)));
    }
  }
  const scroll = $("optSheet").scrollTop;
  $("optBody").replaceChildren(...body);
  $("optSheet").scrollTop = scroll;
}

$("btnSubs").addEventListener("click", () => openOpt("subs"));
$("btnAudio").addEventListener("click", () => openOpt("audio"));
$("btnScale").addEventListener("click", () => pset("scale", 0));
$("btnNext").addEventListener("click", () => { pset("next", 0); toast(T("nextOn")); });
for (const id of ["optSheet", "speedSheet", "loginSheet"]) $(id).addEventListener("click", (e) => { if (e.target === $(id)) $(id).close(); });
// Com o controle aberto, as opções acompanham o que muda no PC
setInterval(() => {
  if (!isOpen("ctl") || !connected()) return;
  if (st.player) send({ c: "popts" });
  if (TV) return;
  send({ c: "hdr" });
  send({ c: "xplayer" });
}, 4000);

// ---------------------------------------------------------------------------------------------
// TV: áudio, legenda e player pelos menus do próprio Stremio. A TV abre o menu, lê ou aperta a opção e
// fecha, então só mexe nele quando a pessoa pede. O Stremio não diz qual opção está em uso.
// ---------------------------------------------------------------------------------------------
let menuWhat = "";
const menuTitle = (what) => cap(T({ subs: "SUBTITLES", audio: "AUDIO", player: "menuPlayer" }[what]));

function askMenu(msg) {
  if (!send({ what: menuWhat, ...msg })) return;
  $("optBody").classList.add("menu-busy");
}
for (const b of document.querySelectorAll("[data-menu]")) b.addEventListener("click", () => {
  menuWhat = b.dataset.menu;
  $("optSheet").dataset.kind = "menu";
  $("optTitle").textContent = menuTitle(menuWhat);
  const wait = el("p", "hint", T("menuOpening"));
  const dots = el("div", "dots center");
  dots.append(el("i"), el("i"), el("i"));
  $("optBody").replaceChildren(dots, wait);
  if (!$("optSheet").open) $("optSheet").showModal();
  askMenu({ c: "menu" });
});

function onMenu(m) {
  const value = document.querySelector(`[data-menu="${CSS.escape(String(m.what))}"] em`);
  const cols = Array.isArray(m.cols) ? m.cols : [];
  if (value && !m.error) value.textContent = cols.map((c) => c.find((o) => o.on)?.name).filter(Boolean).join(", ");
  if (!$("optSheet").open || $("optSheet").dataset.kind !== "menu" || m.what !== menuWhat) return;
  $("optBody").classList.remove("menu-busy");
  if (m.error) {
    const again = el("button", "btn", T("menuAgain"));
    again.addEventListener("click", () => askMenu({ c: "menu", fresh: true }));
    if (PERMS[m.error]) {
      again.classList.add("ghost");
      $("optBody").replaceChildren(permText(m.error), permButton(PERMS[m.error]), again);
    } else $("optBody").replaceChildren(el("p", "lead", T(m.error)), again);
    return;
  }
  const tap = (col, i, o) => () => askMenu({ c: "menuPick", col, i, key: [o.name, ...(o.parts || [])].join("|") });
  const body = [];
  const last = cols.length - 1;
  cols.forEach((list, col) => {
    if (col < last) body.push(chipRow(list.map((o, i) => [o.name, !!o.on, tap(col, i, o)]))); // idiomas, como no menu do Stremio
    else list.forEach((o, i) => body.push(optRow(o.name, (o.parts || []).join(", "), !!o.on, tap(col, i, o), i)));
  });
  body.push(el("p", "hint", T("menuNote")));
  const scroll = $("optSheet").scrollTop;
  $("optBody").replaceChildren(...body);
  $("optSheet").scrollTop = scroll;
}

// HDR do Windows (no monitor onde está o Stremio): liga e desliga, com o estado ao vivo
let hdr = null;
let hdrHoldUntil = 0;
function onHdr(d) {
  if (performance.now() < hdrHoldUntil) return;
  hdr = d && typeof d === "object" ? d : null;
  renderHdr();
}
function renderHdr() {
  $("hdrRow").hidden = !hdr || !hdr.supported || !st.stremio;
  if (!hdr) return;
  $("hdrRow").setAttribute("aria-pressed", String(!!hdr.on));
  $("hdrVal").textContent = T(hdr.on ? "hdrOn" : "hdrOff");
  $("hdrRow").title = T("hdrSub");
}
$("hdrRow").addEventListener("click", () => {
  if (!hdr) return;
  hdr.on = !hdr.on;
  renderHdr();
  hdrHoldUntil = performance.now() + 2500;
  if (send({ c: "hdrSet", on: hdr.on })) toast(T(hdr.on ? "hdrOnMsg" : "hdrOffMsg"));
});

// Player externo (Configurações do Stremio): as opções que o próprio Stremio oferece no PC.
// Funciona sem nada tocando; a escolha vale a partir do próximo vídeo aberto.
let xplayer = null;
let xplayerHoldUntil = 0;
function onXplayer(d) {
  if (performance.now() < xplayerHoldUntil) return;
  xplayer = d && typeof d === "object" && Array.isArray(d.opts) ? d : null;
  renderXplayer();
  if ($("optSheet").open && $("optSheet").dataset.kind === "xplayer") renderXplayerSheet();
}
function renderXplayer() {
  const x = xplayer;
  $("xplayerRow").hidden = !x || x.opts.length < 2 || !st.stremio;
  if (!x) return;
  $("xplayerTitle").textContent = cap(x.title || T("SETTINGS_PLAY_IN_EXTERNAL_PLAYER"));
  const cur = x.opts.find((o) => o.id === x.cur);
  $("xplayerVal").textContent = cur ? cur.name : String(x.cur ?? "");
}
function renderXplayerSheet() {
  const x = xplayer;
  if (!x) { $("optSheet").close(); return; }
  $("optTitle").textContent = cap(x.title || T("SETTINGS_PLAY_IN_EXTERNAL_PLAYER"));
  const body = x.opts.map((o, i) => optRow(o.name, "", o.id === x.cur, () => {
    x.cur = o.id;
    renderXplayer();
    renderXplayerSheet();
    xplayerHoldUntil = performance.now() + 2000;
    send({ c: "xplayerSet", id: o.id });
    toast(T("xplayerNext"));
  }, i));
  $("optBody").replaceChildren(el("p", "sheet-note", T("xplayerNext")), ...body);
}
$("xplayerRow").addEventListener("click", () => {
  if (!xplayer) return;
  $("optSheet").dataset.kind = "xplayer";
  renderXplayerSheet();
  if (!$("optSheet").open) $("optSheet").showModal();
});

// ---------------------------------------------------------------------------------------------
// Onde assistir: PC e TV deste celular, e as contas do Stremio salvas no PC (ou na TV). Tocar numa
// conta troca o Stremio para ela. As sessões ficam no PC (criptografadas); aqui só e-mail e foto.
// ---------------------------------------------------------------------------------------------
let devEditing = false;
let accEditing = false;
let accList = null;

function openTelas() {
  devEditing = false;
  accEditing = false;
  $("accTitle").textContent = T("accTitle");
  $("accHint").textContent = T("accHint");
  renderDevices();
  if (accList === null) $("accBody").replaceChildren(loadingEl());
  else renderAccountsList(accList);
  if (connected() && st.stremio) send({ c: "accounts" });
  $("accTitle").parentElement.hidden = !st.stremio;
  $("accBody").hidden = !st.stremio;
  $("accHint").hidden = !st.stremio;
  openLayer($("telas"));
}
for (const id of ["devBtn", "accBtn", "ctlDev"]) $(id).addEventListener("click", openTelas);


// Os textos sobre o outro aparelho: T() escolhe pelo que serve esta página
const aboutDevice = (key, d) => T(`${key}_${d.t === "tv" ? "TV" : "PC"}`, { name: deviceLabel(d) });

function renderDevices() {
  $("devEdit").textContent = T(devEditing ? "editDone" : "edit");
  const list = devices.filter((d) => !d.x);
  if (!list.some((d) => d.h === location.host)) list.push({ h: location.host, t: TV ? "tv" : "pc", k: secret });
  const dupe = (d) => list.filter((o) => deviceLabel(o) === deviceLabel(d)).length > 1;
  const rows = list.sort((a, b) => (b.h === location.host) - (a.h === location.host) || deviceLabel(a).localeCompare(deviceLabel(b))).map((d, i) => {
    const here = d.h === location.host;
    const b = el(devEditing ? "div" : "button", "dv" + (here ? " here" : "")); // editando, o nome vira um campo
    b.style.animationDelay = `${i * 70}ms`;
    const tx = el("span", "tx");
    tx.append(devEditing ? nameField(d) : el("span", "dn", deviceLabel(d)));
    const ds = el("span", "ds");
    const host = (d.n ? ` · ${deviceKind(d)}` : "") + (dupe(d) ? ` (${d.h.replace(/:\d+$/, "")})` : "");
    const dots = () => { const s = el("span", "dots"); s.append(el("i"), el("i"), el("i")); return s; };
    if (here) {
      const on = connected();
      ds.append((on ? T(st.stremio ? "devHereOpen" : "devHereClosed") : T("devHereWait")) + host);
      if (!on) ds.append(dots());
    } else { ds.append(T("devChecking") + host); ds.append(dots()); }
    tx.append(ds);
    b.append(tx);
    if (here) b.append(el("span", "use", T("devUsing")));
    else if (devEditing) {
      const x = el("span", "x-btn");
      x.setAttribute("role", "button");
      x.setAttribute("aria-label", T("accForget"));
      x.append(icon("i-x"));
      x.addEventListener("click", (e) => {
        e.stopPropagation();
        if (!confirm(T("devForgetAsk", { name: deviceLabel(d) }))) return;
        addDevices([{ ...d, at: Date.now(), x: 1 }]);
        renderDevices();
      });
      b.append(x);
    }
    if (!here) probe(d.h).then((is) => { if (b.isConnected) ds.replaceChildren((is === "on" ? T("devOn") : aboutDevice(is === "off" ? "devOff" : "devClosedApp", d)) + host); });
    if (!devEditing) b.addEventListener("click", () => {
      if (here) { closeLayer(); return; }
      ds.replaceChildren(T("devSwitching"));
      toast(T("devSwitching"), { spin: true });
      openDevice(d);
    });
    return b;
  });
  $("devBody").replaceChildren(...rows);
}
$("devEdit").addEventListener("click", () => { devEditing = !devEditing; renderDevices(); });

// Guarda a cada letra; vazio volta para "PC" ou "TV"
function nameField(d) {
  const f = el("input", "dn");
  f.value = d.n || "";
  f.placeholder = deviceKind(d);
  f.maxLength = 24;
  f.enterKeyHint = "done";
  f.autocomplete = "off";
  f.setAttribute("aria-label", T("devName", { name: deviceKind(d) }));
  f.addEventListener("input", () => {
    d.n = f.value.trim();
    addDevices([{ ...d, at: d.at || Date.now(), na: Date.now() }]);
  });
  f.addEventListener("keydown", (e) => { if (e.key === "Enter") $("devEdit").click(); });
  return f;
}

// Fecha o Stremio do PC ou sai do Stremio na TV (a resposta é a mensagem "closed")
$("devClose").addEventListener("click", () => {
  if (confirm(T("devCloseAsk")) && send({ c: "close" })) toast(T("devClosing"), { spin: true, hold: true });
});

// Confere antes de sair desta página: com o outro desligado, o navegador só mostraria um erro
async function openDevice(d) {
  let is = await probe(d.h);
  if (is === "off") is = await probe(d.h, 4000); // o Wi-Fi do celular às vezes demora a acordar
  if (is !== "on" && !confirm(aboutDevice(is === "off" ? "devAskOff" : "devAskClosed", d))) { renderDevices(); hideToast(); return; }
  location.href = `http://${d.h}/#k=${d.k}&d=${packDevices()}`;
}

function renderAccountsList(list) {
  accList = Array.isArray(list) ? list : [];
  $("accEdit").textContent = T(accEditing ? "editDone" : "edit");
  $("accEdit").hidden = !accList.length;
  const items = accList.map((acc, i) => {
    const b = el("button", "ac" + (acc.current ? " cur" : ""));
    b.style.animationDelay = `${i * 50}ms`;
    const av = el("span", "av" + (acc.current ? " cream" : ""), initial(acc.email || "S"));
    const url = safeImg(acc.avatar);
    if (url) { const im = imgEl(url); if (im) { im.loading = "eager"; av.append(im); } }
    b.append(av, el("span", "nm", shortName(acc.email)));
    const st2 = el("span", "st" + (acc.invalid ? " bad" : ""), T(acc.invalid ? "accReloginShort" : acc.current ? "accCurrent" : "accTap"));
    b.append(st2);
    b.setAttribute("aria-label", `${acc.email || "Stremio"}, ${st2.textContent}`);
    if (accEditing && (!acc.current || TV)) {
      const x = el("span", "x-btn");
      x.setAttribute("role", "button");
      x.setAttribute("aria-label", T("accForget"));
      x.append(icon("i-x"));
      x.addEventListener("click", (e) => {
        e.stopPropagation();
        if (confirm(T("accForgetAsk", { name: acc.email }))) send({ c: "accForget", id: acc.id });
      });
      b.append(x);
    }
    b.addEventListener("click", () => {
      if (TV && acc.invalid) { send({ c: "accAdd" }); return; }
      if (acc.current) return;
      if (send({ c: "accSwitch", id: acc.id })) { b.classList.add("busy"); toast(T("accSwitching"), { spin: true, hold: true }); }
    });
    return b;
  });
  const add = el("button", "ac add");
  const plus = el("span", "av");
  plus.append(icon("i-plus"));
  add.append(plus, el("span", "nm", T("accAddShort")), el("span", "st", T("accAddSub")));
  add.addEventListener("click", () => {
    if (!send({ c: "accAdd" })) return;
    if (!TV) { toast(T("accAddHint")); closeLayer(); }
  });
  items.push(add);
  $("accBody").replaceChildren(...items);
}
$("accEdit").addEventListener("click", () => { accEditing = !accEditing; renderAccountsList(accList); });

// Entrar na conta pela TV: a TV pede um código ao Stremio e o celular abre o site dele para confirmar.
// A senha nunca passa por esta página.
let loginFrom = null; // conta em uso quando o login começou
$("loginBtn").addEventListener("click", () => send({ c: "accAdd" }));
function onLogin(m) {
  const sheet = $("loginSheet");
  if (m.done || m.expired) {
    if (sheet.open) sheet.close();
    if (m.expired) toast(T("loginExpired"));
    return;
  }
  if (!/^https:\/\/link\.stremio\.com\/\w+$/.test(m.url || "")) return;
  loginFrom = st.stremio?.profile ?? "";
  $("loginLink").href = m.url;
  $("loginCode").textContent = T("loginCode", { code: m.code });
  if (isOpen("telas")) closeLayer();
  if (!sheet.open) sheet.showModal();
}
$("loginSheet").addEventListener("close", () => { loginFrom = null; });

// O leitor de QR recebe a lista, para o aparelho novo já abrir sabendo dos outros
for (const a of document.querySelectorAll(".scan-btn")) a.addEventListener("click", () => { a.href = `${HOME}#scan&d=${packDevices()}`; });

// ---------------------------------------------------------------------------------------------
// Aviso discreto (pílula creme): o que o app acabou de fazer
// ---------------------------------------------------------------------------------------------
let toastTimer = 0;
let toastText = "";
let toastAt = 0;
function toast(text, { spin = false, hold = false } = {}) {
  text = String(text || "");
  if (!text) return;
  const t = $("toast");
  if (text === toastText && performance.now() - toastAt < 1200 && t.classList.contains("on")) return;
  toastText = text;
  toastAt = performance.now();
  t.replaceChildren(...(spin ? [el("span", "spin")] : []), text);
  t.classList.add("on");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(hideToast, hold ? 20000 : Math.min(6000, 2200 + text.length * 25));
}
function hideToast() {
  clearTimeout(toastTimer);
  $("toast").classList.remove("on");
  toastText = "";
}

function start() {
  for (const u of document.querySelectorAll(".dev-icon")) u.setAttribute("href", TV ? "#i-tv" : "#i-pc");
  labelLibChips();
  applyI18n();
  secret = readKey();
  $("waitTitle").textContent = T("waitTitle");
  if (!secret) {
    $("pairView").hidden = false;
    document.body.classList.add("no-bar");
    setConn("off", "notPaired");
    return;
  }
  drawWheel();
  renderLib();
  showTab("home");
  render();
  requestAnimationFrame(frame);
  connect();
  setInterval(() => { render(); tickTime(); }, 1000);
}
start();
