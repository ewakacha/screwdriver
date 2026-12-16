package pl.ewakacha.screwdriver;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

class Dictionary {
    // Zmiana nazwy przy zmianie danych wymusza odczyt nowej bazy po aktualizacji APK.
    // Nie dotykamy pliku moje_slowa.txt ani ustawień ramki.
    private static final String DB_NAME = "dictionary-v11.db";
    private static final Set<String> SKIP = new HashSet<>(Arrays.asList("a","an","the","at"));

    private static synchronized File databaseFile(Context context) throws IOException {
        File file = new File(context.getFilesDir(), DB_NAME);
        if (!file.exists() || file.length() == 0) {
            File temp = new File(context.getFilesDir(), DB_NAME + ".tmp");
            try (InputStream in = context.getAssets().open("dictionary.db");
                 OutputStream out = new FileOutputStream(temp)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            }
            if (!temp.renameTo(file)) throw new IOException("database copy");
        }
        return file;
    }

    static void warmUp(Context context) {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(databaseFile(context).getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
            find(db, "long");
        } catch (Exception e) {
            android.util.Log.w("Screwdriver", "Nie udało się przygotować bazy", e);
        }
    }

    private static String normalize(String word) {
        return word.trim().replaceAll("^[^\\p{L}]+|[^\\p{L}]+$", "")
            .replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static String lookup(Context context, String raw) {
        String word = normalize(raw);
        if (word.isEmpty() || SKIP.contains(word)) return raw;
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(databaseFile(context).getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
            Map<String,String> own = customWords(context);
            String exact = resolve(db, own, word);
            if (!exact.isEmpty()) return raw + "\n" + exact;
            String[] words = word.split(" ");
            if (words.length == 1) return raw + "\nBrak hasła";
            StringBuilder result = new StringBuilder();
            for (String part : words) {
                part = normalize(part);
                if (part.isEmpty() || SKIP.contains(part)) continue;
                String meaning = resolve(db, own, part);
                if (meaning.isEmpty()) continue;
                if (result.length() > 0) result.append("\n");
                result.append(part).append(": ").append(meaning.replace("\n", "; "));
            }
            return result.length() == 0 ? raw + "\nBrak hasła" : result.toString();
        } catch (Exception e) {
            android.util.Log.w("Screwdriver", "Błąd bazy słownika", e);
            return raw + "\nSłownik niedostępny";
        }
    }

    private static String resolve(SQLiteDatabase db, Map<String,String> own, String word) {
        if (own.containsKey(word)) return own.get(word);
        String exact = find(db, word);
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        if (!exact.isEmpty()) seen.addAll(Arrays.asList(exact.split("\n")));
        StringBuilder out = new StringBuilder(exact);
        try (Cursor c = db.rawQuery("SELECT lemma FROM forms WHERE word=? ORDER BY lemma", new String[]{word})) {
            while (c.moveToNext()) {
                String lemma = c.getString(0);
                if (!lemma.equals(word)) appendMeaning(out, seen, lemma, meaning(db, own, lemma), false);
            }
        }

        // Jeśli nie ma ani dokładnego hasła, ani pewnej odmiany, ostrożnie
        // szukamy regularnej formy. Wynik jawnie oznaczamy jako możliwy.
        if (out.length() == 0) {
            for (String lemma : Inflections.candidates(word)) {
                appendMeaning(out, seen, lemma, meaning(db, own, lemma), true);
            }
        }
        return out.toString();
    }

    private static String meaning(SQLiteDatabase db, Map<String,String> own, String word) {
        return own.containsKey(word) ? own.get(word) : find(db, word);
    }

    private static void appendMeaning(StringBuilder out, Set<String> seen, String lemma, String meaning, boolean tentative) {
        for (String g : meaning.split("\n")) {
            if (g.isEmpty() || !seen.add(g)) continue;
            if (out.length() > 0) out.append("\n");
            out.append(tentative ? "możliwa forma od " : "od ").append(lemma).append(": ").append(g);
        }
    }

    private static Map<String,String> customWords(Context c) {
        Map<String,String> own = new LinkedHashMap<>();
        File f = new File(c.getFilesDir(), "moje_slowa.txt");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                f.exists() ? new FileInputStream(f) : c.getAssets().open("moje_slowa.txt"),
                java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().startsWith("#")) continue;
                int i = line.indexOf('=');
                if (i > 0) {
                    String k = normalize(line.substring(0, i));
                    String v = line.substring(i+1).trim();
                    if (!k.isEmpty() && !v.isEmpty() && !own.containsKey(k)) own.put(k, v);
                }
            }
        } catch (IOException ignored) {}
        return own;
    }

    private static String find(SQLiteDatabase db, String word) {
        LinkedHashSet<String> meanings = new LinkedHashSet<>();
        try (Cursor c = db.rawQuery("SELECT DISTINCT gloss FROM entries WHERE word=? ORDER BY CASE WHEN lemma=? THEN 0 ELSE 1 END", new String[]{word,word})) {
            while (c.moveToNext()) {
                String g = c.getString(0).trim();
                if (!g.isEmpty()) meanings.add(g);
            }
        }
        return android.text.TextUtils.join("\n", meanings);
    }
}
