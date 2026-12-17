KUR’AN-I KERIM - GITHUB ILE APK YAPMA

ZIPTEKI DOSYALAR
  Depoya yuklenecek 12 dosya (hepsi gorunur, klasor yok):
    index.html, tecvit.json, voice_clips.json, fetch_data.py, make_voice.py, make_icons.py,
    patch_manifest.py, package.json, capacitor.config.json,
    HafizPlayerPlugin.java, HafizPlayerService.java, MainActivity.java
  Is akislari (icerikleri GitHub'da "Create new file" ile olusturulur):
    apk.yml  ->  .github/workflows/main.yml      (APK derler)
    ses.yml  ->  .github/workflows/ses.yml       (meal ve tefsir erkek ses paketini uretir)

1) 12 dosyayi Add file > Upload files ile yukle (eski dosyalarin uzerine yazilir), Commit changes de.
2) .github/workflows/main.yml dosyasini ac, kalem simgesine bas, icerigi apk.yml ile degistir.
3) Add file > Create new file > adi: .github/workflows/ses.yml ; icerige ses.yml yapistir, Commit.
4) SES PAKETI (bir kez, tefsir/meal erkek sesi icin):
   Actions > "Ses Paketi" > Run workflow. 1-5 saat surer. Yarim kalirsa tekrar calistir, kaldigi yerden devam eder.
   Bitince: Settings > Pages > Source: "Deploy from a branch" > Branch: gh-pages / (root) > Save.
   Birkac dakika sonra https://KULLANICI.github.io/DEPO/voice/index.json adresi acilir.
5) APK: Actions > "Kuran-i Kerim APK" (main.yml) yesil tik olunca Releases'ten Kuran-i-Kerim.apk indir.
   APK artik meal/tefsir sesini icermez, bu yuzden kucuktur. Sesler internetten akar,
   Ayarlar > Indirme ve Depolama > Meal / Tefsir sekmelerinden surelere gore indirilip internetsiz dinlenir.

HATA: "Depoda eksik dosyalar var" 
  Derleme, depoda 12 dosyanin eksik oldugunu soyluyorsa dosyalar henuz yuklenmemistir.
  Actions kaydinda "Depodaki dosyalar" listesi ve her eksik dosya ayri satirda yazilir.
  Zip'i acmadan yuklediysen veya dosyalar bir alt klasordeyse is akisi bunlari kendisi bulup kullanir.
  Dosya gercekten yoksa Add file > Upload files ile yukleyip tekrar baslat.

NOTLAR
- Ses paketi yayinlanmadan once meal/tefsir telefonun kendi sesiyle okunur.
- Ilk acilista Abu Bakr Ash-Shaatree'nin tum sesi (yaklasik 500 MB) internetsiz dinlemek icin
  otomatik indirilir. Mobil veride once sorar.
- Derleme hata verirse Actions'ta kirmizi calismadaki hata satirini gonder.
