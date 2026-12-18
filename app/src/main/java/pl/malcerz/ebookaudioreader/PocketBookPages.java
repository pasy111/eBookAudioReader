package pl.malcerz.ebookaudioreader;

import java.util.*;

/**
 * Page numbers the way a PocketBook reader counts them for a reflowable book: every chapter
 * (EPUB spine item, MOBI page break) starts on a new page, an illustration takes a page of its own,
 * and text fills pages line by line, each paragraph starting on a new line.
 *
 * <p>The device's layout (font, size, margins, screen) is reduced to two numbers: characters per line
 * and lines per page. Both are calibrated from what the PocketBook shows — the total page count of a
 * book and, optionally, the page number at the current place — so later books get matching numbers
 * without calibrating again, as long as the PocketBook settings stay the same.
 */
final class PocketBookPages {
    static final float DEFAULT_CHARS_PER_LINE=38f, DEFAULT_LINES_PER_PAGE=26f;
    static final float MIN_CHARS=15f, MAX_CHARS=100f;

    private record Para(int start,int length) {}
    /** Starts on a new page: either a run of paragraphs or one illustration page. */
    private record Section(int start,int[] paraStart,int[] paraLength,boolean image) {}

    private final String text;
    private final List<Section> sections=new ArrayList<>();

    PocketBookPages(String text,List<Integer> breaks,List<Integer> imageOffsets){
        this.text=text;
        int length=text.length();
        TreeSet<Integer> cuts=new TreeSet<>();cuts.add(0);
        for(Integer b:breaks)if(b!=null&&b>0&&b<length)cuts.add(b);
        TreeMap<Integer,Integer> images=new TreeMap<>();
        for(Integer o:imageOffsets)if(o!=null){int at=Math.max(0,Math.min(length,o));images.merge(at,1,Integer::sum);if(at<length)cuts.add(at);}
        Integer[] points=cuts.toArray(new Integer[0]);
        for(int i=0;i<points.length;i++){
            int from=points[i],to=i+1<points.length?points[i+1]:length;
            int count=images.getOrDefault(from,0);
            for(int k=0;k<count;k++)sections.add(new Section(from,new int[0],new int[0],true));
            addText(from,to);
        }
        // Images placed after the last character.
        int tail=images.getOrDefault(length,0);
        if(length>0)for(int k=0;k<tail;k++)sections.add(new Section(length,new int[0],new int[0],true));
    }

    private void addText(int from,int to){
        ArrayList<Para> paras=new ArrayList<>();
        int i=from;
        while(i<to){
            int end=text.indexOf('\n',i);if(end<0||end>to)end=to;
            int s=i,e=end;
            while(s<e&&Character.isWhitespace(text.charAt(s)))s++;
            while(e>s&&Character.isWhitespace(text.charAt(e-1)))e--;
            if(e>s)paras.add(new Para(s,e-s));
            i=end+1;
        }
        if(paras.isEmpty())return;
        int[] st=new int[paras.size()],len=new int[paras.size()];
        for(int k=0;k<st.length;k++){st[k]=paras.get(k).start();len[k]=paras.get(k).length();}
        sections.add(new Section(from,st,len,false));
    }

    private static int lines(int length,float charsPerLine){return Math.max(1,(int)Math.ceil(length/(double)charsPerLine-1e-9));}

    private static long totalLines(Section s,float cpl){long n=0;for(int len:s.paraLength())n+=lines(len,cpl);return n;}

    private static int pagesOf(long lines,float lpp){return Math.max(1,(int)Math.ceil(lines/(double)lpp-1e-9));}

    /** Number of pages for the given layout. */
    int count(float charsPerLine,float linesPerPage){
        long pages=0;
        for(Section s:sections)pages+=s.image()?1:pagesOf(totalLines(s,charsPerLine),linesPerPage);
        return (int)Math.min(Integer.MAX_VALUE,pages);
    }

    /** Text offset where each page starts; page n (1-based) starts at result[n-1]. */
    int[] starts(float charsPerLine,float linesPerPage){
        int n=count(charsPerLine,linesPerPage);
        int[] out=new int[Math.max(1,n)];int p=0;
        for(Section s:sections){
            if(s.image()){out[p++]=s.start();continue;}
            long total=totalLines(s,charsPerLine);
            int pages=pagesOf(total,linesPerPage);
            out[p++]=s.start();
            int para=0;long firstLine=0;
            for(int j=1;j<pages;j++){
                long line=(long)Math.floor(j*(double)linesPerPage);
                while(para+1<s.paraStart().length&&firstLine+lines(s.paraLength()[para],charsPerLine)<=line){
                    firstLine+=lines(s.paraLength()[para],charsPerLine);para++;
                }
                int start=s.paraStart()[para],len=s.paraLength()[para];
                int within=(int)Math.min(len,(line-firstLine)*(long)Math.ceil(charsPerLine));
                out[p++]=wordStart(start,start+within);
            }
        }
        return p==out.length?out:Arrays.copyOf(out,Math.max(1,p));
    }

    /** Moves back to the beginning of the word containing [at] (a line never starts mid-word). */
    private int wordStart(int paraStart,int at){
        int i=Math.min(at,text.length());
        while(i>paraStart&&!Character.isWhitespace(text.charAt(i-1)))i--;
        return i==paraStart?Math.min(at,text.length()):i;
    }

    /** 1-based page holding [offset]. */
    static int pageAt(int[] starts,int offset){
        int lo=0,hi=starts.length;
        while(lo<hi){int mid=(lo+hi)>>>1;if(starts[mid]<=offset)lo=mid+1;else hi=mid;}
        return Math.max(1,lo);
    }

    /** Lines per page that gives exactly [pages] pages at [charsPerLine], or -1 when impossible. */
    float solveLinesPerPage(float charsPerLine,int pages){
        float lo=1f,hi=10000f;
        if(count(charsPerLine,hi)>pages||count(charsPerLine,lo)<pages)return -1;
        // Smallest lines per page that still fits into [pages] …
        float a=lo,b=hi;
        for(int i=0;i<50;i++){float m=(a+b)/2;if(count(charsPerLine,m)<=pages)b=m;else a=m;}
        float fit=b;
        // … and the smallest that would need one page less: use the middle of that range.
        a=fit;b=hi;
        if(count(charsPerLine,hi)>=pages)return Math.min(fit*1.05f,hi);
        for(int i=0;i<50;i++){float m=(a+b)/2;if(count(charsPerLine,m)<=pages-1)b=m;else a=m;}
        return (fit+b)/2;
    }

    /**
     * Fits the layout to a PocketBook: [totalPages] is required; when [currentPage] is above 0 the
     * characters per line are searched too, so that [offset] lands on that page. Returns
     * {charsPerLine, linesPerPage} or null when the numbers cannot be matched.
     */
    /**
     * Fits the layout to several places seen on the PocketBook (e.g. from photos): [offsets][i] is shown
     * as page [pages][i] of [totalPages]. Characters per line are searched so the sum of page errors is
     * smallest; lines per page then give exactly [totalPages].
     */
    float[] calibrate(int totalPages,int[] pages,int[] offsets,float charsPerLine){
        if(totalPages<1)return null;
        if(pages.length==0)return calibrate(totalPages,0,0,charsPerLine);
        float[] best=null;long bestError=Long.MAX_VALUE;float bestDistance=Float.MAX_VALUE;
        for(float cpl=MIN_CHARS;cpl<=MAX_CHARS;cpl+=.5f){
            float lpp=solveLinesPerPage(cpl,totalPages);
            if(lpp<0)continue;
            int[] starts=starts(cpl,lpp);long error=0;
            for(int i=0;i<pages.length;i++)error+=Math.abs(pageAt(starts,offsets[i])-pages[i]);
            float distance=Math.abs(cpl-charsPerLine);
            if(error<bestError||error==bestError&&distance<bestDistance){best=new float[]{cpl,lpp};bestError=error;bestDistance=distance;}
        }
        return best;
    }

    float[] calibrate(int totalPages,int currentPage,int offset,float charsPerLine){
        if(totalPages<1)return null;
        if(currentPage<1){
            float lpp=solveLinesPerPage(charsPerLine,totalPages);
            return lpp<0?null:new float[]{charsPerLine,lpp};
        }
        float[] best=null;int bestError=Integer.MAX_VALUE;float bestDistance=Float.MAX_VALUE;
        for(float cpl=MIN_CHARS;cpl<=MAX_CHARS;cpl+=.5f){
            float lpp=solveLinesPerPage(cpl,totalPages);
            if(lpp<0)continue;
            int error=Math.abs(pageAt(starts(cpl,lpp),offset)-currentPage);
            float distance=Math.abs(cpl-charsPerLine);
            if(error<bestError||error==bestError&&distance<bestDistance){best=new float[]{cpl,lpp};bestError=error;bestDistance=distance;}
        }
        return best;
    }

    /**
     * Page number corrected by places seen on the device ([anchorOffsets][i] is on page [anchorPages][i]):
     * the model's error at each photographed place is applied there exactly and spread linearly between
     * neighbouring places, so the layout model only has to be right locally.
     */
    static int correctedPage(int[] starts,int[] anchorOffsets,int[] anchorPages,int offset){
        int model=pageAt(starts,offset);
        int n=anchorOffsets.length;
        if(n==0)return model;
        Integer[] order=new Integer[n];for(int i=0;i<n;i++)order[i]=i;
        Arrays.sort(order,(a,b)->Integer.compare(anchorOffsets[a],anchorOffsets[b]));
        double[] at=new double[n],delta=new double[n];
        for(int k=0;k<n;k++){int i=order[k];at[k]=anchorOffsets[i];delta[k]=anchorPages[i]-pageAt(starts,anchorOffsets[i]);}
        double d;
        if(offset<=at[0])d=delta[0];
        else if(offset>=at[n-1])d=delta[n-1];
        else{
            int k=0;while(k+1<n&&at[k+1]<offset)k++;
            double span=at[k+1]-at[k];
            d=span<=0?delta[k]:delta[k]+(delta[k+1]-delta[k])*(offset-at[k])/span;
        }
        return Math.max(1,model+(int)Math.round(d));
    }

    /** First text offset shown as page [page] after correction, or -1. */
    static int correctedStart(int[] starts,int[] anchorOffsets,int[] anchorPages,int page){
        for(int s:starts)if(correctedPage(starts,anchorOffsets,anchorPages,s)>=page)return s;
        return -1;
    }
}
