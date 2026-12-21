package uz.kuvonch.istigfor;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Istig‘for sanagichi ilovasi.
 *
 * Sayt (assets/index.html) telefonning ichida ochiladi, shuning uchun sanash internetsiz ham ishlaydi.
 * Sahifa https://appassets.androidplatform.net/assets/ manzilida ochiladi (WebViewAssetLoader):
 * shunda akkaunt (Firebase) va bulutda saqlash oddiy saytdagidek ishlaydi.
 *
 * Ilova sahifaga quyidagilarni beradi (window.Ilova):
 *  - ovoz bilan sanash: «Ovoz bo‘yicha» (mikrofon ovoz balandligi) va «So‘z bo‘yicha» (nutqni tanish);
 *  - Pro: Google Play orqali bir martalik xarid (Tolov.java);
 *  - Google bilan kirish (telefondagi Google akkaunt orqali);
 *  - kunlik eslatma (Eslatma.java);
 *  - ekran o‘chmasligi, fon rangi, eski versiyadan hisobni ko‘chirish.
 */
public class MainActivity extends ComponentActivity {

    /** Sahifa manzili: ilova ichidagi fayllar shu manzil orqali ochiladi */
    static final String BOSH_MANZIL = "https://appassets.androidplatform.net/assets/index.html";
    /** Firebase loyihasining Google kirish kaliti (Web client ID) */
    private static final String GOOGLE_MIJOZ_ID = "61385491924-b0cf5okc13al28lajmtlurhcvciu4rvd.apps.googleusercontent.com";

    private static final int MIKROFON_SOROVI = 71;       // mikrofon ruxsati so‘rovi
    private static final int BILDIRISHNOMA_SOROVI = 72;  // bildirishnoma ruxsati so‘rovi

    private WebView sahifa;
    private FrameLayout ildiz;
    private SharedPreferences xotira;
    private Tolov tolov;
    private CredentialManager kirishBoshqaruvchisi;
    private final Handler kutuvchi = new Handler(Looper.getMainLooper());
    private boolean tarixniTozala = false;           // eski hisob ko‘chirilgach, orqaga qaytish tarixi tozalanadi

    // «So‘z bo‘yicha» usuli
    private SpeechRecognizer tinglovchi;
    private boolean tinglash = false;
    private String tinglashTili = "ar-SA";           // istig‘for arabcha aytiladi
    private int xatolarKetmaKet = 0;

    // «Ovoz bo‘yicha» usuli
    private AudioRecord mikrofon;
    private Thread mikIshchisi;
    private volatile boolean mikIshlayapti = false;
    private boolean mikKutilmoqda = false;

    @Override
    protected void onCreate(Bundle saqlanganHolat) {
        EdgeToEdge.enable(this);                     // Android 15+ talabi: ilova butun ekranni egallaydi
        super.onCreate(saqlanganHolat);
        xotira = getSharedPreferences("istigfor", MODE_PRIVATE);

        // Sahifa tizim panellari (soat, tugmalar) ostiga kirib ketmasligi uchun chetlardan joy qoldiriladi
        ildiz = new FrameLayout(this);
        ildiz.setBackgroundColor(odatiyFon());
        sahifa = new WebView(this);
        sahifa.setBackgroundColor(odatiyFon());          // sahifa yuklanguncha oq chaqnamasin
        ildiz.addView(sahifa, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(ildiz);
        ViewCompat.setOnApplyWindowInsetsListener(ildiz, (v, chetlar) -> {
            Insets tizim = chetlar.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets klaviatura = chetlar.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(tizim.left, tizim.top, tizim.right, Math.max(tizim.bottom, klaviatura.bottom));
            return WindowInsetsCompat.CONSUMED;
        });

        WebSettings sozlama = sahifa.getSettings();
        sozlama.setJavaScriptEnabled(true);              // sayt JavaScript bilan ishlaydi
        sozlama.setDomStorageEnabled(true);              // localStorage: hisob saqlanishi uchun
        sozlama.setTextZoom(100);                        // telefondagi shrift o‘lchami sahifani buzmasin
        sozlama.setMediaPlaybackRequiresUserGesture(false);
        sozlama.setAllowFileAccess(false);
        sozlama.setAllowContentAccess(false);

        // Ilova ichidagi fayllar (assets) https://appassets.androidplatform.net/assets/ manzilidan beriladi
        WebViewAssetLoader yuklovchi = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        sahifa.addJavascriptInterface(new Ilova(), "Ilova");
        sahifa.setWebChromeClient(new WebChromeClient());
        sahifa.setWebViewClient(new WebViewClientCompat() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest sorov) {
                return yuklovchi.shouldInterceptRequest(sorov.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest sorov) {
                Uri manzil = sorov.getUrl();
                if ("appassets.androidplatform.net".equals(manzil.getHost())) return false;
                if ("file".equals(manzil.getScheme())) return false;
                tashqiOch(manzil);                       // boshqa havolalar telefonning brauzerida ochiladi
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String manzil) {
                if (tarixniTozala && manzil.startsWith(BOSH_MANZIL)) {
                    tarixniTozala = false;
                    v.clearHistory();
                }
            }
        });

        // «Orqaga» tugmasi: avval sahifa o‘zi hal qiladi (oynani yopadi, Tasbeh bo‘limiga qaytadi)
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                sahifa.evaluateJavascript("window.orqagaBosildi ? window.orqagaBosildi() : false", natija -> {
                    if ("true".equals(natija)) return;
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                });
            }
        });

        tolov = new Tolov(this, json -> sahifagaAyt("window.proHolati && window.proHolati(" + json + ")"));
        tolov.ulan();
        kirishBoshqaruvchisi = CredentialManager.Companion.create(this);

        if (!xotira.getBoolean("kochirildi", false)) {
            // Birinchi ochilish (yoki 1.2 dan yangilangan): eski versiya hisobi file:// xotirasida qolgan,
            // uni avval o‘qib olamiz (kochirish.html), keyin asosiy sahifa ochiladi
            sahifa.loadUrl("file:///android_asset/kochirish.html");
        } else if (saqlanganHolat == null || sahifa.restoreState(saqlanganHolat) == null) {
            sahifa.loadUrl(BOSH_MANZIL);
        }
        Eslatma.rejalashtir(this);                       // telefon qayta yoqilgan bo‘lsa ham eslatma joyida bo‘lsin
    }

    @Override
    protected void onSaveInstanceState(Bundle holat) {
        super.onSaveInstanceState(holat);
        sahifa.saveState(holat);
    }

    @Override
    protected void onResume() {
        super.onResume();
        tolov.xaridlarniTekshir();                       // kutilayotgan to‘lov tasdiqlangan bo‘lishi mumkin
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Ilova orqa fonga o‘tsa, mikrofon yopiladi va sahifaga xabar beriladi
        if (tinglash || mikIshlayapti) {
            tinglashniToxtat();
            mikniToxtat();
            sahifagaAyt("ovozToxtadi()");
        }
    }

    @Override
    protected void onDestroy() {
        tinglashniToxtat();
        mikniToxtat();
        tolov.uzil();
        if (sahifa != null) sahifa.destroy();
        super.onDestroy();
    }

    /** Sahifadagi JavaScript kodini bajaradi */
    void sahifagaAyt(String kod) {
        runOnUiThread(() -> {
            if (sahifa != null) sahifa.evaluateJavascript(kod, null);
        });
    }

    private void tashqiOch(Uri manzil) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, manzil));
        } catch (Exception xato) {
            // brauzer topilmasa, hech narsa qilmaymiz
        }
    }

    /** Sahifa yuklanguncha ko‘rinadigan fon: telefon tungi rejimda bo‘lsa — qorong‘i */
    private int odatiyFon() {
        boolean tungi = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return tungi ? Color.parseColor("#0B1412") : Color.parseColor("#EDF2EF");
    }

    /** Mikrofonga ruxsat bormi; yo‘q bo‘lsa so‘raydi va false qaytaradi */
    private boolean mikrofonRuxsati() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIKROFON_SOROVI);
            return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int kod, String[] ruxsatlar, int[] natijalar) {
        super.onRequestPermissionsResult(kod, ruxsatlar, natijalar);
        boolean berildi = natijalar.length > 0 && natijalar[0] == PackageManager.PERMISSION_GRANTED;
        if (kod == MIKROFON_SOROVI) {
            if (berildi) {
                if (mikKutilmoqda) mikniBoshla();
                if (tinglash) tinglashniBoshla();
            } else {
                mikKutilmoqda = false;
                tinglash = false;
                sahifagaAyt("ovozXatosi('ruxsat')");
            }
        } else if (kod == BILDIRISHNOMA_SOROVI) {
            if (berildi) {
                Eslatma.rejalashtir(this);
                sahifagaAyt("window.eslatmaJavob && window.eslatmaJavob({qoyildi: true})");
            } else {
                xotira.edit().putBoolean(Eslatma.YOQILGAN, false).apply();
                Eslatma.rejalashtir(this);
                sahifagaAyt("window.eslatmaJavob && window.eslatmaJavob({ruxsatYoq: true})");
            }
        }
    }

    // ------------------------------------------------------------------
    // KUNLIK ESLATMA
    // ------------------------------------------------------------------

    /** Eslatmani yoqadi/o‘chiradi. Foydalanuvchi o‘zgartirganda (bosganda) bildirishnoma ruxsati so‘raladi */
    private void eslatmaniQoy(boolean yoqilsin, int soat, int daqiqa) {
        boolean oldin = xotira.getBoolean(Eslatma.YOQILGAN, false);
        boolean vaqtOzgardi = xotira.getInt(Eslatma.SOAT, -1) != soat || xotira.getInt(Eslatma.DAQIQA, -1) != daqiqa;
        xotira.edit()
                .putBoolean(Eslatma.YOQILGAN, yoqilsin)
                .putInt(Eslatma.SOAT, soat)
                .putInt(Eslatma.DAQIQA, daqiqa)
                .apply();
        boolean ozgardi = yoqilsin && (!oldin || vaqtOzgardi);
        if (yoqilsin && Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            if (ozgardi) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, BILDIRISHNOMA_SOROVI);
            } else {
                // Ruxsat keyinroq sozlamalarda olib qo‘yilgan
                xotira.edit().putBoolean(Eslatma.YOQILGAN, false).apply();
                Eslatma.rejalashtir(this);
                sahifagaAyt("window.eslatmaJavob && window.eslatmaJavob({ruxsatYoq: true})");
            }
            return;
        }
        Eslatma.rejalashtir(this);
        if (ozgardi) sahifagaAyt("window.eslatmaJavob && window.eslatmaJavob({qoyildi: true})");
    }

    // ------------------------------------------------------------------
    // GOOGLE BILAN KIRISH (telefondagi Google akkaunt orqali)
    // ------------------------------------------------------------------

    private void googleBilanKirish() {
        GetSignInWithGoogleOption tanlov = new GetSignInWithGoogleOption.Builder(GOOGLE_MIJOZ_ID).build();
        GetCredentialRequest sorov = new GetCredentialRequest.Builder().addCredentialOption(tanlov).build();
        kirishBoshqaruvchisi.getCredentialAsync(this, sorov, new CancellationSignal(), ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse javob) {
                        Credential kalit = javob.getCredential();
                        String turi = kalit.getType();
                        if (GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(turi)
                                || GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL.equals(turi)) {
                            try {
                                String token = GoogleIdTokenCredential.createFrom(kalit.getData()).getIdToken();
                                googleJavob("{\"token\":" + JSONObject.quote(token) + "}");
                                return;
                            } catch (Exception xato) {
                                // pastda umumiy xato beriladi
                            }
                        }
                        googleXato("Google javobini o‘qib bo‘lmadi. Qayta urinib ko‘ring.");
                    }

                    @Override
                    public void onError(GetCredentialException xato) {
                        if (xato instanceof GetCredentialCancellationException) googleXato(null);
                        else if (xato instanceof NoCredentialException)
                            googleXato("Telefonda Google akkaunti topilmadi. Telefon sozlamalarida Google akkaunt qo‘shing yoki pochta bilan kiring.");
                        else googleXato("Google bilan kirib bo‘lmadi. Internetni tekshirib, qayta urinib ko‘ring.");
                    }
                });
    }

    private void googleXato(String matn) {
        googleJavob(matn == null ? "{}" : "{\"xato\":" + JSONObject.quote(matn) + "}");
    }

    private void googleJavob(String json) {
        sahifagaAyt("window.googleJavob && window.googleJavob(" + json + ")");
    }

    private void googledanChiqish() {
        kirishBoshqaruvchisi.clearCredentialStateAsync(new ClearCredentialStateRequest(), new CancellationSignal(),
                ContextCompat.getMainExecutor(this), new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override public void onResult(Void natija) { }
                    @Override public void onError(ClearCredentialException xato) { }
                });
    }

    // ------------------------------------------------------------------
    // 1-USUL: OVOZ BO‘YICHA — mikrofon ovoz balandligini sahifaga yuboradi
    // ------------------------------------------------------------------

    private void mikniBoshla() {
        if (mikIshlayapti) return;
        mikKutilmoqda = true;
        if (!mikrofonRuxsati()) return;              // ruxsat berilsa, onRequestPermissionsResult qayta chaqiradi
        mikKutilmoqda = false;

        final int chastota = 16000;                  // sekundiga 16 000 o‘lchov
        int minBufer = AudioRecord.getMinBufferSize(chastota, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBufer <= 0) {
            sahifagaAyt("ovozXatosi('mikYoq')");
            return;
        }
        try {
            mikrofon = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, chastota,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minBufer, chastota));
            if (mikrofon.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("mikrofon");
            mikrofon.startRecording();
        } catch (Exception xato) {
            mikniToxtat();
            sahifagaAyt("ovozXatosi('mikYoq')");
            return;
        }

        mikIshlayapti = true;
        final AudioRecord yozgich = mikrofon;
        mikIshchisi = new Thread(() -> {
            short[] kadr = new short[chastota / 40];     // 25 ms lik bo‘lak
            StringBuilder toplam = new StringBuilder();
            int soni = 0;
            while (mikIshlayapti) {
                int oqildi = yozgich.read(kadr, 0, kadr.length);
                if (oqildi <= 0) continue;
                double yigindi = 0;
                for (int i = 0; i < oqildi; i++) {
                    double q = kadr[i] / 32768.0;
                    yigindi += q * q;
                }
                double db = 10 * Math.log10(yigindi / oqildi + 1e-12);   // ovoz balandligi, dB
                if (soni > 0) toplam.append(',');
                toplam.append(Math.round(db * 10) / 10.0);
                if (++soni >= 4) {                       // har 100 ms da sahifaga yuboramiz
                    final String royxat = "[" + toplam + "]";
                    toplam.setLength(0);
                    soni = 0;
                    runOnUiThread(() -> {
                        if (mikIshlayapti) sahifa.evaluateJavascript("window.ovozDarajasi && window.ovozDarajasi(" + royxat + ")", null);
                    });
                }
            }
        });
        mikIshchisi.start();
    }

    private void mikniToxtat() {
        mikIshlayapti = false;
        mikKutilmoqda = false;
        if (mikIshchisi != null) {
            try {
                mikIshchisi.join(300);
            } catch (InterruptedException xato) {
                // kutish to‘xtatildi
            }
            mikIshchisi = null;
        }
        if (mikrofon != null) {
            try {
                mikrofon.stop();
            } catch (Exception xato) {
                // allaqachon to‘xtagan
            }
            mikrofon.release();
            mikrofon = null;
        }
    }

    // ------------------------------------------------------------------
    // 2-USUL: SO‘Z BO‘YICHA — telefonning nutqni tanish xizmati
    // ------------------------------------------------------------------

    private void tinglashniBoshla() {
        if (!tinglash) return;
        if (!mikrofonRuxsati()) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            tinglash = false;
            sahifagaAyt("ovozXatosi('yoq')");
            return;
        }
        if (tinglovchi == null) {
            tinglovchi = SpeechRecognizer.createSpeechRecognizer(this);
            tinglovchi.setRecognitionListener(new Tinglovchi());
        }
        Intent niyat = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        niyat.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        niyat.putExtra(RecognizerIntent.EXTRA_LANGUAGE, tinglashTili);
        niyat.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);   // gap tugashini kutmasdan sanash
        niyat.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        niyat.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        try {
            tinglovchi.startListening(niyat);
        } catch (Exception xato) {
            qaytaBoshla(600);
        }
    }

    /** Bir oz kutib, tinglashni qayta boshlaydi (xizmat har gapdan keyin to‘xtaydi) */
    private void qaytaBoshla(long kechikish) {
        kutuvchi.postDelayed(this::tinglashniBoshla, kechikish);
    }

    private void tinglashniToxtat() {
        tinglash = false;
        kutuvchi.removeCallbacksAndMessages(null);
        if (tinglovchi != null) {
            try {
                tinglovchi.cancel();
                tinglovchi.destroy();
            } catch (Exception xato) {
                // allaqachon yopilgan
            }
            tinglovchi = null;
        }
    }

    /** Nutqni tanish xizmatidan keladigan natijalar */
    private class Tinglovchi implements RecognitionListener {
        @Override public void onReadyForSpeech(Bundle p) { }
        @Override public void onBeginningOfSpeech() { }
        @Override public void onRmsChanged(float d) { }
        @Override public void onBufferReceived(byte[] b) { }
        @Override public void onEndOfSpeech() { }
        @Override public void onEvent(int turi, Bundle p) { }

        @Override
        public void onPartialResults(Bundle natija) {
            sahifagaYubor(natija, false);
        }

        @Override
        public void onResults(Bundle natija) {
            xatolarKetmaKet = 0;
            sahifagaYubor(natija, true);
            if (tinglash) qaytaBoshla(100);
        }

        @Override
        public void onError(int xato) {
            if (!tinglash) return;
            if (xato == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                tinglashniToxtat();
                sahifagaAyt("ovozXatosi('ruxsat')");
            } else if (xato == SpeechRecognizer.ERROR_NETWORK || xato == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                tinglashniToxtat();
                sahifagaAyt("ovozXatosi('internet','kod " + xato + "')");
            } else if (xato == 12 || xato == 13) {      // til qo‘llanmaydi / til paketi yo‘q (Android 12+)
                tinglashniToxtat();
                sahifagaAyt("ovozXatosi('til','kod " + xato + "')");
            } else if (++xatolarKetmaKet > 12) {          // juda ko‘p ketma-ket xato: to‘xtatamiz
                tinglashniToxtat();
                sahifagaAyt("ovozXatosi('yoq','kod " + xato + "')");
            } else {
                // Jimlik yoki tanilmagan gap: tinglash davom etadi
                if (xato == SpeechRecognizer.ERROR_RECOGNIZER_BUSY && tinglovchi != null) {
                    tinglovchi.destroy();
                    tinglovchi = null;
                }
                qaytaBoshla(xato == SpeechRecognizer.ERROR_NO_MATCH || xato == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ? 150 : 600);
            }
        }

        private void sahifagaYubor(Bundle natija, boolean yakuniy) {
            ArrayList<String> matnlar = natija.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (matnlar == null || matnlar.isEmpty()) return;
            if (!yakuniy) xatolarKetmaKet = 0;
            sahifagaAyt("window.ovozdanKeldi && window.ovozdanKeldi(" + JSONObject.quote(matnlar.get(0)) + "," + yakuniy + ")");
        }
    }

    /** Sahifadagi JavaScript chaqira oladigan funksiyalar (window.Ilova) */
    public class Ilova {
        /** Ilova versiyasi, masalan "1.3" */
        @JavascriptInterface
        public String versiya() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception xato) {
                return "";
            }
        }

        /** Eski versiyadan (1.2 va undan oldingi) ko‘chirilgan hisob; bir marta beriladi */
        @JavascriptInterface
        public String eskiHolat() {
            String eski = xotira.getString("eski_holat", "");
            if (!eski.isEmpty()) xotira.edit().remove("eski_holat").apply();
            return eski;
        }

        /** kochirish.html eski hisobni shu yerga beradi, keyin asosiy sahifa ochiladi */
        @JavascriptInterface
        public void eskiHolatniSaqla(final String eski) {
            runOnUiThread(() -> {
                xotira.edit()
                        .putString("eski_holat", eski == null ? "" : eski)
                        .putBoolean("kochirildi", true)
                        .apply();
                tarixniTozala = true;
                sahifa.loadUrl(BOSH_MANZIL);
            });
        }

        /** "Ekran o‘chmasin": true bo‘lsa ekran o‘chmaydi */
        @JavascriptInterface
        public void ekranniYoqiqTut(final boolean yoqilsin) {
            runOnUiThread(() -> {
                if (yoqilsin) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        /** Sahifa foni va tizim panellaridagi belgilar rangi (kunduzgi/tungi mavzu) */
        @JavascriptInterface
        public void fonRangi(final String rang, final boolean qorongi) {
            runOnUiThread(() -> {
                try {
                    int fon = Color.parseColor(rang.trim());
                    ildiz.setBackgroundColor(fon);
                    sahifa.setBackgroundColor(fon);
                } catch (Exception xato) {
                    // noto‘g‘ri rang kelsa, avvalgisi qoladi
                }
                WindowInsetsControllerCompat panellar = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                panellar.setAppearanceLightStatusBars(!qorongi);
                panellar.setAppearanceLightNavigationBars(!qorongi);
            });
        }

        /** Pro'ni sotib olish (Google Play to‘lov oynasi) */
        @JavascriptInterface
        public void proSotibOl() {
            runOnUiThread(() -> tolov.sotibOl());
        }

        /** Google Play'dagi xaridlarni qayta tekshirish ("Xaridni tiklash") */
        @JavascriptInterface
        public void proniTekshir() {
            runOnUiThread(() -> tolov.xaridlarniTekshir());
        }

        /** Google bilan kirish oynasi */
        @JavascriptInterface
        public void googleBilanKirish() {
            runOnUiThread(MainActivity.this::googleBilanKirish);
        }

        /** Akkauntdan chiqilganda: telefon keyingi safar qaysi Google akkauntni tanlashni so‘raydi */
        @JavascriptInterface
        public void googledanChiqish() {
            runOnUiThread(MainActivity.this::googledanChiqish);
        }

        /** Kunlik eslatma: yoqish/o‘chirish va vaqti */
        @JavascriptInterface
        public void eslatmaQoy(final boolean yoqilsin, final int soat, final int daqiqa) {
            runOnUiThread(() -> eslatmaniQoy(yoqilsin, soat, daqiqa));
        }

        /** «Ovoz bo‘yicha»: mikrofonni yoqadi */
        @JavascriptInterface
        public void mikniBoshla() {
            runOnUiThread(MainActivity.this::mikniBoshla);
        }

        /** «Ovoz bo‘yicha»: mikrofonni o‘chiradi */
        @JavascriptInterface
        public void mikniToxtat() {
            runOnUiThread(MainActivity.this::mikniToxtat);
        }

        /** «So‘z bo‘yicha»: telefonda nutqni tanish xizmati bormi */
        @JavascriptInterface
        public boolean ovozBormi() {
            return SpeechRecognizer.isRecognitionAvailable(MainActivity.this);
        }

        /** «So‘z bo‘yicha»: tinglashni boshlaydi */
        @JavascriptInterface
        public void ovozniBoshla(final String til) {
            runOnUiThread(() -> {
                if (til != null && til.length() > 0) tinglashTili = til;
                tinglash = true;
                xatolarKetmaKet = 0;
                tinglashniBoshla();
            });
        }

        /** «So‘z bo‘yicha»: tinglashni to‘xtatadi */
        @JavascriptInterface
        public void ovozniToxtat() {
            runOnUiThread(MainActivity.this::tinglashniToxtat);
        }
    }
}
