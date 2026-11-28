# Eclipse Client 0.2.1

Launcher multiplataforma para Minecraft — **protótipo de interface** (Flutter).

- Interface: Início, Instâncias, Contas, Configurações
- Estado com Provider, dados mock, design escuro com foco em **Terror**
- Instâncias pré-configuradas de horror (1.20.1 Forge)
- **Ainda não** baixa Minecraft, não faz login Microsoft real e não inicia o jogo

## Para quem vai compilar (APK / .exe)

Leia o arquivo **BUILD.md** — tem o passo a passo completo.

Resumo rápido:

```bash
flutter pub get
flutter create --platforms=android .    # primeira vez
flutter build apk --release             # gera o APK
```

No Windows:

```bat
flutter create --platforms=windows .
flutter build windows --release
```

Ou use os scripts:

- `build_android.sh` → APK
- `build_windows.bat` → .exe

## Estrutura

```
lib/
  main.dart
  app_state.dart
  theme/
  models/
  screens/
  widgets/
docs/
BUILD.md          ← instruções de build
build_android.sh
build_windows.bat
```

## Licença / Prism

Projeto independente. Integração futura com código derivado do Prism Launcher deve respeitar **GPL-3.0-only** e avisos de licença.
