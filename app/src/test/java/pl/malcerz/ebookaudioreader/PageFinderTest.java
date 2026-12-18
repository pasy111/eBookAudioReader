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
    @Test public void paperPageNumberFromHeaderOrFooter(){
        assertEquals(186,PageFinder.paperPage("ROZDZIAŁ 7\nCzego chce Taco\nTekst strony 1984 roku.\n— 186 —"));
        assertEquals(42,PageFinder.paperPage("42\nTekst na stronie.\nDalszy tekst."));
        assertEquals(0,PageFinder.paperPage("Tekst bez numeru.\nW roku\n1984\nbyło inaczej.\nKoniec."));
        assertEquals(0,PageFinder.paperPage("tekst\n203 / 455"));
    }

    @Test public void detectsSpreadGutter(){
        // Two columns of lines: 100–480 and 520–900 on a 1000 px wide photo.
        int[] l=new int[20],r=new int[20];
        for(int i=0;i<10;i++){l[i]=100;r[i]=470+i;l[10+i]=530;r[10+i]=900;}
        int g=PageFinder.gutter(1000,l,r);
        assertTrue("gutter "+g,g>480&&g<530);
        // One page: lines span the middle.
        int[] l2=new int[10],r2=new int[10];
        for(int i=0;i<10;i++){l2[i]=120;r2[i]=880;}
        assertEquals(-1,PageFinder.gutter(1000,l2,r2));
    }

    @Test public void estimatesPaperPage(){
        assertEquals(-1,PageFinder.estimatePage(new int[0],new int[0],500,1800));
        // Pages 186 and 187 start 2000 characters apart.
        int[] o={100000,102000},p={186,187};
        assertEquals(186,PageFinder.estimatePage(o,p,101500,1800));
        assertEquals(190,PageFinder.estimatePage(o,p,108500,1800));
        assertEquals(181,PageFinder.estimatePage(new int[]{100000},new int[]{186},91000,1800));
    }

    @Test public void openingWordsOfPlace(){
        assertEquals("Nazajutrz, kiedy szykowaliśmy…",PageFinder.openingWords("x. Nazajutrz, kiedy szykowaliśmy się do patrolu",3,3));
    }
}
