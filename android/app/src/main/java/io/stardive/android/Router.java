package io.stardive.android;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;

final class Router {
    static final String ALIAS = "stardive_openrouter_v1";
    static final String ENDPOINT = "https://openrouter.ai/api/v1/chat/completions";
    private static KeyStore store() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); return ks;
    }
    static void save(Context c, String model, String token) throws Exception {
        KeyStore ks = store();
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build()); kg.generateKey();
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,(SecretKey) ks.getKey(ALIAS,null));
        String iv=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP);
        String blob=Base64.encodeToString(cipher.doFinal(token.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        if (!c.getSharedPreferences("provider",0).edit().putString("model",model).putString("cipher",iv+"."+blob).commit())
            throw new IOException("Could not save");
    }
    static void clear(Context c) throws Exception {
        if (!c.getSharedPreferences("provider",0).edit().clear().commit()) throw new IOException("Could not clear");
        store().deleteEntry(ALIAS);
    }
    static String token(Context c) throws Exception {
        String[] parts=c.getSharedPreferences("provider",0).getString("cipher","").split("\\.",-1);
        if(parts.length!=2) throw new IOException("Configure OpenRouter first");
        SecretKey k=(SecretKey)store().getKey(ALIAS,null);
        if(k==null) throw new IOException("API key missing; save it again");
        Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
        cp.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        return new String(cp.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    static Commands.Plan route(Context c, String prompt) throws Exception {
        String model=c.getSharedPreferences("provider",0).getString("model","");
        String instructions="Return ONLY a single JSON object with string fields action and argument. "
            +"Actions: open (exact app label), settings (empty argument), search (plain query), maps (place name), "
            +"draft (plain text preview), calculate (one binary expression with ASCII numbers and + - * /). "
            +"Do not return commands, URLs, extra fields, or a list. Use unsupported if request is outside these actions.";
        JSONObject body=new JSONObject().put("model",model).put("max_tokens",180)
            .put("messages",new JSONArray().put(new JSONObject().put("role","system").put("content",instructions))
                .put(new JSONObject().put("role","user").put("content",prompt)));
        HttpsURLConnection conn=(HttpsURLConnection)new URL(ENDPOINT).openConnection();
        try {
            conn.setInstanceFollowRedirects(false); conn.setConnectTimeout(12000); conn.setReadTimeout(18000);
            conn.setRequestMethod("POST"); conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type","application/json"); conn.setRequestProperty("Authorization","Bearer "+token(c));
            try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int status=conn.getResponseCode();
            if(status!=200) throw new IOException("OpenRouter HTTP "+status);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=conn.getInputStream()){
                byte[] buffer=new byte[2048]; int n; while((n=in.read(buffer))!=-1){
                    if(bytes.size()+n>65536) throw new IOException("Response too large"); bytes.write(buffer,0,n);
                }
            }
            String s=new JSONObject(bytes.toString("UTF-8")).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").strip();
            JSONObject p=new JSONObject(s);
            if(p.length()!=2 || !(p.opt("action") instanceof String) || !(p.opt("argument") instanceof String)) return null;
            return Commands.create(p.getString("action"),p.getString("argument"));
        } finally {conn.disconnect();}
    }
}
