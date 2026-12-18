package pl.malcerz.ebookaudioreader;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Imported books, one folder per book under files/books/&lt;key&gt;. The key is the same text hash the
 * audiobook player and Whisper synchronization use, so a book brings back its audio folder, track,
 * position, speed and calibration when it is opened again.
 */
final class Library {
    record Entry(String key,String title,long opened,float progress){}

    static final String TEXT="book.txt",PAGES="book.pages",IMAGES="book.images",BREAKS="book.breaks",TITLE="title.txt";

    private Library(){}

    static File root(Context c){File d=new File(c.getFilesDir(),"books");d.mkdirs();return d;}
    static File dir(Context c,String key){return new File(root(c),key);}
    static boolean exists(Context c,String key){return key!=null&&!key.isEmpty()&&new File(dir(c,key),TEXT).isFile();}

    static List<Entry> list(Context c,SharedPreferences prefs){
        ArrayList<Entry> out=new ArrayList<>();
        File[] dirs=root(c).listFiles();
        if(dirs!=null)for(File d:dirs){
            if(!d.isDirectory()||!new File(d,TEXT).isFile())continue;
            String key=d.getName();
            out.add(new Entry(key,title(c,key),prefs.getLong("opened."+key,d.lastModified()),prefs.getFloat("progress."+key,0f)));
        }
        out.sort((a,b)->Long.compare(b.opened(),a.opened()));
        return out;
    }

    static String title(Context c,String key){
        try{String t=new String(Files.readAllBytes(new File(dir(c,key),TITLE).toPath()),StandardCharsets.UTF_8).trim();if(!t.isEmpty())return t;}
        catch(IOException ignored){}
        return UiLanguage.tr("Książka","Book");
    }

    /** Book title from the imported file name: "Lalka - Prus.epub" → "Lalka - Prus". */
    static String titleFromFile(String name){
        if(name==null)return "";
        String t=name.replace('_',' ').trim();
        int dot=t.lastIndexOf('.');
        if(dot>0&&t.length()-dot<=6)t=t.substring(0,dot);
        return t.trim();
    }

    /** Writes the book into its folder; an existing copy of the same book is replaced. */
    static void save(Context c,String key,String title,BookPages.Book book)throws IOException{
        File target=dir(c,key),staging=new File(root(c),key+".tmp");
        deleteTree(staging);
        if(!staging.mkdirs())throw new IOException(UiLanguage.tr("Nie można zapisać książki","Cannot save book"));
        try{
            Files.write(new File(staging,TEXT).toPath(),book.text().getBytes(StandardCharsets.UTF_8));
            BookPages.save(new File(staging,PAGES),book);
            BookImages.save(new File(staging,IMAGES),book.text(),book.images());
            BookPages.saveBreaks(new File(staging,BREAKS),book.text(),book.breaks());
            if(title==null||title.isEmpty())title=UiLanguage.tr("Książka","Book");
            Files.write(new File(staging,TITLE).toPath(),title.getBytes(StandardCharsets.UTF_8));
            deleteTree(target);
            if(!staging.renameTo(target))throw new IOException(UiLanguage.tr("Nie można zapisać książki","Cannot save book"));
        }catch(IOException|RuntimeException e){deleteTree(staging);throw e;}
    }

    /**
     * Small cover for the library list: the first illustration of the book, cached as cover.png.
     * Returns null when the book has no pictures. Slow the first time; call off the UI thread.
     */
    static android.graphics.Bitmap cover(Context c,String key){
        File d=dir(c,key),png=new File(d,"cover.png"),none=new File(d,"cover.none");
        if(png.isFile())return android.graphics.BitmapFactory.decodeFile(png.getPath());
        if(none.isFile())return null;
        try{
            String text=new String(Files.readAllBytes(new File(d,TEXT).toPath()),StandardCharsets.UTF_8);
            if(text.startsWith("\ufeff"))text=text.substring(1);
            text=text.replace("\r\n","\n").replace('\r','\n');
            List<BookImages.Image> images=BookImages.load(new File(d,IMAGES),text);
            android.graphics.Bitmap thumb=null;
            for(BookImages.Image image:images){
                android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
                android.graphics.BitmapFactory.decodeByteArray(image.bytes(),0,image.bytes().length,o);
                if(o.outWidth<80||o.outHeight<80)continue;
                int sample=1;while(o.outHeight/sample>480)sample*=2;
                o=new android.graphics.BitmapFactory.Options();o.inSampleSize=sample;
                android.graphics.Bitmap full=android.graphics.BitmapFactory.decodeByteArray(image.bytes(),0,image.bytes().length,o);
                if(full==null)continue;
                int h=240,w=Math.max(1,Math.round(full.getWidth()*h/(float)full.getHeight()));
                thumb=android.graphics.Bitmap.createScaledBitmap(full,w,h,true);
                break;
            }
            if(thumb==null){none.createNewFile();return null;}
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(png)){thumb.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}
            return thumb;
        }catch(Exception|OutOfMemoryError e){return null;}
    }

    /** True when an audiobook folder was chosen for the book. */
    static boolean hasAudiobook(Context c,String key){
        return !c.getSharedPreferences("audio",Context.MODE_PRIVATE).getString(key+".folder","").isEmpty();
    }

    static void rename(Context c,String key,String title)throws IOException{
        Files.write(new File(dir(c,key),TITLE).toPath(),title.trim().getBytes(StandardCharsets.UTF_8));
    }

    static void delete(Context c,SharedPreferences prefs,String key){
        deleteTree(dir(c,key));
        prefs.edit().remove("offset."+key).remove("visual."+key).remove("progress."+key).remove("opened."+key).apply();
    }

    /**
     * Earlier versions kept a single book directly in files/. Moves it into the library once, keeping
     * its reading position. Returns its key, or null when there was nothing to move.
     */
    static String migrateLegacy(Context c,SharedPreferences prefs,String text,List<BookImages.Image> images)throws IOException{
        File legacy=new File(c.getFilesDir(),TEXT);
        if(!legacy.isFile())return null;
        String key=key(text,images);
        File target=dir(c,key);
        if(!new File(target,TEXT).isFile()){
            target.mkdirs();
            for(String name:new String[]{TEXT,PAGES,IMAGES,BREAKS}){
                File f=new File(c.getFilesDir(),name);
                if(f.isFile()&&!f.renameTo(new File(target,name)))throw new IOException("Nie można przenieść "+name);
            }
            Files.write(new File(target,TITLE).toPath(),UiLanguage.tr("Moja książka","My book").getBytes(StandardCharsets.UTF_8));
        }
        for(String name:new String[]{TEXT,PAGES,IMAGES,BREAKS})new File(c.getFilesDir(),name).delete();
        prefs.edit().putString("current",key)
            .putInt("offset."+key,prefs.getInt("offset",0)).putInt("visual."+key,prefs.getInt("visualOffset",-1))
            .remove("offset").remove("visualOffset").apply();
        return key;
    }

    /** Same identity the audiobook state and Whisper calibration are stored under. */
    static String key(String text,List<BookImages.Image> images){
        try{
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            if(!text.isEmpty()){
                byte[] hash=digest.digest(text.getBytes(StandardCharsets.UTF_8));
                StringBuilder b=new StringBuilder();for(byte v:hash)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();
            }
            // Image-only books have no textual identity: distinguish them by their contents.
            for(BookImages.Image image:images)digest.update(image.bytes());
            return "images-"+java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest());
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }

    static void deleteTree(File f){
        if(f==null||!f.exists())return;
        File[] children=f.listFiles();
        if(children!=null)for(File child:children)deleteTree(child);
        f.delete();
    }
}
