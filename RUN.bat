@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
echo ============================================================
echo  RasterDisplaySuite - Minggu 14 (Display Raster)
echo ============================================================
where javac >nul 2>nul
if errorlevel 1 (
    echo [ERROR] JDK belum terpasang atau belum ada di PATH. Pasang JDK 17 atau lebih baru.
    pause
    exit /b 1
)
if not exist lib\lwjgl-3.3.3.jar (
    call SETUP_LIBS.bat
    if errorlevel 1 ( pause & exit /b 1 )
)
if exist out rmdir /s /q out
mkdir out
echo Mengompilasi source code ...
javac --release 17 -encoding UTF-8 -cp "lib\*" -d out src\main\java\com\grafkom\raster\*.java
if errorlevel 1 (
    echo [ERROR] Kompilasi gagal. Lihat pesan di atas.
    pause
    exit /b 1
)
echo Menjalankan aplikasi ...
java -cp "out;lib\*" com.grafkom.raster.RasterDisplayApp
if errorlevel 1 pause
