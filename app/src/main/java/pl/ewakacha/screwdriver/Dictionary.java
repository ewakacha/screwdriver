package pl.ewakacha.screwdriver;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
class Dictionary {
 static String lookup(Context context,String raw){
 String word=raw.trim().replaceAll("^[^\\p{L}]+|[^\\p{L}]+$","").toLowerCase(Locale.ROOT);
 if(word.isEmpty() || Arrays.asList("a","an","the","at").contains(word))return raw;
 File file=new File(context.getFilesDir(),"dictionary-v9.db");
 try {
 if(!file.exists()){
 File temp=new File(context.getFilesDir(),"dictionary.tmp");
 try(InputStream in=context.getAssets().open("dictionary.db");OutputStream out=new FileOutputStream(temp)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
 if(!temp.renameTo(file))throw new IOException("database copy");
 }
 try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
 String own=custom(context,word);if(own!=null)return raw+"\n"+own;
 String exact=resolve(context,db,word);
 if(!exact.isEmpty())return raw+"\n"+exact;
 String[] words=word.split("\\s+");
 if(words.length==1)return raw+"\nBrak hasła";
 StringBuilder result=new StringBuilder();
 for(int i=0;i<words.length;i++){
 String part=words[i].replaceAll("^[^\\p{L}]+|[^\\p{L}]+$","");
 if(part.isEmpty() || Arrays.asList("a","an","the","at").contains(part))continue;
 String meaning=custom(context,part);if(meaning==null)meaning=resolve(context,db,part);
 if(meaning.isEmpty())continue;
 if(result.length()>0)result.append("\n");
 result.append(part).append(": ").append(meaning.isEmpty()?"—":meaning.replace("\n","; "));
 }

 return result.length()==0?raw+"\nBrak hasła":result.toString();
 }
 }catch(Exception e){return raw+"\nSłownik niedostępny";}
 }
 static String resolve(Context context,SQLiteDatabase db,String word){
 String own=custom(context,word);if(own!=null)return own;
 String exact=find(db,word,0);
 LinkedHashSet<String> seen=new LinkedHashSet<>();
 StringBuilder out=new StringBuilder(exact);
 if(!exact.isEmpty())seen.addAll(Arrays.asList(exact.split("\\n")));
 try(Cursor c=db.rawQuery("SELECT lemma FROM forms WHERE word=? ORDER BY lemma",new String[]{word})){
 while(c.moveToNext()){
 String lemma=c.getString(0);String meaning=custom(context,lemma);
 if(meaning==null)meaning=find(db,lemma,0);
 for(String g:meaning.split("\\n"))if(!g.isEmpty()&&seen.add(g)){
 if(out.length()>0)out.append("\n");
 out.append("od ").append(lemma).append(": ").append(g);
 }
 }
 }
 return out.toString();
 }
 static String custom(Context c,String word){
 File f=new File(c.getFilesDir(),"moje_slowa.txt");
 try(BufferedReader reader=new BufferedReader(new InputStreamReader(f.exists()?new FileInputStream(f):c.getAssets().open("moje_slowa.txt"),java.nio.charset.StandardCharsets.UTF_8))){
 String line;while((line=reader.readLine())!=null){if(line.trim().startsWith("#"))continue;int i=line.indexOf('=');if(i>0&&line.substring(0,i).trim().equalsIgnoreCase(word))return line.substring(i+1).trim();}
 }catch(IOException ignored){}
 return null;
 }
 static String find(SQLiteDatabase db,String word,int limit){
 LinkedHashSet<String> meanings=new LinkedHashSet<>();
 try(Cursor c=db.rawQuery("SELECT DISTINCT gloss FROM entries WHERE word=? ORDER BY CASE WHEN lemma=? THEN 0 ELSE 1 END",new String[]{word,word})){
 while(c.moveToNext()){
 String g=c.getString(0).trim();

 if(!g.isEmpty())meanings.add(g);
 }
 }
 return android.text.TextUtils.join("\n",meanings);
 }
}
