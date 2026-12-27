package com.gamespace.helper;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

/** Feeds the original Game library ("My Games") screen from local data instead of the vivo server. */
public final class LocalLibrary {
    private static final String TAG = "GsLibrary";

    private LocalLibrary() {
    }

    private static Context appContext() {
        try {
            Object app = Class.forName("com.vivo.frameworkbase.AppContext").getMethod("a").invoke(null);
            if (app instanceof Context) return (Context) app;
        } catch (Throwable t) {
        }
        try {
            Object o = Class.forName("com.vivo.gamespace.GameSpaceApplication").getField("P").get(null);
            Object a = o.getClass().getField("a").get(o);
            if (a instanceof Context) return (Context) a;
        } catch (Throwable t) {
        }
        return null;
    }

    /** Called instead of the server call for clientRequest/space/gameFolder. Returns a ParsedEntity. */
    public static java.io.Serializable fetch(Object parser, java.util.HashMap params) {
        try {
            Context ctx = appContext();
            if (ctx == null) return null;
            JSONObject root = new JSONObject();
            root.put("code", 0);
            JSONObject data = new JSONObject();
            JSONArray favoured = new JSONArray();
            JSONObject listRoot = new JSONObject(LocalGameList.buildJson(ctx));
            JSONArray items = listRoot.optJSONArray("msg");
            if (items != null) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i);
                    if (item == null) continue;
                    JSONObject card = new JSONObject(item.toString());
                    long secs = card.optLong("totalUsedSeconds", 0);
                    JSONObject info = new JSONObject();
                    info.put("playDuration", secs);
                    info.put("lastLaunchTime", System.currentTimeMillis() / 1000);
                    card.put("cardInfo", info);
                    favoured.put(card);
                }
            }
            data.put("favoured", favoured);
            data.put("appointedGames", new JSONArray());
            data.put("disfavored", new JSONArray());
            data.put("quickGame", new JSONArray());
            data.put("show5Elements", false);
            root.put("data", data);
            Class<?> parseCls = Class.forName("com.vivo.gamespace.ui.main.gamefolder.MyGameInfoParse");
            Object parse = parseCls.newInstance();
            Object entity = parseCls.getMethod("parseData", JSONObject.class).invoke(parse, root);
            Log.i(TAG, "library cards=" + favoured.length());
            return (java.io.Serializable) entity;
        } catch (Throwable t) {
            Log.e(TAG, "fetch fail", t);
            return null;
        }
    }
}
