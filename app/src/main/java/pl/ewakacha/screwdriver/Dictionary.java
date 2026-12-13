package pl.ewakacha.screwdriver;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
class Dictionary {
 static String lookup(Context context,String raw){
 String word=raw.trim().replaceAll("^[^\\p{L}]+|[^\\p{L}]+$","").toLowerCase(Locale.ROOT);
 if(word.isEmpty())return raw;
 File file=new File(context.getFilesDir(),"dictionary-v5.db");
 try {
 if(!file.exists()){
 File temp=new File(context.getFilesDir(),"dictionary.tmp");
 try(InputStream in=context.getAssets().open("dictionary.db");OutputStream out=new FileOutputStream(temp)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
 if(!temp.renameTo(file))throw new IOException("database copy");
 }
 StringBuilder result=new StringBuilder(raw);
 try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
 Cursor c=db.rawQuery("SELECT DISTINCT lemma,pos,gloss FROM entries WHERE word=? ORDER BY CASE WHEN lemma=? THEN 0 ELSE 1 END LIMIT 12",new String[]{word,raw.trim()})){
 while(c.moveToNext()){String pos=c.getString(1);switch(pos){case "noun":pos="rzecz.";break;case "verb":pos="czas.";break;case "adj":pos="przym.";break;case "adv":pos="przysł.";break;}
 result.append("\n").append(pos).append(": ").append(c.getString(2));}
 }
 return result.toString().equals(raw)?raw+"\nBrak hasła w słowniku":result.toString();
 }catch(Exception e){return raw+"\nSłownik niedostępny";}
 }
}
