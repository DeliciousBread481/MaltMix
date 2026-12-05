package com.deliciousbread481.maltmix.util;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

public class VolumeStore {

    private static final String PREF_NAME = "volume_store";
    private static final String KEY_MAP = "map";
    public static final int DEFAULT_VOLUME = 100;

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getVolume(Context ctx, String songId) {
        Map<String, Integer> map = loadAll(ctx);
        Integer v = map.get(songId);
        return v != null ? v : DEFAULT_VOLUME;
    }

    public static void setVolume(Context ctx, String songId, int percent) {
        Map<String, Integer> map = loadAll(ctx);
        if (percent == DEFAULT_VOLUME) {
            map.remove(songId);
        } else {
            map.put(songId, percent);
        }
        saveAll(ctx, map);
    }

    public static void removeVolume(Context ctx, String songId) {
        Map<String, Integer> map = loadAll(ctx);
        if (map.remove(songId) != null) {
            saveAll(ctx, map);
        }
    }

    public static void clear(Context ctx) {
        prefs(ctx).edit().remove(KEY_MAP).apply();
    }

    public static Map<String, Integer> loadAll(Context ctx) {
        String json = prefs(ctx).getString(KEY_MAP, null);
        if (json == null) return new HashMap<>();
        try {
            Type t = new TypeToken<Map<String, Integer>>() {}.getType();
            Map<String, Integer> map = new Gson().fromJson(json, t);
            return map != null ? map : new HashMap<>();
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private static void saveAll(Context ctx, Map<String, Integer> map) {
        prefs(ctx).edit()
                .putString(KEY_MAP, new Gson().toJson(map))
                .apply();
    }
}