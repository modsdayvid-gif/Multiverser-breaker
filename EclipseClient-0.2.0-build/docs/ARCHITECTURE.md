# Arquitetura — Eclipse Client 0.2.0

## Camada de apresentação (Flutter)

- **theme/** — Design system (cores, tipografia Inter, componentes de tema).
- **models/** — `GameInstance`, `Account` e enums de status/tipo.
- **app_state.dart** — `ChangeNotifier` central (instâncias, contas, página atual, preferências).
- **screens/** — Home, Instâncias, Contas, Configurações.
- **widgets/** — Sidebar, TopBar, Brand, bottom nav mobile.

A UI é 100% declarativa e reativa via `Provider`. Toda mutação passa pelo `AppState`.

## Desktop (Windows) — planejado

Processo/serviço nativo derivado do **Prism Launcher** (GPL-3.0-only):

- Metadados e instalação de versões oficiais
- Bibliotecas Java, assets e natives
- Classpath e argumentos JVM
- Loaders (Fabric/Forge/Quilt/NeoForge) e gerenciamento de instâncias

O fork deve ser claramente independente, respeitar a GPL e substituir/remover chaves de API upstream conforme as condições do projeto.

## Android — planejado

Adaptador separado. **Não** reutilizar o executável Qt desktop.

- ABI ARM64 e runtime Java adequado
- Sandbox e diretórios Android
- Bibliotecas nativas compatíveis
- Controles de toque e teclado virtual
- Limites térmicos/memória e permissões de armazenamento

## Segurança

- Nunca solicitar senha Microsoft diretamente.
- OAuth por fluxo oficial; tokens no armazenamento seguro do sistema.
- Não embutir client secrets em APK/EXE.
- Offline = perfil local apenas; não contorna autenticação de servidores online.

## Fluxo de dados atual (protótipo)

```
UI (screens/widgets)
        │
        ▼
   AppState (ChangeNotifier)
        │
        ├── List<GameInstance>   (mock)
        ├── List<Account>        (mock)
        └── preferências locais  (mock)
```

Nas próximas versões, `AppState` passará a orquestrar chamadas para:

- Serviço de autenticação (OAuth)
- Serviço de catálogo / download de versões
- Backend nativo (desktop) ou adaptador Android
- Persistência local
