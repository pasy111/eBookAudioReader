package pl.malcerz.ebookaudioreader;

import java.util.*;
import java.util.regex.Pattern;

/** Finds the page shown on a photo of another e-reader (text from OCR) in the book text. */
final class PageFinder {
    /** [page]/[total] read from the e-reader's footer, or 0 when the photo has none. */
    record Match(int offset,int score,int page,int total){}

    /** PocketBook footer: "203 / 455"; chapter hints like "3 str. do końca rozdziału" are noise. */
    private static final Pattern PAGE=Pattern.compile("^\\s*(\\d{1,5})\\s*[/|]\\s*(\\d{1,5})\\s*$");
    private static final Pattern FOOTER=Pattern.compile("(?i)(do\\s+ko[nń]ca\\s+rozdzia|to\\s+end\\s+of\\s+chapter|^\\s*\\d{1,5}\\s*[/|]\\s*\\d{1,5}\\s*$|^\\s*\\d{1,3}\\s*%\\s*$|^\\W{0,3}\\d{1,4}\\W{0,3}$)");
    /** A printed page number on its own line: "186", "— 186 —", "[186]". */
    private static final Pattern PAPER_PAGE=Pattern.compile("^\\W{0,3}(\\d{1,4})\\W{0,3}$");

    /** Page number printed in the header or footer of a paper book page, or 0. */
    static int paperPage(String ocr){
        String[] lines=ocr.split("\\n");
        // Header or footer: look at the first and last two lines only, not at numbers inside the text.
        for(int pass=0;pass<2;pass++)for(int k=0;k<Math.min(2,lines.length);k++){
            String line=lines[pass==0?lines.length-1-k:k].trim();
            if(PAGE.matcher(line).matches())continue;
            java.util.regex.Matcher m=PAPER_PAGE.matcher(line);
            if(m.matches()){int n=Integer.parseInt(m.group(1));if(n>0)return n;}
        }
        return 0;
    }

    /**
     * Gap between the two pages of a photographed spread: x of an empty vertical strip in the middle
     * 30–70 % of the photo that text lines on both sides do not cross, or -1 for a single page.
     */
    static int gutter(int width,int[] lefts,int[] rights){
        if(width<=0||lefts.length<6)return -1;
        int bins=100;int[] cover=new int[bins];
        for(int i=0;i<lefts.length;i++){
            int a=Math.max(0,lefts[i]*bins/width),b=Math.min(bins-1,rights[i]*bins/width);
            for(int x=a;x<=b;x++)cover[x]++;
        }
        int best=-1;
        for(int x=30;x<=70;x++)if(best<0||cover[x]<cover[best])best=x;
        int gap=best*width/bins+width/(2*bins);
        int left=0,right=0;
        for(int i=0;i<lefts.length;i++){if(rights[i]<=gap)left++;else if(lefts[i]>=gap)right++;}
        // A real spread: (almost) no line crosses the gap and both pages carry several lines.
        if(cover[best]>Math.max(1,lefts.length/20)||left<3||right<3)return -1;
        return gap;
    }

    /**
     * Paper page at [offset] from places seen on photos ([offsets][i] starts page [pages][i]): from the
     * two nearest points when there are two, else with [charsPerPage]. -1 without any point.
     */
    static int estimatePage(int[] offsets,int[] pages,int offset,int charsPerPage){
        if(offsets.length==0)return -1;
        Integer[] order=new Integer[offsets.length];for(int i=0;i<order.length;i++)order[i]=i;
        Arrays.sort(order,(a,b)->Integer.compare(Math.abs(offsets[a]-offset),Math.abs(offsets[b]-offset)));
        int a=order[0];double perPage=charsPerPage;
        for(int k=1;k<order.length;k++){
            int b=order[k];
            if(pages[b]!=pages[a]&&offsets[b]!=offsets[a]){
                double rate=(offsets[b]-offsets[a])/(double)(pages[b]-pages[a]);
                if(rate>100)perPage=rate;
                break;
            }
        }
        return Math.max(1,pages[a]+(int)Math.floor((offset-offsets[a])/perPage));
    }

    /** First words at [offset], to spot the paragraph on a printed page. */
    static String openingWords(String book,int offset,int count){
        List<SyncMatcher.Word> words=SyncMatcher.tokenize(book.substring(Math.max(0,Math.min(offset,book.length()))));
        if(words.isEmpty())return "";
        int end=words.get(Math.min(count,words.size())-1).offset()+words.get(Math.min(count,words.size())-1).text().length();
        int start=words.get(0).offset();
        String base=book.substring(Math.max(0,Math.min(offset,book.length())));
        return base.substring(start,end).replace('\n',' ')+(words.size()>count?"…":"");
    }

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
