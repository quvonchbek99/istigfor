# Istig‘for sanagichi

Istig‘for duolarini sanash uchun sayt va Android ilovasi.

**Sayt:** https://quvonchbek99.github.io/istigfor/
**Android ilovasi:** [istigfor.apk](istigfor.apk) (1.3 versiya). Google Play'ga ham tayyorlangan (AAB).

## Menyu: uch bo‘lim

| Bo‘lim | Nima bor |
|---|---|
| **Tasbeh** | 33 donali tasbeh, 5 ta istig‘for duosi (arabcha matni, o‘qilishi, ma’nosi, manbasi), davra maqsadi (33, 70, 100, 300, 1 000, ∞), ovoz bilan sanash, istig‘for fazilati |
| **Hisob** | bugungi hisob, davralar, ketma-ket kunlar, jami; grafik; katta marra; to‘liq statistika |
| **Profil** | akkaunt (Google yoki pochta), Pro, ko‘rinish (mavzu, rang), kunlik eslatma, sozlamalar, yordam |

Telefonda menyu ekranning pastida, kompyuterda sarlavhaning o‘ngida turadi. Bo‘lim manzili: `#tasbeh`, `#hisob`, `#profil`.

## Bepul va Pro

Pro bir marta, **$1** ga sotib olinadi (umrbod, obuna emas). Sotib olish Android ilovasida, Google Play orqali bo‘ladi. Xarid akkauntga yoziladi, shuning uchun shu akkaunt bilan saytga kirsangiz, Pro saytda ham ochiladi.

| | Bepul | Pro |
|---|---|---|
| Tasbeh, duolar, davralar | ✓ | ✓ |
| Bugungi hisob, 7 kunlik grafik | ✓ | ✓ |
| Katta marra 1 000 va 10 000 | ✓ | ✓ |
| Akkaunt (Google yoki pochta) | ✓ | ✓ |
| Ovoz bilan sanash | | ✓ |
| 40 000 va 100 000 marra, to‘liq statistika (rekordlar, oylik hisob, duolar bo‘yicha, 30 kunlik va 12 oylik grafik) | | ✓ |
| Kunlik eslatma va 5 xil rang | | ✓ |
| Bulutda saqlash (telefon almashsa ham hisob yo‘qolmaydi, saytda ham ko‘rinadi) | | ✓ |

## Ovoz bilan sanash (Pro)

- «Ovoz bo‘yicha» (odatiy) — ovoz balandligi bo‘yicha, internetsiz, har qanday brauzer va telefonda; har duodan keyin bir lahza to‘xtash kerak, sezgirlikni sozlash mumkin. Ovoz yozib olinmaydi.
- «So‘z bo‘yicha» — so‘zni tanib sanaydi (Chrome, Safari yoki telefonda Google xizmati va internet kerak).

## Telefonga o‘rnatish

- **Android:** `istigfor.apk` ni yuklab oling va o‘rnating (telefon «noma’lum manbadan o‘rnatish»ga ruxsat so‘rasa, ruxsat bering). Eski versiyadagi hisob o‘zi ko‘chiriladi.
- **iPhone:** saytni Safari’da oching va Share → Add to Home Screen ni tanlang.

## Kod qanday tuzilgan

Sayt bitta `index.html` faylda, har bir qismiga o‘zbekcha izoh yozilgan:

- **HTML**: uch bo‘lim (`#oynaTasbeh`, `#oynaHisob`, `#oynaProfil`), menyu, oynalar.
- **CSS** (`<style>` ichida): ko‘rinish. Ranglar faylning boshidagi `:root` blokida, Pro ranglari `data-rang` bo‘yicha.
- **JavaScript** (`<script>` ichida): mantiq.
  - `ZIKRLAR`: duolar ro‘yxati. Yangi duo qo‘shish uchun shu ro‘yxatga yangi blok qo‘shing.
  - `sanash()`, `marraniTekshir()`: sanash, davra va marra.
  - `OVOZ_NAQSHLARI`, `ovozniBoshla()`, `darajaKeldi()`, `eshitilganMatn()`: ovoz bilan sanash.
  - `saqlash()` / `yuklash()`: hisobni telefon/brauzer xotirasiga (localStorage) yozadi va o‘qiydi.
  - `proBormi()`, `proTaklif()`, `proHolati()`: Pro (bepul va pulli imkoniyatlar).
  - `bulutniYukla()`, `sinxronla()`, `birlashtir()`: akkaunt va bulutda saqlash (ikki qurilmadagi hisob birlashtiriladi, hech biri ikki marta qo‘shilmaydi).
  - `oynaniOch()`: menyu bo‘limlari.
  - `chizish()`, `grafikniChiz()`, `toliqStatniChiz()`: ekranni yangilash.

Boshqa fayllar:

- `bulut.js` — akkaunt va bulut (Firebase). Manbasi `bulut/manba.js`, yig‘ish: `sh bulut/qurish.sh`.
- `firestore.rules` — bulutdagi ma’lumot qoidalari: har kim faqat o‘z hujjatini ko‘radi.
- `maxfiylik.html`, `akkauntni-ochirish.html` — maxfiylik siyosati va akkauntni o‘chirish (Google Play talabi).
- `manifest.webmanifest`, `sw.js`, `ikonka-*.png` — saytni telefonga ilova kabi o‘rnatish va internetsiz ochish uchun.
- `ilova/` — Android ilovasi (Gradle loyihasi):
  - `app/src/main/java/uz/kuvonch/istigfor/MainActivity.java` — saytni telefon ichida ochuvchi oyna, ovoz bilan sanash, Google bilan kirish;
  - `Tolov.java` — Pro xaridi (Google Play Billing, mahsulot `pro_umrbod`);
  - `Eslatma.java` — kunlik eslatma;
  - `qurish.sh` — AAB (Google Play uchun) va APK yig‘ish. Imzo kaliti (`istigfor-kalit.jks`) repoda yo‘q, u alohida saqlanadi;
  - `play/` — Google Play sahifasi uchun belgi va matnlar.

## Manbalar

Qur’oni karim, Nuh surasi, 10–12-oyatlar. Hadislar: Imom Buxoriy (6306, 6307), Imom Muslim (591, 2702), Abu Dovud (1516, 1517), Termiziy (3434, 3577), Ibn Moja (3818). O‘zbekcha ma’nolar sodda tilda berilgan.
