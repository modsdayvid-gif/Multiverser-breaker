# Como gerar o APK e o .exe — Eclipse Client 0.2.0

Instruções para quem vai compilar. O projeto é **só a interface Flutter** (protótipo). Não executa o Minecraft de verdade ainda.

## Requisitos

- [Flutter SDK](https://docs.flutter.dev/get-started/install) (3.24 ou mais recente)
- No terminal: `flutter doctor` deve estar ok

### Para Android (APK)
- Android Studio **ou** Android SDK + cmdline-tools
- Aceitar licenças: `flutter doctor --android-licenses`

### Para Windows (.exe)
- Windows 10/11
- [Visual Studio 2022](https://visualstudio.microsoft.com/) com a carga **“Desenvolvimento para a área de trabalho com C++”**

---

## 1. Preparar o projeto (primeira vez)

Abra o terminal **dentro da pasta** `EclipseClient-0.2.0-build` (ou o nome da pasta do ZIP):

```bash
flutter pub get
```

Gerar as pastas nativas (só na primeira vez):

```bash
# Android
flutter create --platforms=android .

# Windows (só no PC Windows)
flutter create --platforms=windows .
```

---

## 2. Gerar o APK (Android)

```bash
flutter build apk --release
```

Arquivo gerado:

```
build/app/outputs/flutter-apk/app-release.apk
```

### APKs por arquitetura (menores)

```bash
flutter build apk --release --split-per-abi
```

- `app-arm64-v8a-release.apk` → a maioria dos celulares atuais  
- `app-armeabi-v7a-release.apk` → celulares mais antigos  
- `app-x86_64-release.apk` → emuladores  

Envie o **arm64-v8a** (ou o `app-release.apk` único) para o celular.

---

## 3. Gerar o .exe (Windows)

No PC Windows, na mesma pasta:

```bash
flutter build windows --release
```

Executável:

```
build\windows\x64\runner\Release\eclipse_client.exe
```

Pode compactar a pasta `Release` inteira e enviar (o `.exe` precisa das DLLs que estão junto).

---

## 4. Scripts prontos

- **Windows:** rode `build_windows.bat`
- **Linux/macOS (só APK):** rode `./build_android.sh`

---

## Problemas comuns

| Problema | Solução |
|----------|---------|
| `flutter` não encontrado | Instalar Flutter e adicionar ao PATH |
| Erro de licença Android | `flutter doctor --android-licenses` |
| Windows: CMake / Visual Studio | Instalar workload “Desktop development with C++” |
| Nome do pacote | No `pubspec.yaml` já está `eclipse_client` |

## Contato do projeto

Interface e estrutura feitas como protótipo multiplataforma (Flutter). Runtime real (download de versões, login Microsoft, iniciar o jogo) ainda não implementado.
