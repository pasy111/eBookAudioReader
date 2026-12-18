package pl.malcerz.ebookaudioreader;

import java.util.*;
import java.util.regex.Pattern;

/** Finds the page shown on a photo of another e-reader (text from OCR) in the book text. */
final class PageFinder {
    /** [page]/[total] read from the e-reader's footer, or 0 when the photo has none. */
    record Match(int offset,int score,int page,int total){}

    /** PocketBook footer: "203 / 455"; chapter hints like "3 str. do końca rozdziału" are noise. */
    private static final Pattern PAGE=Pattern.compile("^\\s*(\\d{1,5})\\s*[/|]\\s*(\\d{1,5})\\s*$");
    private static final Pattern FOOTER=Pattern.compile("(?i)(do\\s+ko[nń]ca\\s+rozdzia|to\\s+end\\s+of\\s+chapter|^\\s*\\d{1,5}\\s*[/|]\\s*\\d{1,5}\\s*$|^\\s*\\d{1,3}\\s*%\\s*$)");

    /** Page number and total from the footer: the last "a / b" line with 1 ≤ a ≤ b. */
    static int[] footerPage(String ocr){
        int[] found=null;
        for(String line:ocr.split("\\n")){
            java.util.regex.Matcher m=PAGE.matcher(line);
            if(!m.matches())continue;
            int a=Integer.parseInt(m.group(1)),b=Integer.parseInt(m.group(2));
            if(a>=1&&a<=b)found=new int[]{a,b};
        }
        return found;
    }

    /** OCR text without the footer lines, which are not part of the book. */
    static String withoutFooter(String ocr){
        StringBuilder out=new StringBuilder();
        for(String line:ocr.split("\\n"))if(!FOOTER.matcher(line).find())out.append(line).append('\n');
        return out.toString();
    }

    private static final Pattern HYPHENATED=Pattern.compile("(\\p{L})[-\u00ad\u2010\u00ac]\\s*\\n\\s*(\\p{L})");

    private PageFinder(){}

    /** Joins words hyphenated at line ends ("prze-\nrywa" → "przerywa"); a justified page has many. */
    static String clean(String ocr){
        return HYPHENATED.matcher(ocr.replace("\r","")).replaceAll("$1$2");
    }

    /** Offset of the first recognized word of the photo, or null when the page is not found reliably. */
    static Match find(String book,String ocr,int expectedOffset){
        if(book==null||book.isEmpty()||ocr==null)return null;
        List<String> words=new ArrayList<>();
        for(SyncMatcher.Word w:SyncMatcher.tokenize(clean(withoutFooter(ocr))))words.add(w.text());
        if(words.size()<5)return null;
        SyncMatcher matcher=new SyncMatcher(book);
        SyncMatcher.Hit hit=matcher.find(words,Math.max(0,expectedOffset));
        if(hit==null)return null;
        // Map the matched run back to the first photo word; headers before the text shift it a little.
        int first=Math.max(0,Math.min(matcher.book.size()-1,hit.bookWord()-hit.audioWord()));
        int[] page=footerPage(ocr);
        return new Match(matcher.book.get(first).offset(),hit.score(),page==null?0:page[0],page==null?0:page[1]);
    }

    /** Words to type into the e-reader's search to land exactly at [offset]. */
    record Phrase(String text,int offset){}

    /**
     * Shortest run of 2–4 words at or just after [offset] that appears only once in the whole book
     * (ignoring case), with only spaces between the words so the e-reader's search matches it.
     */
    static Phrase uniquePhrase(String book,int offset){
        List<SyncMatcher.Word> words=SyncMatcher.tokenize(book);
        if(words.size()<2)return null;
        int lo=0,hi=words.size();
        while(lo<hi){int m=(lo+hi)>>>1;if(words.get(m).offset()<offset)lo=m+1;else hi=m;}
        int first=Math.min(lo,words.size()-1),last=Math.min(words.size(),first+80);
        // Candidate phrases near the place, then one pass over the book counting only those.
        Map<String,Integer> counts=new HashMap<>();
        for(int n=2;n<=4;n++)for(int i=first;i+n<=last;i++)if(spaced(book,words,i,n))counts.put(key(words,i,n),0);
        if(counts.isEmpty())return null;
        for(int n=2;n<=4;n++)for(int i=0;i+n<=words.size();i++){String k=key(words,i,n);Integer c=counts.get(k);if(c!=null)counts.put(k,c+1);}
        for(int n=2;n<=4;n++)for(int i=first;i+n<=last;i++){
            if(!spaced(book,words,i,n))continue;
            Integer c=counts.get(key(words,i,n));
            if(c!=null&&c==1){
                SyncMatcher.Word a=words.get(i),b=words.get(i+n-1);
                return new Phrase(book.substring(a.offset(),b.offset()+b.text().length()),a.offset());
            }
        }
        return null;
    }
    private static String key(List<SyncMatcher.Word> w,int i,int n){
        StringBuilder s=new StringBuilder();for(int k=0;k<n;k++)s.append(w.get(i+k).text()).append(' ');return s.toString();
    }
    /** True when the words are separated only by single spaces (no punctuation or line break). */
    private static boolean spaced(String book,List<SyncMatcher.Word> w,int i,int n){
        for(int k=0;k+1<n;k++){
            SyncMatcher.Word a=w.get(i+k),b=w.get(i+k+1);
            int end=a.offset()+a.text().length();
            if(b.offset()-end!=1||book.charAt(end)!=' ')return false;
        }
        return true;
    }
}
