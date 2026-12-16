package pl.ewakacha.screwdriver;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.LineHeightSpan;
import java.io.*;
import java.util.*;

class Dictionary {
    // Dwa niezależne pliki zachowują licencje źródeł. Numer w nazwie
    // zmieniamy tylko w razie zmiany danej bazy. Własne słowa są nietknięte.
    private static final String OLD_DB = "dictionary-v11.db";
    private static final String KO_DB = "koreader-v12.db";
    private static final Set<String> SKIP = new HashSet<>(Arrays.asList("a","an","the","at"));
    private static final Set<String> NOT_POSSESSIVE = new HashSet<>(Arrays.asList(
        "he","she","it","that","there","here","what","who","where","when","how","let"));

    private static synchronized File databaseFile(Context context, String name, String asset) throws IOException {
        File file = new File(context.getFilesDir(), name);
        if (!file.exists() || file.length() == 0) {
            File temp = new File(context.getFilesDir(), name + ".tmp");
            try (InputStream in = context.getAssets().open(asset);
                 OutputStream out = new FileOutputStream(temp)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            }
            if (!temp.renameTo(file)) throw new IOException("database copy");
        }
        return file;
    }

    private static SQLiteDatabase open(Context c, String name, String asset) {
        try {
            return SQLiteDatabase.openDatabase(databaseFile(c,name,asset).getPath(),null,SQLiteDatabase.OPEN_READONLY);
        } catch(Exception e) {
            android.util.Log.w("Screwdriver","Nie udało się otworzyć "+name,e);
            return null;
        }
    }

    static void warmUp(Context context) {
        try (SQLiteDatabase ko = open(context,KO_DB,"koreader.db");
             SQLiteDatabase old = open(context,OLD_DB,"dictionary.db")) {
            find(ko,"long");
            find(old,"long");
        } catch (Exception e) {
            android.util.Log.w("Screwdriver", "Nie udało się przygotować bazy", e);
        }
    }

    private static String normalize(String word) {
        return word.trim().replace('’', '\'').replaceAll("^[^\\p{L}]+|[^\\p{L}]+$", "")
            .replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static CharSequence lookup(Context context, String raw) {
        String word = normalize(raw);
        if (word.isEmpty() || SKIP.contains(word)) return raw;
        try (SQLiteDatabase ko = open(context,KO_DB,"koreader.db");
             SQLiteDatabase old = open(context,OLD_DB,"dictionary.db")) {
            SpannableStringBuilder result = new SpannableStringBuilder();
            int gap = Math.max(1, Math.round(5 * context.getResources().getDisplayMetrics().density));
            if(ko==null && old==null) {
                addEntry(result,raw,"Słownik niedostępny",gap);
                return result;
            }
            Map<String,String> own = customWords(context);
            String exact = resolve(ko, old, own, word);
            if (!exact.isEmpty()) {
                addEntry(result,raw,exact,gap);
                return result;
            }
            String[] words = word.split(" ");
            if (words.length == 1) {
                addEntry(result,raw,"Brak hasła",gap);
                return result;
            }
            for (String part : words) {
                part = normalize(part);
                if (part.isEmpty() || SKIP.contains(part)) continue;
                String meaning = resolve(ko,old,own,part);
                if (meaning.isEmpty()) continue;
                addEntry(result,part,meaning,gap);
            }
            if (result.length()==0) addEntry(result,raw,"Brak hasła",gap);
            return result;
        } catch (Exception e) {
            android.util.Log.w("Screwdriver", "Błąd bazy słownika", e);
            return raw + "\nSłownik niedostępny";
        }
    }

    // Formatowanie strukturalne: kolor nakładamy tylko na pole hasła,
    // a nie na fragmenty tłumaczenia zawierające dwukropki, myślniki itp.
    private static void addEntry(SpannableStringBuilder out,String word,String meaning,int gap) {
        if (out.length()>0) {
            out.append("\n");
            int spacer=out.length();
            out.append("\u00a0\n");
            out.setSpan(new EntryGap(gap),spacer,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        int start=out.length();
        out.append(word.trim().replaceAll("\\s+"," "));
        out.setSpan(new ForegroundColorSpan(0xff176e66),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.append(" – ").append(meaning.replace("\n","; "));
    }

    private static final class EntryGap implements LineHeightSpan {
        private final int height;
        EntryGap(int height){this.height=height;}
        public void chooseHeight(CharSequence text,int start,int end,int spanstartv,int v,Paint.FontMetricsInt fm){
            fm.ascent=-height;
            fm.top=-height;
            fm.descent=0;
            fm.bottom=0;
        }
    }

    private static String resolve(SQLiteDatabase ko, SQLiteDatabase old, Map<String,String> own, String word) {
        if (own.containsKey(word)) return own.get(word);
        String exact = meaning(ko,old,own,word);
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        if (!exact.isEmpty()) seen.addAll(Arrays.asList(exact.split("\n")));
        StringBuilder out = new StringBuilder(exact);
        // Całe zwroty obsługujemy dokładnie; nie odmienia się ich mechanicznie.
        if (word.contains(" ")) return out.toString();

        // UniMorph i nasze ręczne pary są pierwszym wyborem dla odmienionych form.
        LinkedHashSet<String> confirmed = forms(old,word);
        Set<String> candidates = Inflections.candidates(word);
        LinkedHashSet<String> koForms = forms(ko,word);
        int added=0;
        for(String lemma : confirmed) {
            if (!lemma.equals(word) && appendMeaning(out,seen,lemma,meaning(ko,old,own,lemma),false)) added++;
            if(added>=2) break;
        }
        // Jeśli żadna wiarygodna forma nie zadziałała, sprawdzamy indeks KOReadera.
        // Najpierw te pary, które pasują również do reguł odmiany.
        if(added==0) {
            for(String lemma:koForms) {
                if(candidates.contains(lemma) && appendMeaning(out,seen,lemma,meaning(ko,old,own,lemma),false)) added++;
                if(added>=2) break;
            }
        }
        // Bez tłumaczenia bezpośredniego lub potwierdzonego możemy podać
        // prawdopodobne powiązanie ze StarDict, ale oznaczamy je jako hipotezę.
        if(out.length()==0) {
            for(String lemma:koForms) {
                if(appendMeaning(out,seen,lemma,meaning(ko,old,own,lemma),true)) added++;
                if(added>=2) break;
            }
        }
        // Dopełniacz (man's -> man); nie mylimy go z he's, it's itp.
        if(out.length()==0 && word.endsWith("'s") && word.length()>3) {
            String base=word.substring(0,word.length()-2);
            if(!NOT_POSSESSIVE.contains(base)) appendMeaning(out,seen,base,meaning(ko,old,own,base),false);
        }
        // Awaryjne odcięcie końcówek fleksyjnych; tylko istniejące hasła.
        if (out.length()==0) {
            for (String lemma : candidates) {
                if(appendMeaning(out,seen,lemma,meaning(ko,old,own,lemma),true)) added++;
                if(added>=2) break;
            }
        }
        // Ostatnia próba: rodzina wyrazowa (np. brittleness -> brittle);
        // nie udajemy, że znaczenie pochodnego wyrazu jest identyczne.
        if(out.length()==0) {
            for(String base:Inflections.familyCandidates(word)) {
                if(appendMeaning(out,seen,base,meaning(ko,old,own,base),true)) break;
            }
        }
        return out.toString();
    }

    private static LinkedHashSet<String> forms(SQLiteDatabase db,String word) {
        LinkedHashSet<String> lemmas=new LinkedHashSet<>();
        if(db==null)return lemmas;
        try(Cursor c=db.rawQuery("SELECT lemma FROM forms WHERE word=? ORDER BY lemma",new String[]{word})){
            while(c.moveToNext()) {
                String lemma=c.getString(0);
                if(!lemma.equals(word)&&!lemma.contains(" ")) lemmas.add(lemma);
            }
        }
        return lemmas;
    }

    private static String meaning(SQLiteDatabase ko, SQLiteDatabase old, Map<String,String> own, String word) {
        if(own.containsKey(word)) return own.get(word);
        String primary=find(ko,word);
        return primary.isEmpty()?find(old,word):primary;
    }

    private static boolean appendMeaning(StringBuilder out, Set<String> seen, String lemma, String meaning, boolean tentative) {
        boolean added=false;
        for (String g : meaning.split("\n")) {
            if (g.isEmpty() || !seen.add(g)) continue;
            if (out.length() > 0) out.append("\n");
            out.append(tentative ? "możliwa forma od " : "od ").append(lemma).append(": ").append(g);
            added=true;
        }
        return added;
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
        if(db==null)return "";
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
