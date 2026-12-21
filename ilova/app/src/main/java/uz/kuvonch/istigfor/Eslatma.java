package uz.kuvonch.istigfor;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.Calendar;

/**
 * Kunlik eslatma (Pro): har kuni belgilangan vaqtda «Istig‘for aytdingizmi?» bildirishnomasi.
 *
 * Vaqt ilovaning xotirasida (SharedPreferences) saqlanadi. Eslatma telefonning o‘zida rejalashtiriladi
 * (AlarmManager), internet kerak emas. Telefon qayta yoqilganda yoki ilova yangilanganda
 * shu sinf eslatmani qaytadan qo‘yadi.
 */
public class Eslatma extends BroadcastReceiver {

    static final String YOQILGAN = "eslatma_yoqilgan";
    static final String SOAT = "eslatma_soat";
    static final String DAQIQA = "eslatma_daqiqa";
    private static final String KANAL = "kunlik_eslatma";
    private static final int RAQAM = 33;

    /** Sozlamaga qarab keyingi eslatmani qo‘yadi yoki olib tashlaydi */
    static void rejalashtir(Context ctx) {
        SharedPreferences x = ctx.getSharedPreferences("istigfor", Context.MODE_PRIVATE);
        AlarmManager soatlar = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (soatlar == null) return;
        PendingIntent niyat = PendingIntent.getBroadcast(ctx, RAQAM, new Intent(ctx, Eslatma.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (!x.getBoolean(YOQILGAN, false)) {
            soatlar.cancel(niyat);
            return;
        }
        Calendar vaqt = Calendar.getInstance();
        vaqt.set(Calendar.HOUR_OF_DAY, x.getInt(SOAT, 20));
        vaqt.set(Calendar.MINUTE, x.getInt(DAQIQA, 0));
        vaqt.set(Calendar.SECOND, 0);
        vaqt.set(Calendar.MILLISECOND, 0);
        if (vaqt.getTimeInMillis() <= System.currentTimeMillis() + 1000) vaqt.add(Calendar.DAY_OF_MONTH, 1);
        // Aniq soniya shart emas: telefon quvvatni tejash uchun bir necha daqiqa surishi mumkin
        soatlar.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, vaqt.getTimeInMillis(), niyat);
    }

    @Override
    public void onReceive(Context ctx, Intent niyat) {
        String amal = niyat.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(amal) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(amal)) {
            rejalashtir(ctx);
            return;
        }
        SharedPreferences x = ctx.getSharedPreferences("istigfor", Context.MODE_PRIVATE);
        if (x.getBoolean(YOQILGAN, false)) korsat(ctx);
        rejalashtir(ctx);                                // ertangi eslatma
    }

    /** Bildirishnomani chiqaradi; bosilsa ilova ochiladi */
    private static void korsat(Context ctx) {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel kanal = new NotificationChannel(KANAL, ctx.getString(R.string.eslatma_kanal), NotificationManager.IMPORTANCE_DEFAULT);
            kanal.setDescription(ctx.getString(R.string.eslatma_kanal_izoh));
            NotificationManager boshqaruvchi = ctx.getSystemService(NotificationManager.class);
            if (boshqaruvchi != null) boshqaruvchi.createNotificationChannel(kanal);
        }
        Intent ochish = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent bosilsa = PendingIntent.getActivity(ctx, 0, ochish, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder xabar = new NotificationCompat.Builder(ctx, KANAL)
                .setSmallIcon(R.drawable.ic_eslatma)
                .setColor(0xFF007A5E)
                .setContentTitle(ctx.getString(R.string.eslatma_sarlavha))
                .setContentText(ctx.getString(R.string.eslatma_matn))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(ctx.getString(R.string.eslatma_matn)))
                .setContentIntent(bosilsa)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(ctx).notify(RAQAM, xabar.build());
        } catch (SecurityException xato) {
            // ruxsat olib qo‘yilgan bo‘lsa, eslatma chiqmaydi
        }
    }
}
