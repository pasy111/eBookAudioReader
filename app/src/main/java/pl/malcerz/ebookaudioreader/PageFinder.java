package pl.malcerz.ebookaudioreader;

import java.util.*;
import java.util.regex.Pattern;

/** Finds the page shown on a photo of another e-reader (text from OCR) in the book text. */
final class PageFinder {
    record Match(int offset,int score){}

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
        for(SyncMatcher.Word w:SyncMatcher.tokenize(clean(ocr)))words.add(w.text());
        if(words.size()<5)return null;
        SyncMatcher matcher=new SyncMatcher(book);
        SyncMatcher.Hit hit=matcher.find(words,Math.max(0,expectedOffset));
        if(hit==null)return null;
        // Map the matched run back to the first photo word; headers before the text shift it a little.
        int first=Math.max(0,Math.min(matcher.book.size()-1,hit.bookWord()-hit.audioWord()));
        return new Match(matcher.book.get(first).offset(),hit.score());
    }
}
