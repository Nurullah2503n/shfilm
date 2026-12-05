# SH Sinema — Android & Android TV Film Uygulaması

M3U kataloğu üzerinden filmleri kategori ve arama desteğiyle listeleyen, **Media3 (ExoPlayer)** ile oynatan ve **SH Sinema** logosunu entegre eden Android projesi.

## Katalog Kaynağı
- `https://raw.githubusercontent.com/GitLatte/patr0n/refs/heads/site/lists/power-sinema.m3u`

## GitHub Actions ile APK Derleme
1. Bu ZIP paketini açın ve içeriği GitHub deponuza yükleyin.
2. **Actions** sekmesinden **Build SH Sinema APK** iş akışını çalıştırın veya `main` dalına push yapın.
3. Derleme tamamlandığında **Artifacts** bölümünden `sh-sinema-debug-apk` dosyasını indirebilirsiniz.

## Kumanda (Android TV / TV box / Smart TV)
**Ana ekran**: Sol menüde kategoriler, sağda film ızgarası. Yön tuşlarıyla gezin, **OK** ile kategori seç / filmi oynat, **Geri** ile kategorilere dön.

**Oynatıcı**
- **Sol / Sağ**: 10 sn geri / ileri (tuşa basılı tutunca 30 sn, sonra 60 sn adımlarla hızlanır)
- **OK**: oynat / duraklat
- **Yukarı / Aşağı**: kontrolleri göster / gizle
- **CH +/−, Sayfa +/−**: 1 dk ileri / geri (kanal değiştirmez)
- Telefonda ekranın sol/sağına çift dokunarak sarma
