@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
echo ============================================================
echo  SCREENSHOT LAPORAN + BENCHMARK (tanpa jendela grafis, tanpa library)
echo ============================================================
where javac >nul 2>nul
if errorlevel 1 (
    echo [ERROR] JDK belum terpasang atau belum ada di PATH. Pasang JDK 17 atau lebih baru.
    pause
    exit /b 1
)
if exist out_headless rmdir /s /q out_headless
mkdir out_headless
set P=src\main\java\com\grafkom\raster
javac --release 17 -encoding UTF-8 -d out_headless %P%\PixmapBuffer.java %P%\RasterAlgorithms.java %P%\PixelFont.java %P%\SceneRenderer.java %P%\ReportCapture.java %P%\RasterBenchmark.java
if errorlevel 1 ( echo [ERROR] Kompilasi gagal. & pause & exit /b 1 )
java -Djava.awt.headless=true -cp out_headless com.grafkom.raster.ReportCapture screenshots
java -Djava.awt.headless=true -cp out_headless com.grafkom.raster.RasterBenchmark screenshots\benchmark_hasil.txt
echo.
echo Semua gambar PNG, stats.txt, edge_table.txt, trace_bresenham.txt, dan benchmark_hasil.txt ada di folder screenshots\
pause
