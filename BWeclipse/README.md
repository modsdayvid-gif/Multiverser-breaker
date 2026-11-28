# BWeclipse 1.6.0 — Bed Wars Hybrid

Plugin Paper com núcleo Bed Wars, instâncias isoladas de mapas, seis formatos de partida, melhorias de equipe, loja, itens especiais, Jumpers, NPCs e ferramentas da staff.

## Requisitos
- Paper 1.21.4 (Java 21)
- PacketEvents 2.7.0 (dependência para NPCs)
- WorldEdit 7.3.10 ou FastAsyncWorldEdit (opcional, apenas para configurar Jumpers)

## Formatos de partida
O modo é escolhido ao entrar na arena:

| Comando | Equipes | Jogadores por equipe |
|---|---:|---:|
| `/bw join <mapa> solo` | 8 | 1 |
| `/bw join <mapa> duplas` | 8 | 2 |
| `/bw join <mapa> 3v3v3v3` | 4 | 3 |
| `/bw join <mapa> 4v4v4v4` | 4 | 4 |
| `/bw join <mapa> 4v4` | 2 | 4 |
| `/bw join <mapa> 8v8` | 2 | 8 |

Se o modo for omitido, o padrão é `duplas`. Salas aguardando só recebem jogadores do mesmo modo. A distribuição tenta manter as equipes equilibradas e respeita o limite de vagas do formato. O mapa precisa ter spawn e cama configurados para cada equipe que o modo utilizar.

## Mapas-modelo e partidas isoladas
Cada arena configurada é um **mapa-modelo**. Ao entrar, o plugin cria uma cópia integral da pasta do mundo-modelo e carrega essa cópia como um mundo exclusivo da partida. Se já houver uma sala em andamento ou cheia, outra instância é criada. Lobby, spawns, camas e geradores são transferidos para as coordenadas equivalentes no mundo copiado.

As cópias são independentes: construções, camas destruídas, blocos quebrados e itens de uma partida não alteram o mapa-modelo nem outra partida. Ao encerrar uma partida, participantes são levados de volta ao lobby do mundo-modelo, o mundo temporário é descarregado e sua pasta é removida. Uma cópia interrompida por queda abrupta do servidor pode permanecer no diretório principal; remova manualmente pastas com prefixo `bwe_` somente com o servidor desligado.

### Configurar um mapa
1. Entre no mundo que será usado como modelo.
2. `/bw create mapa`
3. `/bw setlobby mapa` — defina o lobby/espera no mundo-modelo.
4. Para cada equipe necessária, fique no spawn e execute `/bw setspawn mapa RED` (repita para as equipes utilizadas pelo formato).
5. Mire na cama da equipe (até 6 blocos) e execute `/bw setbed mapa RED`.
6. Fique no local de cada gerador e execute `/bw setgenerator mapa iron` (também `gold`, `diamond` e `emerald`).
7. Jogadores entram com `/bw join mapa <modo>`.

### Comandos
- `/bw list`
- `/bw join <mapa> [solo|duplas|3v3v3v3|4v4v4v4|4v4|8v8]`
- `/bw leave`
- `/bw shop` — loja durante a partida
- `/bw upgrade <sharpness|protection|haste|heal-pool|trap>` — compra melhoria para a equipe com diamantes
- `/bw start <mapa>` — inicia a instância de espera desse mapa
- `/bw stop <mapa>` — encerra todas as partidas ativas desse mapa
- `/bw create <mapa>`, `/bw delete <mapa>`
- `/bw setlobby <mapa>`, `/bw setspawn <mapa> <time>`, `/bw setbed <mapa> <time>`
- `/bw setgenerator <mapa> <iron|gold|diamond|emerald>`
- `/bw reload`

## Melhorias de equipe (1.6.0)
As melhorias são compradas com diamantes e afetam todos os membros da equipe:
- `sharpness` (4 diamantes): aplica Afiação I às espadas atuais e às entregues depois.
- `protection` (2 diamantes): aplica Proteção I às peças de armadura atuais e às entregues depois.
- `haste` (2 diamantes): concede Pressa I.
- `heal-pool` (3 diamantes): concede regeneração perto do spawn da equipe.
- `trap` (2 diamantes): a primeira entrada inimiga próxima à cama ativa Cegueira e Lentidão e consome a armadilha.

## Loja e itens
A loja gráfica é dividida em Blocos, Combate, Armadura, Ferramentas, Distância e Utilidades. Inclui lã, terracota, pedra do fim, vidro, escadas, tábuas, obsidiana, esponjas; espadas, armaduras, ferramentas; arcos e flechas; estilingue e bolas de fogo; maçã dourada, TNT, pérola do fim, água, ovos, traças, golem de ferro, poções e leite.

- Estilingue: clique direito dispara projétil com dano leve, repulsão e recarga.
- Bola de fogo: clique direito lança uma fireball com explosão e repulsão; blocos de cama configurados, bedrock e molduras do portal são protegidos da destruição direta.
- Ovos: empurram adversários de outras equipes.
- Aliados não recebem dano de combate direto ou de projéteis disparados por colegas de equipe.
- TNT, pérola, água, poções, traças e golems usam as mecânicas nativas do Paper/Minecraft.

## Correções nesta versão
- Identificação de camas: reconhece tanto a parte superior quanto a inferior da cama configurada ao quebrar.
- A loja e a compra de melhorias agora são comandos acessíveis aos jogadores, sem exigir permissão administrativa.
- As equipes e a capacidade da sala passam a respeitar o modo selecionado.
- O sistema de upgrades é reaplicado em respawn e na compra de equipamentos.

## Jumpers, NPCs e Staff
Os sistemas de Jumpers, NPCs e ferramentas da staff foram preservados.
- `/spectarstaff`
- `/trollar`
- `/invee <jogador>`
- Permissão de staff: `bweclipse.staff` (OP por padrão)
- NPCs player dependem de PacketEvents 2.7.0.

## Compilar
Abra a pasta no IntelliJ IDEA como projeto Maven e execute `mvn clean package`. O JAR será gerado em `target/BWeclipse-1.6.0.jar`.

## Limitações conhecidas / próximos sistemas
Esta entrega amplia os formatos e as melhorias, mas ainda não equivale a um servidor Bed Wars completo de produção. Ainda faltam, entre outros: scoreboard/sidebar completo, lobby com seletor de modos e filas, estatísticas persistentes e moedas/XP, cosméticos, eventos de fim de partida e morte súbita/dragões, níveis de geradores e upgrades adicionais de forja. A compilação e os testes em servidor Paper real são obrigatórios antes de publicar.

## Observações operacionais
A cópia de mundos é feita no thread principal para garantir consistência do snapshot e pode causar uma pausa perceptível em mapas grandes. Recomenda-se mapas compactos e teste de carga em homologação. Esta implementação copia a pasta do mundo Bukkit configurado (dimensão principal); mundos auxiliares Nether/End separados não são instanciados como dimensões da partida.


## NPCs de seleção de Bed Wars (1.6.1)

Os seletores de modo agora são aldeões reais no lobby (interação por clique direito), em vez de NPCs de pacote sem tratamento de clique. Crie um NPC na posição em que estiver:

```text
/bwnpc create solo solo
/bwnpc create duplas duplas
/bwnpc create trio 3v3v3v3
/bwnpc create quarteto 4v4v4v4
/bwnpc create quatro 4v4
/bwnpc create oito 8v8
```

Ao clicar com o botão direito no aldeão, abre o menu daquele modo. A cama inicia uma entrada rápida no primeiro mapa configurado; a placa abre a lista de mapas para escolha. NPCs são persistidos em `plugins/BWeclipse/npcs.yml`. Para remover: `/bwnpc remove <id>`.

**Nota:** o projeto ainda precisa ser compilado com Maven/JDK 21 e testado em Paper 1.21.4 com as dependências indicadas no `pom.xml`.

## NPCs configuráveis (1.6.2)

O sistema de NPCs foi ampliado: agora cada NPC pode usar uma entidade viva do Minecraft e executar uma ação diferente. Os NPCs podem ser usados tanto no lobby quanto dentro do mapa/instância da partida.

Exemplos (execute no local onde o NPC deve aparecer):

```text
/bwnpc create loja VILLAGER shop shop &eITEM SHOP
/bwnpc create melhorias VILLAGER upgrade sharpness &bTEAM UPGRADES
/bwnpc create solo VILLAGER mode solo &aSOLO &eCLICK TO PLAY
/bwnpc create guardiao ZOMBIE command say {player} entrou na arena
/bwnpc create bruxa WITCH shop shop &dLOJA MÁGICA
/bwnpc list
/bwnpc remove loja
/bwnpc reload
```

Ações disponíveis:
- `mode <modo>`: abre o seletor do Bed Wars para o modo escolhido.
- `shop`: abre a loja normal da partida; só funciona para jogador dentro de uma partida em andamento.
- `upgrade <melhoria>`: compra uma melhoria para a equipe do jogador (sharpness, protection, haste, heal-pool ou trap).
- `command <comando>`: executa um comando como console; `{player}` é substituído pelo nome do jogador que clicou.

Tipos: `VILLAGER`, `ZOMBIE`, `SKELETON`, `WITCH`, `PIGLIN`, `BLAZE`, `IRON_GOLEM`, `WANDERING_TRADER` e qualquer outro `EntityType` vivo que o servidor consiga gerar. O tipo `PLAYER` cria um manequim humanoide com cabeça de jogador; a API Bukkit não permite gerar um jogador falso real sem integração específica de NPC/skin.

NPCs são salvos em `plugins/BWeclipse/npcs.yml`. O comando antigo `/bwnpc create <id> <modo>` continua funcionando e cria um aldeão seletor.

Observação: NPCs posicionados em mundos temporários de partida só existem enquanto aquele mundo/partida existir. Para NPCs permanentes, crie-os no lobby ou em um mundo persistente.


## BWeclipse 1.6.3 — Tab completion

- Sugestões filtradas por prefixo nos comandos `/bw`, `/bwnpc` e comandos de staff.
- `/bwnpc create` sugere tipos de entidades, ações, modos e melhorias.
- `/bwnpc remove` sugere IDs cadastrados.
- `/bw` sugere arenas, modos, equipes, geradores e upgrades conforme o argumento.
- `/jumper` mantém sugestões contextuais de subcomandos, jumpers e propriedades.
- Comandos de staff sugerem jogadores online e ações de trollagem.
