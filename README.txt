RasterDisplaySuite - Praktikum Grafika Komputer Minggu 14 (Display Raster)
Mahasiswa : Muhammad Faiz Risqullah Ramadhan (NIM 25050974116, PTI 2025D)
Dosen     : Drs. Bambang Sujatmiko, M.T.

ISI PROYEK
  src/main/java/com/grafkom/raster/
    PixmapBuffer.java      Pixmap ARGB, manipulasi + kombinasi pixmap          (Indikator 1, 2)
    RasterAlgorithms.java  Bresenham, Flood/Boundary Fill 4 & 8 arah,
                           Scan-Line Polygon Fill (ET/AET), Wu, SSAA 2x2       (Indikator 3-6)
    SceneRenderer.java     Penyusun 6 scene pada kanvas 200 x 150 (tanpa OpenGL)
    PixelFont.java         Font bitmap 3x5 untuk label pada kanvas
    RasterDisplayApp.java  Jendela GLFW + OpenGL 3.3 Core (tekstur GL_NEAREST)
    ReportCapture.java     Ekspor screenshot PNG + data laporan (tanpa jendela)
    RasterSelfTest.java    67 uji perhitungan (tanpa jendela)
    RasterBenchmark.java   Waktu render CPU per frame
  pom.xml                  Konfigurasi Maven (NetBeans / IntelliJ)

CARA MENJALANKAN (Windows, JDK 17 atau lebih baru)
  1. RUN.bat                  -> unduh LWJGL (sekali), kompilasi, jalankan aplikasi
  2. SELFTEST.bat             -> 67 uji, tidak butuh library maupun GPU
  3. SCREENSHOT_LAPORAN.bat   -> semua PNG laporan + benchmark di folder screenshots\
  Alternatif NetBeans: File > Open Project > pilih folder ini > Clean and Build > F6.

KONTROL APLIKASI
  1 - 6          Scene: 1 Garis/AA, 2 Region fill, 3 Poligon, 4 Pixmap, 5 Semua, 6 Perbandingan AA
  A              Anti-aliasing: Bresenham -> Xiaolin Wu -> SSAA 2x2
  C              Konektivitas fill: 4-connected <-> 8-connected
  M              Manipulasi: Normal -> Invert -> Grayscale -> FlipH -> Rotate180
  B + Panah      Mode blend sprite (ALPHA_BLEND, XOR, AND, OR, REPLACE) + geser sprite
  F9 / R / Esc   Simpan screenshot ke screenshots\ / reset / keluar

Detail lengkap ada pada laporan di folder 1_Laporan.
