package com.example.movietracker.utils;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Menyimpan riwayat percakapan chatbot AI per pengguna.
 * Riwayat tetap ada walaupun halaman chat ditutup atau aplikasi ditutup.
 */
public final class ChatHistoryStore {

    private static final String PREFS = "chat_history_";
    private static final String KEY = "messages";
    private static final int MAX_MESSAGES = 200;

    private ChatHistoryStore() {
    }

    public static class Message {
        public boolean user;
        public String sender = "";
        public String text = "";
        public long time;

        public Message() {
        }

        public Message(boolean user, String sender, String text) {
            this.user = user;
            this.sender = sender;
            this.text = text;
            this.time = System.currentTimeMillis();
        }
    }

    public static List<Message> load(Context context, int userId) {
        List<Message> out = new ArrayList<>();
        String raw = prefs(context, userId).getString(KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                Message m = new Message();
                m.user = o.optBoolean("user", false);
                m.sender = o.optString("sender", "");
                m.text = o.optString("text", "");
                m.time = o.optLong("time", 0);
                if (!m.text.isEmpty()) out.add(m);
            }
        } catch (Exception ignored) {
            // Data rusak: mulai dari riwayat kosong.
        }
        return out;
    }

    public static void append(Context context, int userId, Message message) {
        if (message == null || message.text == null || message.text.trim().isEmpty()) return;
        List<Message> list = load(context, userId);
        list.add(message);
        if (list.size() > MAX_MESSAGES) {
            list = new ArrayList<>(list.subList(list.size() - MAX_MESSAGES, list.size()));
        }
        save(context, userId, list);
    }

    public static void clear(Context context, int userId) {
        prefs(context, userId).edit().remove(KEY).apply();
    }

    private static void save(Context context, int userId, List<Message> list) {
        JSONArray array = new JSONArray();
        for (Message m : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("user", m.user);
                o.put("sender", m.sender);
                o.put("text", m.text);
                o.put("time", m.time);
                array.put(o);
            } catch (Exception ignored) {
            }
        }
        prefs(context, userId).edit().putString(KEY, array.toString()).apply();
    }

    private static SharedPreferences prefs(Context context, int userId) {
        return context.getSharedPreferences(PREFS + userId, Context.MODE_PRIVATE);
    }
}
