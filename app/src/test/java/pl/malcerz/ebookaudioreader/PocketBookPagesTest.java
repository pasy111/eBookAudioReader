package pl.malcerz.ebookaudioreader;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class PocketBookPagesTest {
    private static String book(int chapters,List<Integer> breaks){
        StringBuilder b=new StringBuilder();Random r=new Random(7);
        for(int c=0;c<chapters;c++){
            if(c>0){b.append("\n\n");breaks.add(b.length());}
            for(int p=0;p<40;p++){int n=30+r.nextInt(400);for(int i=0;i<n;i++)b.append(i%6==5?' ':'x');b.append("\n\n");}
        }
        return b.toString().trim();
    }

    @Test public void chapterStartsOnNewPage(){
        String text="Krótki rozdział.\n\nDrugi rozdział.";
        PocketBookPages p=new PocketBookPages(text,List.of(18),List.of());
        int[] starts=p.starts(40,30);
        assertEquals(2,starts.length);
        assertEquals(0,starts[0]);assertEquals(18,starts[1]);
    }

    @Test public void imageTakesOwnPage(){
        PocketBookPages p=new PocketBookPages("Tekst",List.of(),List.of(0));
        assertEquals(2,p.count(40,30));
        assertEquals(0,p.starts(40,30)[0]);
    }

    @Test public void pagesAreOrderedAndStartOnWords(){
        ArrayList<Integer> breaks=new ArrayList<>();String text=book(10,breaks);
        int[] s=new PocketBookPages(text,breaks,List.of()).starts(38,25);
        for(int i=1;i<s.length;i++){
            assertTrue(s[i]>=s[i-1]);
            assertTrue(s[i]==0||Character.isWhitespace(text.charAt(s[i]-1)));
        }
    }

    @Test public void calibrationMatchesTotalAndCurrentPage(){
        ArrayList<Integer> breaks=new ArrayList<>();String text=book(12,breaks);
        PocketBookPages p=new PocketBookPages(text,breaks,List.of(0));
        int[] device=p.starts(33,29);
        int offset=device[device.length/3];
        float[] fit=p.calibrate(device.length,device.length/3+1,offset,38);
        assertNotNull(fit);
        int[] ours=p.starts(fit[0],fit[1]);
        assertEquals(device.length,ours.length);
        assertTrue(Math.abs(PocketBookPages.pageAt(ours,offset)-(device.length/3+1))<=1);
        float[] totalOnly=p.calibrate(device.length,0,0,38);
        assertEquals(device.length,p.count(totalOnly[0],totalOnly[1]));
    }
    @Test public void calibrationFromSeveralPhotos(){
        ArrayList<Integer> breaks=new ArrayList<>();String text=book(12,breaks);
        PocketBookPages p=new PocketBookPages(text,breaks,List.of(0));
        int[] device=p.starts(31,27);
        int[] pages={device.length/5+1,device.length/2+1,device.length*4/5+1};
        int[] offsets={device[pages[0]-1],device[pages[1]-1],device[pages[2]-1]};
        float[] fit=p.calibrate(device.length,pages,offsets,38);
        int[] ours=p.starts(fit[0],fit[1]);
        assertEquals(device.length,ours.length);
        for(int i=0;i<3;i++)assertTrue(Math.abs(PocketBookPages.pageAt(ours,offsets[i])-pages[i])<=1);
    }
    @Test public void anchorsPinPhotographedPages(){
        ArrayList<Integer> breaks=new ArrayList<>();String text=book(12,breaks);
        PocketBookPages p=new PocketBookPages(text,breaks,List.of(0));
        int[] device=p.starts(31,27);           // what the e-reader really shows
        int[] model=p.starts(38,26);            // our imperfect guess
        int a=device.length/3,b=device.length*2/3;
        int[] off={device[a],device[b]},pg={a+1,b+1};
        assertEquals(a+1,PocketBookPages.correctedPage(model,off,pg,device[a]));
        assertEquals(b+1,PocketBookPages.correctedPage(model,off,pg,device[b]));
        int mid=(a+b)/2;
        assertTrue(Math.abs(PocketBookPages.correctedPage(model,off,pg,device[mid])-(mid+1))<=1);
        int start=PocketBookPages.correctedStart(model,off,pg,a+1);
        assertEquals(a+1,PocketBookPages.correctedPage(model,off,pg,start));
    }
}
