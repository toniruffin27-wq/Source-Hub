package com.source.hub;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import org.json.JSONObject;

/**
 * Real-time signature-verified EcosystemBus for SourceHub <-> SEVZ / SourceBots / Great Source AI.
 */
public final class EcosystemBus {
    private final Context ctx;

    public EcosystemBus(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public int broadcast(EcosystemEvents.Type type, Object... kv) {
        EcosystemEvents.Event ev = EcosystemEvents.make(EcosystemPins.SOURCEHUB, type, System.currentTimeMillis(), kv);
        String payload = ev.encode();
        int sent = 0;
        for (String pkg : EcosystemEvents.PEERS) {
            if (!installed(ctx, pkg)) continue;
            if (!pinned(ctx, pkg)) continue;
            Intent intent = new Intent(EcosystemEvents.ACTION_EVENT)
                    .setPackage(pkg)
                    .putExtra(EcosystemEvents.EXTRA_EVENT, payload);
            try {
                ctx.sendBroadcast(intent);
                sent++;
            } catch (Exception ignored) {}
        }
        return sent;
    }

    public boolean handOff(Context activity, String pkg, String title, String summary, String memoryCursor) {
        if (!installed(ctx, pkg) || !pinned(ctx, pkg)) return false;
        try {
            JSONObject h = new JSONObject()
                    .put("from", EcosystemPins.SOURCEHUB)
                    .put("title", title == null ? "" : title)
                    .put("summary", summary == null ? "" : summary)
                    .put("cursor", memoryCursor == null ? "" : memoryCursor)
                    .put("ts", System.currentTimeMillis());
            Intent i = new Intent(EcosystemEvents.ACTION_HANDOFF)
                    .setPackage(pkg)
                    .putExtra(EcosystemEvents.EXTRA_HANDOFF, h.toString());
            if (i.resolveActivity(ctx.getPackageManager()) == null) {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch == null) return false;
                launch.putExtra(EcosystemEvents.EXTRA_HANDOFF, h.toString());
                activity.startActivity(launch);
            } else if (Build.VERSION.SDK_INT >= 34) {
                activity.startActivity(i, ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
            } else {
                activity.startActivity(i);
            }
            broadcast(EcosystemEvents.Type.HANDOFF, "target", pkg, "title", title);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean installed(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    public static boolean pinned(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            Signature[] sig;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo == null || pi.signingInfo.hasMultipleSigners()) return false;
                Signature[] hist = pi.signingInfo.getSigningCertificateHistory();
                sig = (hist == null || hist.length == 0) ? null : new Signature[]{hist[hist.length - 1]};
            } else {
                sig = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures;
            }
            return sig != null && sig.length == 1 && EcosystemPins.pinned(pkg, EcosystemPins.sha256Hex(sig[0].toByteArray()));
        } catch (Exception e) {
            return false;
        }
    }
}
