# pClans — Sistema de clãs (plugin **pago**)

> **AVISO IMPORTANTE — LEIA ANTES DE USAR**
>
> O **pClans é um plugin pago e proprietário**. O código-fonte neste repositório é publicado
> **apenas para visualização e avaliação**. Não é permitido compilar, modificar, copiar,
> redistribuir, vender, sublicenciar ou utilizar o plugin sem uma licença adquirida.
>
> Este repositório **não contém o ficheiro `.jar` nem ficheiros de compilação**
> (`pom.xml`, `target/`, classes `.class`). O binário é entregue apenas a compradores
> com licença válida.

---

## Visão geral

Plugin completo de clãs para servidores Paper/Spigot 1.20+ (Java 17), inteiramente em
português, com interface em menus GUI. Inclui gestão de membros e cargos, banco com Vault,
baús partilhados, homes, alianças, fogo amigo em tempo real, chat privado, estilo visual por
clã, ligas, ranking, limite diário de abates e guerras N vs N com arena e recompensas.

## Funcionalidades

- Criação guiada de clãs (tag → nome → estilo), até 25 membros.
- 4 cargos (Líder, Sub-Líder, Capitão, Membro) com **15 permissões internas** editáveis por clã.
- Banco integrado com Vault: depósito, saque, presets e sufixos `k` / `m` / `b`.
- Até **6 baús partilhados** por clan (54 slots, conteúdo persistido em `vaults.yml`).
- Até 3 homes por clan, com teleporte de 3 segundos cancelável ao mover-se.
- Alianças (máx. 5) e fogo amigo entre membros e aliados, com estado sincronizado em tempo
  real em todos os menus abertos, incluindo o painel de administração.
- Chat privado de clan com proteção contra injeção de formatação MiniMessage.
- Estilo por clan: gradiente até 3 cores, negrito, itálico, sublinhado e 17 cores de vidro.
- Ligas (Bronze, Prata, Ouro, Diamante, Esmeralda, Netherite), ranking por pontos/KDR e
  limite de 2 abates por vítima e por dia.
- Guerras de 2v2 a 10v10: desafio, seleção de equipa, contagem, combate e recompensas,
  com arena aleatória (suporte a BetterRTP), paredes/partículas, bossbar e restauro de blocos.
- Painel de administração (`/clan admin`) para gerir qualquer clan com permissões de líder.
- ~45 placeholders para PlaceholderAPI.

## Comandos

Comando principal: `/clan` (aliases: `/clans`, `/pclans`).

| Grupo | Comandos |
| --- | --- |
| Geral | `/clan`, `ajuda`, `criar [tag] [nome]`, `info [clan]`, `chat [mensagem]`, `reload` (admin) |
| Membros | `convidar`, `aceitar`, `recusar`, `sair`, `expulsar`, `promover`, `rebaixar`, `transferir`, `membros` |
| Identidade | `tag <tag>`, `estilo`, `permissoes`, `deletar confirmar` |
| Estrutura | `banco [saldo|depositar|sacar] [valor]`, `home [nome]`, `sethome`, `delhome`, `bau [n|comprar]` |
| Diplomacia | `alianca [convidar|aceitar|recusar|remover|lista] [clan]`, `fogoamigo [membros|aliados]` |
| Guerra | `guerra`, `guerra <clan> <tamanho>`, `guerra aceitar|recusar|selecionar` |
| Listas/admin | `ranking`, `ligas`, `admin` |

A maioria dos comandos também aceita aliases em inglês (`create`, `invite`, `bank`, `war`, `ff`, ...).
O tab-completion sugere jogadores, membros, homes, clãs, tamanhos de guerra e valores de banco.

## Permissões

- `pclans.use` — usar o comando (padrão: `true`).
- `pclans.admin` — painel admin, reload e bypass do bloqueio de comandos em guerra (padrão: `op`).

Permissões internas por cargo: `INVITE`, `KICK`, `PROMOTE`, `DEMOTE`, `BANK_DEPOSIT`,
`BANK_WITHDRAW`, `HOME_SET`, `HOME_DELETE`, `HOME_TELEPORT`, `WAR`, `TAG_CHANGE`,
`ALLIANCE`, `FRIENDLY_FIRE`, `CHEST`, `CHEST_BUY`. O Líder possui todas; os restantes cargos
são configuráveis em `config.yml` e no menu `/clan permissoes`.

## PlaceholderAPI

Identificador: `pclan`. Exemplos:

```text
%pclan_tag%   %pclan_name%   %pclan_role%   %pclan_points%
%pclan_kdr%   %pclan_bank%   %pclan_league% %pclan_rank%
%pclan_wins%  %pclan_members% %pclan_leader% %pclan_has_clan%
%pclan_top_1_name%    %pclan_top_points_3_tag%   %pclan_top_kdr_2_league%
```

## Requisitos e instalação

- Paper/Spigot 1.20+ com Java 17.
- Opcionais: Vault (com plugin de economia), PlaceholderAPI e BetterRTP.
- Após adquirir a licença, recebe o ficheiro `pClans.jar`; coloque-o em `plugins/`, reinicie
  o servidor e ajuste `config.yml` / `messages.yml`. Use `/clan reload` para recarregar
  configuração, mensagens, cargos, ligas e efeitos de guerra.

## Ficheiros de configuração e dados

`config.yml`, `messages.yml`, `clans.yml`, `vaults.yml`, `killlimits.yml` e `pending.yml`.
Todos os textos do plugin estão em `messages.yml` e usam MiniMessage.

## Aviso legal

© pClans. Todos os direitos reservados. A visualização deste código não concede qualquer
licença de uso, cópia, modificação, compilação ou distribuição. A aquisição do plugin é
obrigatória para qualquer utilização em servidor. Este repositório é apenas uma vitrine
do trabalho e não fornece meios para gerar o binário.
