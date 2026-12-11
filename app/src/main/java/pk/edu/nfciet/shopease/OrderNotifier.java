package pk.edu.nfciet.shopease;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

public class OrderNotifier {

    private static final String CHANNEL_ID = "orders";

    @SuppressLint("MissingPermission")
    public static void show(Context ctx, String orderId) {
        // 1. channel (needed on Android 8.0+, our minimum is 8.0)
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Orders", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Updates about your orders");
        ctx.getSystemService(NotificationManager.class).createNotificationChannel(channel);

        // no permission on Android 13+? then do nothing
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        // what happens when the user taps the notification
        Intent open = new Intent(ctx, ProductListActivity.class);
        PendingIntent tap = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE);

        // 2. build
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_shopping_cart)
                .setContentTitle("Order placed")
                .setContentText("Order " + orderId + ": delivery in 3–5 days.")
                .setContentIntent(tap)
                .setAutoCancel(true);   // disappears when tapped

        // 3. show
        NotificationManagerCompat.from(ctx).notify(1001, b.build());
    }
}
