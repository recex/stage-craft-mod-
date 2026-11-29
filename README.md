# STAGECRAFT 3D — Fases 1-7

Mod Forge 1.20.1 (47.3.0+) de iluminação cênica profissional.

## Compilar (sem PC, via GitHub)
1. Crie um repositório no GitHub e envie todo o conteúdo desta pasta.
2. Aba **Actions** → workflow **build** (roda sozinho a cada push).
3. Baixe o artefato `stagecraft3d-jar` e coloque o `.jar` na pasta `mods` do Forge 1.20.1.

## Compilar localmente
Java 17 + Gradle 8.1.1: `gradle build` (jar em `build/libs`).

## Usar
- Aba criativa **STAGECRAFT 3D** (33 itens, incluindo a Mesa e o Controle de Iluminação): 20 fixtures, trusses, estruturas e máquinas (lista abaixo).
- Clique no chão = fixture em pé; clique embaixo de um bloco = pendurado (teto).
- Controle (OP): 
  - `/stagecraft pan <x y z> <-270..270>`
  - `/stagecraft tilt <x y z> <0..270>` (0 = feixe para longe da base)
  - `/stagecraft dimmer <x y z> <0..1>`
  - `/stagecraft zoom <x y z> <3..60>` (abertura em graus)
  - `/stagecraft speed <x y z> <0.5..90>` (graus por tick)
  - `/stagecraft strobe <x y z> <0..25>` (flashes/s, 0 = shutter aberto)
  - `/stagecraft gobo <x y z> <0..7>` (0 aberto, 1 pontos, 2 estrela, 3 listras, 4 anel, 5 triângulo, 6 cruz, 7 breakup)
  - `/stagecraft spin <x y z> <-180..180>` (rotação do gobo, graus/s)
  - `/stagecraft prism <x y z> <0|3|5>` (facetas) · `frost` · `iris` · `focus` (0..1; foco < 0.5 desfoca o gobo)
  - `/stagecraft cmy <x y z> <c> <m> <y>` (0..255, mistura subtrativa; `color` continua sendo RGB)
  - `/stagecraft color <x y z> <r> <g> <b>`
- Qualidade dos feixes: `config/stagecraft-client.toml` (segmentos, camadas, comprimento).

## Estrutura
`core` (entrada + registros) · `equipment` (blocos/BEs) · `lighting` (estado do fixture) ·
`rendering` (renderer, shader GLSL, geometria) · `controller` (comandos) · `configuration`.
Próximos módulos entram nas fases seguintes.

## Fase 2 — o que há de novo
- Arquitetura genérica: `FixtureType` (limites/óptica por tipo) + `FixtureBlock/BlockEntity/Renderer` únicos.
- Geometria 3D articulada de cada tipo vem de `tools/gen_assets.py` (fonte única: gera o Java do renderer,
  modelos de item, blockstates, lang e loot). Para ajustar um modelo, edite o script e rode `python3 tools/gen_assets.py`.
- Par LED e Strobe têm só tilt (pan fixo); Laser RGB desenha um leque de raios finos (zoom = abertura do leque).
- Truss: clique numa face define o eixo; fixtures clicados na face de baixo ficam pendurados.
- Smoke Machine: clique direito liga/desliga; redstone liga/desliga (partículas por enquanto; volumétrica na Fase 3).

## Catálogo (Fase 2)
- **Moving heads:** Beam, Spot, Wash, Hybrid, Profile, LED, BSW · **Moving Bar** · **Follow Spot** · **Laser RGB**
- **Estáticos (só tilt):** Par LED, COB LED, Fresnel, Ellipsoidal, LED Bar, Blinder, Strobe, Atomic Strobe
- **Telas (cor + dimmer, sem feixe):** LED Screen, LED Matrix Panel
- **Estrutura:** Truss Quadrado/Triangular/Circular, Truss Base, Truss Corner Connector, Lighting Tower, Stage Platform, Equipment Road Case
- **Efeitos de ambiente:** Smoke Machine, Haze Machine

## Limitações conhecidas (a resolver nas próximas fases)
- Gobo, prisma, frost, iris, CMY, focus: entram na Fase 3 (shader) e Fase 4 (DMX/controle).
- Cada fixture ainda é controlado por comando; grupos e controladora vêm na Fase 4.
- Telas/matrizes têm uma cor só; pixels individuais vêm com a timeline.
- Truss: seções triangular/circular são aproximadas com barras alinhadas aos eixos (sem diagonais).
- Fumaça/haze ainda usam partículas; volumétrica na Fase 3.
- Moving Bar gira o yoke inteiro (16 px) e pode passar um pouco dos limites do bloco ao girar no pan.

## Fase 3 — Renderização (o que há de novo)
- **Feixe volumétrico real:** cones 3D em camadas com shader GLSL próprio. O shader usa a normal do cone para
  esmaecer a silhueta e densificar o centro, então o feixe parece volume de qualquer ângulo.
- **Feixe colide com o mundo:** o raio é traçado a cada tick em que o fixture se move (e a cada 10 ticks parado);
  o feixe termina onde bate em bloco sólido. Fixtures, trusses e estruturas abertas (torre, base, conector) não bloqueiam.
- **Poça de luz projetada:** onde o feixe bate, aparece uma elipse (alongada conforme o ângulo) com o **gobo**
  projetado, rotação, foco (borda nítida/suave, gobo desfocado), frost e iris. Prisma gera 3 ou 5 feixes e 3 ou 5 poças.
- **Laser:** 5 raios finos com pontos de laser nas superfícies.
- **Fumaça aumenta a visibilidade:** máquinas de fumaça/haze ligadas elevam o brilho dos feixes num raio de 14 blocos
  (sem fumaça, o feixe fica a ~50%). Desligue em `fogBoost` no config.
- **Halo da lente** voltado para a câmera. Configs: `lightPools`, `fogBoost`, `lensHalo`, `beamSegments`, `beamLayers`, `beamLength`.
- Atlas de gobos gerado por `python3 tools/gen_gobos.py` (8 padrões nítidos + 8 desfocados).

### Ainda NÃO implementado da Fase 3 (não está fingindo)
- **Bloom** de tela cheia (pós-processamento): por ora só o halo da lente. Requer PostChain.
- **Sombras dinâmicas** projetadas por objetos no feixe (hoje o feixe só termina no primeiro bloco).
- **Motion blur**, **fumaça volumétrica por shader** (a fumaça ainda usa partículas e só alimenta o FogField).
- Poças usam um disco achatado: em quinas/degraus a poça não "dobra" na geometria.
- Durante movimento muito rápido, a poça pode ficar ~1 tick atrás do feixe (o traçado roda por tick).

## Fase 4 — Controle (o que há de novo)
- **Controladora:** bloco *Lighting Console* (clique direito) ou item *Lighting Remote* (portátil). Exige ser
  operador (nível 2+) ou estar no criativo; o servidor revalida toda ação.
- **Abas:** Dashboard · Fixtures (programmer: dimmer, pan, tilt, zoom, focus, frost, iris, velocidade, strobe,
  gobo, giro do gobo, prisma, home/cheio/blackout) · Grupos · Cores · DMX · Presets.
- **Seleção múltipla** na lista fixa à esquerda (Todos/Nenhum/Inverter); todo comando vale para a seleção.
- **Grupos:** criar da seleção, renomear, duplicar, excluir, atualizar membros; clicar no grupo seleciona os membros.
- **Cores:** RGB, HSV e CMY (modo alternável), paleta de 16 cores, histórico (8) e favoritos (8; botão direito remove).
- **DMX:** 16 universos x 512 canais. Personalidades por tipo (Mover 17ch com pan/tilt 16 bits, Static 7ch, Screen 4ch).
  Patch automático (primeiro espaço livre) e manual (universo + endereço, sequencial na seleção), conflitos em vermelho,
  **monitor de canais** (saída real do servidor, 64 canais por página). Entrada DMX: `/stagecraft dmx <universo> <canal> <valor>`.
- **Presets:** salvar o estado da seleção, chamar e excluir (guardados no mundo, por dimensão).
- Dados da mesa (fixtures registrados, grupos, patch, presets, cores) são salvos por dimensão no mundo.

### Limitações da Fase 4
- Sem receitas de crafting ainda (itens só no criativo).
- Edições de grupos/patch/cores enviam o conjunto inteiro: com dois operadores editando ao mesmo tempo, vale a última gravação.
- Entrada DMX externa (Art-Net/sACN) não existe; só o comando e a saída para os fixtures.
- Cenas ativas, cue lists, executores, Grand Master e Blackout global: Fase 5.
- A GUI foi escrita para telas pequenas, mas ainda não foi testada no jogo (nem compilada).

## Fase 5 — Animação, timeline, cues e playbacks
O motor roda **no servidor** (`ShowEngine`, 20 Hz); os clientes só renderizam. Só há pacote de rede quando um valor realmente muda.

### Timeline (aba *Time*)
- Animações por **keyframes** com trilhas independentes (uma por parâmetro: pan, tilt, dimmer, RGB, zoom, focus, frost, iris, strobe, gobo, giro, prisma, velocidade).
- Cada trilha é um mini-gráfico: clique vazio = novo keyframe · arrastar = mover (tempo e valor) · botão direito = excluir · *Curva* alterna Linear / Degrau / Suave / Entrada / Saída.
- Duração, velocidade, **loop**, **fade in/out**, **delay** e **spread** (defasagem entre os fixtures da seleção: onda/leque).
- **Copiar/Colar** animações, *Dupl.*, *Excl.*; as animações ficam salvas no show (são os "presets").
- **Prévia em tempo real** nos fixtures selecionados (com cabeça de reprodução), *Parar* devolve o visual anterior.

### Efeitos (aba *Efx*)
Circle Movement, Figure Eight, Sweep, Random Movement, Fan, Wave, Color Chase, Rainbow, Pulse, Strobe Sequence, Alternating Movement,
com velocidade, tamanho e spread. Rodam na seleção, anexam a um cue, ou viram uma **animação por keyframes editável** (*Virar animação*).

### Cues e playbacks (aba *Cues*)
- **8 executores**, cada um com uma cue list atribuída e um **nível** (fader das camadas).
- Transporte: **GO, Back, Pausa, Stop, Release, Flash**. *Stop* mantém o visual; *Release* devolve os fixtures ao visual de antes do executor agir.
- **Cue** = estado gravado da seleção (com **fade**) + camadas (animações/efeitos anexados) + **follow** automático. *Keep* mantém as camadas do cue anterior.
- **Grand Master** e **Blackout** globais: escalam a saída visual e a saída DMX sem alterar os valores gravados.
- **Shows**: na aba *Dash*, salvar o show atual com um nome, carregar e excluir. Tudo é persistido no mundo, por dimensão.

### Comandos novos
`/stagecraft cue <go|back|pause|stop|release> <1-8>` · `/stagecraft master <0-1>` · `/stagecraft blackout <true|false>` ·
`/stagecraft play effect <efeito> <grupo>` · `/stagecraft play anim <nome> <grupo>` · `/stagecraft play stop`

### Verificado vs. não verificado
- **Testado de verdade (fora do jogo):** interpolação, trilhas, loop/spread/fades/delay, os 11 efeitos (valores finitos, formas esperadas) e o *bake*; conversão DMX ida e volta.
- **Não testado:** compilação contra Forge, GUI, rede e o motor de cues dentro do jogo.

### Limitações da Fase 5
- Sincronização por BPM e beat detection: Fase 7. As velocidades são em ciclos por segundo.
- Animações movem a cabeça a 20 atualizações por segundo, interpoladas no cliente; com dezenas de fixtures animando ao mesmo tempo o tráfego de rede cresce.
- Edição do show (animações/cues) envia o show inteiro; com dois operadores editando ao mesmo tempo, vale a última gravação.
- Remover uma animação não remove as camadas de cues que a referenciam (a camada é ignorada até a animação existir de novo).
- Não há editor de cue por parâmetro individual: o cue guarda o estado completo dos fixtures gravados.

## Fase 6 — Editor de palco 3D e câmeras
Abra com o item **Stage Editor** (clique direito) ou pelo botão **Editor 3D** no Dashboard da mesa. Exige operador ou criativo.
O jogo é renderizado a partir de uma **câmera orbital** (uma entidade invisível só no cliente); a tela traz a barra de ferramentas.
Tudo tem botão equivalente, então funciona sem teclado.

### Câmera (aba *Câmera*) — inclui o preview do show
- Presets: **Frente, Lado, Topo, Livre, Palco** (ponto de vista da plateia) e **Centrar**.
- Girar: arrastar (ou botão direito). Zoom: roda ou Zoom+/-. Deslocar: botão do meio, setas da barra ou W/A/S/D/Q/E.
- *Arr: Orbita/Caixa* escolhe o que o arrasto com o botão esquerdo faz (orbitar ou seleção por caixa).
- Os feixes, gobos e cues rodam normalmente durante a edição: dá para rodar um cue/prévia e assistir da plateia.

### Seleção
Toque num bloco do mod para selecionar; *Sel: Nova/Soma* alterna substituir/somar (toque num selecionado remove). Seleção por caixa
arrastada (blocos num raio de 24 do pivô). Contorno ciano no mundo, grade no nível do chão da seleção, bloco sob o cursor em branco.
*→ Mesa* envia os fixtures selecionados à controladora; *Da mesa* faz o inverso.

### Editar (aba *Editar*) — tudo no servidor, só blocos do mod
- **Mover** ou **Duplicar** com X±, Y±, Z± (em múltiplos do *Passo* 1/2/4/8). A seleção acompanha o resultado, então tocar de novo repete (montar fileiras de luz).
- **Girar 90°** em torno do centro da seleção (a orientação de fixtures, mesas e máquinas gira junto; truss troca de eixo).
- **Alinhar** (eixo X/Y/Z, mín/centro/máx) e **Distribuir** em intervalos iguais.
- **Excluir** e **Desfazer** (20 níveis por jogador).
- Mover/girar **preservam** o patch DMX, grupos, presets, cues e camadas (as posições são remapeadas). Duplicados nascem sem patch (use Auto-patch).

### Colocar (aba *Colocar*)
Escolha o bloco (<, >), a direção (N/E/S/O) e ligue *Colocar*; toque numa face. Tocar a face de baixo de um truss pendura o fixture.

### Projetos (aba *Projeto*)
*Salvar* guarda os blocos selecionados (com o estado de cada fixture) num projeto nomeado do mundo; *Carregar* cola no local do cursor
(laranja) com rotação 0/90/180/270. Também há arquivos JSON:
`/stagecraft project export <nome>` grava `stagecraft/projects/<nome>.json` e `/stagecraft project import <nome>` lê de volta.

### Limitações da Fase 6
- **Posição precisa = grade de 1 bloco.** Fixtures são blocos; não existe posicionamento fracionário (isso exigiria entidades em vez de blocos).
- Projetos guardam só os blocos do palco; o patch DMX e o show não vão junto (refaça o Auto-patch).
- Seleção por caixa só vê o que está a 24 blocos do pivô e dentro da distância de renderização.
- A câmera usa o FOV das opções para projetar/escolher; com efeitos de FOV (correr, etc.) a seleção pode errar de leve.
- Não testado dentro do jogo (nem compilado contra o Forge): a troca da entidade de câmera é a parte mais sensível a diferenças de versão.

## Fase 7 — Música, gerador de shows, multiplayer e otimização

### Sincronização musical (aba *Efx*, linha de baixo)
- **BPM** manual (40-240), **TAP** (tap tempo: mediana dos últimos intervalos, resistente a uma batida fora do tempo), e indicador de batida.
- **Sync** (liga/desliga): camadas novas (efeitos e animações) passam a contar em **batidas** em vez de segundos. Efeitos: ciclos por batida.
  Animações: duração em batidas (4 = 1 compasso). Mudar o BPM muda o andamento de tudo que está sincronizado, ao vivo.
- **Cues por compasso**: no cue, *Fol:Bat* faz o follow contar em batidas (4 batidas = 1 compasso) e avançar sozinho no tempo da música.
- **Detecção de batida (limitada pelo Minecraft):** o jogo não dá acesso ao áudio real, então não há análise de música. O que existe:
  *Fonte:Notes* — cada **note block de bumbo (bass drum)** tocado marca uma batida e reestima o BPM (uma máquina de ritmo de redstone vira o metrônomo);
  `/stagecraft bpm tap` — pode ser acionado por command block/redstone. Vale para qualquer bumbo da dimensão.
- Comandos: `/stagecraft bpm <40-240>` · `/stagecraft bpm tap` · `/stagecraft beatsource <manual|notes>`.

### Gerador de shows (aba *IA*)
Escolha o estilo — **EDM, Techno, Rock, Pop, Festival, DJ Show, Concert, Ambient** — e *Gerar show*. É um gerador **por regras** (não um modelo de IA):
- Estrutura por estilo (ex.: intro, build, drop, break, drop 2, outro; ou abertura, verso, refrão, ponte...), BPM do estilo, paleta de cores própria.
- Cria uma **cue list** com estados gravados (cores, dimmer, abertura, leque de pan, gobo/prisma nos clímaxes), camadas de efeitos sincronizadas
  (movimento nos movers, cor, pulso na batida, strobe sequencial só nos estilos que usam) e **duas animações por keyframes** (build de dimmer e fluxo de cores).
- Atribui ao primeiro executor livre (ou o escolhido). A mesma semente gera o mesmo show; *Nova semente* varia.
- **Nada inicia sozinho** e tudo é dado normal do show: edite nas abas Time/Efx/Cues; Stop, Release, Blackout e o controle manual seguem livres.
- Também: `/stagecraft ai generate <estilo> <executor 1-8>`.

### Multiplayer e permissões
- O **servidor é a fonte da verdade** (estado dos fixtures, show, motor de cues); cada cliente só renderiza. Mudanças de show/patch/grupos são
  revalidadas no servidor e re-sincronizadas para todos na dimensão.
- **Papéis** (cada um inclui os anteriores): **Operador** (opera: programmer, executores, Grand Master, prévias, presets, BPM) · **Designer** (edita show, cues,
  animações, grupos, patch, shows salvos, gerador) · **Admin** (edita o palco: editor 3D, projetos). Operadores do servidor (nível 2+) são Admin.
- `/stagecraft role <jogador> <none|operator|designer|admin>` e `/stagecraft role list` (exigem nível de permissão 3). O papel vale em todas as dimensões.
- Config do servidor `creativeIsAdmin` (padrão ligado): jogadores no criativo têm acesso total. **Desligue em servidores públicos.**
- **Compartilhamento de projetos:** projetos e shows salvos ficam no mundo, então todos os papéis com acesso os veem; JSON via `/stagecraft project export|import`.
- O painel geral mostra o seu papel; sem acesso, a mesa não recebe dados.

### Otimização
- **Predefinições gráficas** (Baixo / Médio / Alto / Ultra): botão *Gráf:* no Dashboard (ou `config/stagecraft-client.toml`).
- **Orçamento de feixes** (`maxBeams`): só os fixtures mais próximos desenham feixe quando passam do limite.
- **Nível de detalhe**: acima de `lodDistance` os feixes usam menos camadas e lados; acima de `maxDistance` não há feixe, poça nem halo.
- **Culling**: fixtures atrás da câmera e mais longe que o comprimento do feixe não desenham feixe. Poças e halo só existem se o feixe foi desenhado.
- **Atualização inteligente**: raios do feixe não são traçados para fixtures longe de qualquer jogador; o servidor atualiza fixtures sem jogadores por perto
  (160 blocos) só 1 a cada 4 ticks; só há pacote de rede quando um valor muda.
- Senos/cossenos pré-calculados; partículas de fumaça com multiplicador (`particleScale`, 0 desliga).
- **Honestidade:** não há *instancing* de GPU (os modelos são desenhados com o pipeline de entidades do Minecraft) e o cache de shaders é o do próprio jogo
  (compilados uma vez). O ganho vem de desenhar menos coisa.

### Limitações da Fase 7
- Sem análise de áudio real (microfone/arquivo/música do jogo): só marcação manual, tap, redstone e note blocks.
- O gerador é por regras: bom ponto de partida, não composição "inteligente". Os cues gravam um estado completo, então ajustes finos são feitos editando cues/animações.
- Edições simultâneas do mesmo show por dois Designers: vale a última gravação.
- O papel por jogador é guardado no overworld do mundo; não há permissão por fixture/grupo.
- Nada desta fase foi compilado contra o Forge nem testado dentro do jogo. **Testado fora do jogo:** rastreador de BPM (incluindo outlier, pausa e dobra de oitava),
  e o gerador (8 estilos, determinismo, limites de camadas, referências, casos sem fixtures).
