package pl.malcerz.ebookaudioreader;

import static org.junit.Assert.*;
import org.junit.Test;

public class PageFinderTest {
    private static String book(){
        StringBuilder b=new StringBuilder();
        String letters="abcdeęfghijklłmnoóprsśtuwyzź";
        java.util.Random r=new java.util.Random(3);
        String[] w=new String[3000];
        for(int i=0;i<w.length;i++){StringBuilder x=new StringBuilder();int n=2+r.nextInt(8);for(int k=0;k<n;k++)x.append(letters.charAt(r.nextInt(letters.length())));w[i]=x.toString();}
        for(int i=0;i<20000;i++){b.append(w[r.nextInt(w.length)]);b.append(i%12==11?".\n\n":" ");}
        return b.toString();
    }

    @Test public void findsPageFromHyphenatedOcr(){
        String text=book();
        int at=text.indexOf(' ',60000)+1;
        String page=text.substring(at,at+900);
        // OCR of a justified page: header, line breaks, words split with hyphens, some noise.
        StringBuilder ocr=new StringBuilder("Tytuł książki 123\n");
        for(int i=0;i<page.length();i+=45){
            String line=page.substring(i,Math.min(page.length(),i+45));
            ocr.append(line);
            if(Character.isLetter(line.charAt(line.length()-1))&&i+45<page.length()&&Character.isLetter(page.charAt(i+45)))ocr.append("-");
            ocr.append('\n');
        }
        PageFinder.Match m=PageFinder.find(text,ocr.toString().replace("ś","s"),0);
        assertNotNull(m);
        assertTrue("offset "+m.offset()+" vs "+at,Math.abs(m.offset()-at)<40);
    }

    @Test public void unrelatedTextIsNotFound(){
        assertNull(PageFinder.find(book(),"Zupełnie inny tekst o czymś, czego w tej książce wcale nie ma, ani jednego zdania.",0));
    }

    @Test public void joinsHyphenatedLines(){
        assertEquals("przerywa tekst",PageFinder.clean("prze-\nrywa tekst"));
    }
    @Test public void readsPocketBookFooter(){
        String ocr="z nim pójść, bo ktoś chce się z nami widzieć.\n203 / 455\n3 str. do końca rozdziału\n";
        assertArrayEquals(new int[]{203,455},PageFinder.footerPage(ocr));
        assertEquals("z nim pójść, bo ktoś chce się z nami widzieć.\n",PageFinder.withoutFooter(ocr));
        assertNull(PageFinder.footerPage("tekst bez stopki"));
    }

    @Test public void uniquePhraseLocatesPlace(){
        String text="Ala ma kota. Kot ma Alę.\n\nPotem Ala ma psa, a kot, ten sam kot, ma dość.";
        int at=text.indexOf("Potem");
        PageFinder.Phrase p=PageFinder.uniquePhrase(text,at);
        assertNotNull(p);
        assertEquals("Potem Ala",p.text());
        assertEquals(at,p.offset());
        // Words split by punctuation are not one search phrase on the e-reader.
        PageFinder.Phrase q=PageFinder.uniquePhrase(text,text.indexOf("kot, ten"));
        assertEquals("ten sam",q.text());
    }
}
