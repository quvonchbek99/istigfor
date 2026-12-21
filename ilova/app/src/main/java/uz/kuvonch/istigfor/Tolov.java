package uz.kuvonch.istigfor;

import android.app.Activity;
import android.content.SharedPreferences;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import org.json.JSONObject;

import java.util.Collections;
import java.util.List;

/**
 * Pro: Google Play orqali bir martalik xarid ($1, umrbod).
 *
 * Google Play Console'da «pro_umrbod» nomli bir martalik mahsulot (In-app product) ochilgan bo‘lishi kerak.
 * Xarid holati sahifaga JSON ko‘rinishida yuboriladi (window.proHolati):
 *   { tayyor: true/false, bor: true/false, narx: "12 900 so‘m", kutilmoqda: true, xato: "..." }
 * «bor» faqat Google Play aniq javob berganda yuboriladi: internet yoki Play bo‘lmasa,
 * sahifa oxirgi ma’lum holatni saqlab turadi.
 */
final class Tolov implements PurchasesUpdatedListener {

    /** Google Play Console'dagi mahsulot nomi (Product ID) */
    static final String MAHSULOT = "pro_umrbod";

    interface Javob {
        void yubor(String json);
    }

    private final Activity faoliyat;
    private final Javob javob;
    private final SharedPreferences xotira;
    private final BillingClient mijoz;
    private ProductDetails mahsulot;          // narx va xarid uchun Google Play ma’lumoti
    private String narx = "";

    Tolov(Activity faoliyat, Javob javob) {
        this.faoliyat = faoliyat;
        this.javob = javob;
        this.xotira = faoliyat.getSharedPreferences("istigfor", Activity.MODE_PRIVATE);
        this.narx = xotira.getString("pro_narx", "");
        this.mijoz = BillingClient.newBuilder(faoliyat)
                .setListener(this)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build();
    }

    /** Google Play to‘lov xizmatiga ulanadi, so‘ng narx va avvalgi xaridlarni so‘raydi */
    void ulan() {
        mijoz.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(BillingResult natija) {
                if (natija.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    mahsulotniOl();
                    xaridlarniTekshir();
                } else {
                    yubor(false, null, false, null);   // Play yo‘q yoki ishlamayapti: oxirgi holat qoladi
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                // enableAutoServiceReconnection() o‘zi qayta ulanadi
            }
        });
    }

    void uzil() {
        mijoz.endConnection();
    }

    /** Mahsulot narxini (mahalliy valyutada) Google Play'dan oladi */
    private void mahsulotniOl() {
        QueryProductDetailsParams sorov = QueryProductDetailsParams.newBuilder()
                .setProductList(Collections.singletonList(QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(MAHSULOT)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()))
                .build();
        mijoz.queryProductDetailsAsync(sorov, (natija, royxat) -> {
            if (natija.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
            for (ProductDetails d : royxat.getProductDetailsList()) {
                if (!MAHSULOT.equals(d.getProductId())) continue;
                mahsulot = d;
                List<ProductDetails.OneTimePurchaseOfferDetails> takliflar = d.getOneTimePurchaseOfferDetailsList();
                if (takliflar != null && !takliflar.isEmpty()) {
                    narx = takliflar.get(0).getFormattedPrice();
                    xotira.edit().putString("pro_narx", narx).apply();
                }
            }
            yubor(true, null, false, null);
        });
    }

    /** Sotib olingan (va qaytarib berilmagan) xaridlarni tekshiradi */
    void xaridlarniTekshir() {
        if (!mijoz.isReady()) return;
        mijoz.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
                (natija, xaridlar) -> {
                    if (natija.getResponseCode() == BillingClient.BillingResponseCode.OK) xaridlarniKorib(xaridlar);
                });
    }

    /** Google Play to‘lov oynasini ochadi */
    void sotibOl() {
        if (!mijoz.isReady() || mahsulot == null) {
            yubor(mijoz.isReady(), null, false, "Pro hozircha mavjud emas. Ilovani Google Play'dan o‘rnatganingizni va internet borligini tekshiring.");
            if (mijoz.isReady()) mahsulotniOl();
            return;
        }
        BillingFlowParams.ProductDetailsParams.Builder mahsulotParam = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(mahsulot);
        List<ProductDetails.OneTimePurchaseOfferDetails> takliflar = mahsulot.getOneTimePurchaseOfferDetailsList();
        if (takliflar != null && !takliflar.isEmpty()) mahsulotParam.setOfferToken(takliflar.get(0).getOfferToken());
        BillingFlowParams param = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(Collections.singletonList(mahsulotParam.build()))
                .build();
        BillingResult natija = mijoz.launchBillingFlow(faoliyat, param);
        if (natija.getResponseCode() != BillingClient.BillingResponseCode.OK) {
            yubor(true, null, false, "To‘lov oynasini ochib bo‘lmadi (kod " + natija.getResponseCode() + ").");
        }
    }

    /** Xarid tugaganda (yoki bekor qilinganda) Google Play shu yerga javob beradi */
    @Override
    public void onPurchasesUpdated(BillingResult natija, List<Purchase> xaridlar) {
        int kod = natija.getResponseCode();
        if (kod == BillingClient.BillingResponseCode.OK && xaridlar != null) {
            xaridlarniKorib(xaridlar);
        } else if (kod == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            xaridlarniTekshir();                       // avval sotib olingan: tiklaymiz
        } else if (kod != BillingClient.BillingResponseCode.USER_CANCELED) {
            yubor(true, null, false, "To‘lov amalga oshmadi (kod " + kod + "). Qayta urinib ko‘ring.");
        }
    }

    /** Pro xaridi bormi: bor bo‘lsa tasdiqlanadi (3 kun ichida tasdiqlanmasa, Google pulni qaytaradi) */
    private void xaridlarniKorib(List<Purchase> xaridlar) {
        boolean bor = false;
        boolean kutilmoqda = false;
        for (Purchase x : xaridlar) {
            if (!x.getProducts().contains(MAHSULOT)) continue;
            if (x.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                bor = true;
                if (!x.isAcknowledged()) {
                    mijoz.acknowledgePurchase(
                            AcknowledgePurchaseParams.newBuilder().setPurchaseToken(x.getPurchaseToken()).build(),
                            tasdiq -> { });
                }
            } else if (x.getPurchaseState() == Purchase.PurchaseState.PENDING) {
                kutilmoqda = true;
            }
        }
        xotira.edit().putBoolean("pro", bor).apply();
        yubor(true, bor, kutilmoqda, null);
    }

    private void yubor(boolean tayyor, Boolean bor, boolean kutilmoqda, String xato) {
        try {
            JSONObject m = new JSONObject();
            m.put("tayyor", tayyor);
            if (bor != null) m.put("bor", bor.booleanValue());
            if (!narx.isEmpty()) m.put("narx", narx);
            if (kutilmoqda) m.put("kutilmoqda", true);
            if (xato != null) m.put("xato", xato);
            javob.yubor(m.toString());
        } catch (Exception e) {
            // JSON yasashda xato bo‘lmaydi
        }
    }
}
