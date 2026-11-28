@echo off
cd /d "%~dp0"

echo ==^> Flutter pub get
flutter pub get
if errorlevel 1 exit /b 1

if not exist windows (
  echo ==^> Criando plataforma Windows
  flutter create --platforms=windows .
  if errorlevel 1 exit /b 1
)

echo ==^> Gerando Windows release
flutter build windows --release
if errorlevel 1 exit /b 1

echo.
echo Pronto!
echo EXE: build\windows\x64\runner\Release\eclipse_client.exe
echo.
echo Envie a pasta Release inteira (o .exe precisa das DLLs ao lado).
pause
