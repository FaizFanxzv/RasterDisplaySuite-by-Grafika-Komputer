@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
echo ============================================================
echo  SETUP LIBRARY - mengunduh LWJGL 3.3.3 (Windows) dari Maven Central
echo ============================================================
if not exist lib mkdir lib
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12;" ^
  "$v='3.3.3'; $base='https://repo1.maven.org/maven2/org/lwjgl';" ^
  "$files=@('lwjgl','lwjgl-glfw','lwjgl-opengl');" ^
  "foreach($f in $files){ foreach($suffix in @('', '-natives-windows')){" ^
  "  $name=\"$f-$v$suffix.jar\"; $dest=\"lib\\$name\";" ^
  "  if(-not (Test-Path $dest)){ Write-Host \"Mengunduh $name ...\"; Invoke-WebRequest -UseBasicParsing -Uri \"$base/$f/$v/$name\" -OutFile $dest } else { Write-Host \"Sudah ada: $name\" } } }"
if errorlevel 1 (
    echo.
    echo [ERROR] Unduhan gagal. Periksa koneksi internet, lalu jalankan SETUP_LIBS.bat lagi.
    echo         Alternatif: buka proyek di NetBeans ^(Maven akan mengunduh library otomatis^).
    exit /b 1
)
echo.
echo Library siap di folder lib\
exit /b 0
