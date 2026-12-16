package com.olgun.akillikarikatur;
import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;

/** Local Turkish instruction parser and reusable timeline rules. */
public final class MotionPlan {
    public static final int SINGLE=0,SEQUENTIAL=1,TOGETHER=2;
    public static final String[] MOTIONS={"Otomatik","Sağa","Zıpla","Sallan","Uç / süzül","Yakınlaş","Dön","Titreş","Sola","Yukarı","Aşağı","Uzaklaş","Göz kırp / yanıp sön","Yürü / koş","Dans","Dur"};
    public static final String[] WEATHER={"Yok","Yağmur","Kar","Işıltı","Sis","Rüzgâr"};
    public static final int[] NONE={};
    public final int[] moves,weather;public final int mode;public final float speed;public final boolean recognized,explicitMode;
    private final Map<Integer,int[]> targets;
    MotionPlan(int[] m,int[] w,int type,float speed,boolean recognized,boolean explicit,Map<Integer,int[]> t){moves=m;weather=w;mode=type;this.speed=speed;this.recognized=recognized;explicitMode=explicit;targets=t;}
    public int[] forRegion(int index){int[] a=targets.get(index+1);return a!=null?a:moves;}
    public boolean hasTarget(int index){return targets.containsKey(index+1);}
    public boolean hasTargets(){return !targets.isEmpty();}
    public String summary(){StringBuilder out=new StringBuilder(describe(moves,MOTIONS));if(!targets.isEmpty()){ArrayList<Integer> keys=new ArrayList<>(targets.keySet());Collections.sort(keys);for(int n:keys){out.append(" | Alan ").append(n).append(": ").append(describe(targets.get(n),MOTIONS));}}return out.toString();}
    public static int[] array(Collection<Integer> c){int[] a=new int[c.size()];int i=0;for(int n:c)a[i++]=n;return a;}
    public static int[] effective(int[] a,int mode){if(a==null||a.length==0)return NONE;if(mode==SINGLE)return new int[]{a[a.length-1]};return a.clone();}
    public static String describe(int[] a,String[] names){if(a==null||a.length==0)return "Yok";StringBuilder b=new StringBuilder();for(int n:a){if(n<0||n>=names.length)continue;if(b.length()>0)b.append(" → ");b.append(names[n]);}return b.length()==0?"Yok":b.toString();}
    static String normalized(String input){String s=(input==null?"":input).toLowerCase(new Locale("tr","TR")).replace('ı','i');return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","");}
    private static final String[] MATCH={
        "", "\\bsag(?:a|dan|daki)?\\b|\\bilerle\\w*|\\bileri\\b|\\bsur\\w*|\\bak(?:sin|iyor|acak|mak)\\b",
        "\\bzipla\\w*|\\bsek\\w*|\\bsicra\\w*|\\batla\\w*",
        "\\bsalla\\w*|\\bsalina\\w*|\\begil\\w*|\\bru[sz]gar\\w*",
        "\\buc(?:sun|uyor|mak|ur|acak)?\\b|\\bsuzul\\w*|\\bkanat\\w*",
        "\\byakinlas\\w*|\\byaklas\\w*|\\bbuyu\\w*|\\bzoom\\s*in\\b",
        "\\bdon\\w*|\\bcevir\\w*|\\bteker\\w*",
        "\\btitre\\w*|\\bsars\\w*",
        "\\bsol(?:a|dan|daki)?\\b|\\bgeri\\b",
        "\\byukari\\b|\\byuksel\\w*|\\bkalk\\w*",
        "\\basagi\\b|\\bin(?:sin|iyor|mek)\\b|\\bdus\\w*",
        "\\buzaklas\\w*|\\bkucul\\w*|\\bzoom\\s*out\\b",
        "\\bgoz\\s+kirp\\w*|\\byanip\\s+son\\w*|\\bblink\\b",
        "\\byuru\\w*|\\bkos\\w*|\\badim\\w*",
        "\\bdans\\w*|\\boyna\\w*",
        "\\bdur(?:sun|dur|mak)?\\b|\\bsabit\\b|\\bhareketsiz\\b"
    };
    private static final String[] ENV={"","\\byagmur\\b|\\byagmur\\w*","\\bkar\\s+yag\\w*|\\bkar\\s+tanesi\\b","\\bisil\\w*|\\bparil\\w*|\\byildiz\\w*","\\bsis\\w*|\\bpus\\w*","\\bruzgar\\w*|\\besinti\\b"};
    private static int[] find(String s,String[] rules){ArrayList<int[]> hits=new ArrayList<>();for(int n=1;n<rules.length;n++){Matcher m=Pattern.compile(rules[n]).matcher(s);while(m.find()){String match=m.group();if(match.endsWith("masin")||match.endsWith("mesin")||match.endsWith("miyor")||match.endsWith("muyor"))continue;hits.add(new int[]{m.start(),n});break;}}hits.sort((a,b)->Integer.compare(a[0],b[0]));ArrayList<Integer> nums=new ArrayList<>();for(int[] h:hits)nums.add(h[1]);return array(nums);}
    public static MotionPlan parse(String raw,int defaultMode){
        String s=normalized(raw);int mode=defaultMode;boolean explicit=false;
        if(s.matches("(?s).*(sirayla|sirali|sonra|ardindan|once).*")){mode=SEQUENTIAL;explicit=true;}
        if(s.matches("(?s).*(ayni anda|birlikte|es zamanli|toplu).*")){mode=TOGETHER;explicit=true;}
        int[] all=find(s,MATCH),env=find(s,ENV);
        if(!explicit&&(all.length>1||env.length>1)&&defaultMode==SINGLE)mode=TOGETHER;
        float speed=s.contains("hizli")||s.contains("suratli")?1.7f:s.contains("yavas")||s.contains("agir agir")?.55f:1f;
        Map<Integer,int[]> target=new HashMap<>();ArrayList<Integer> global=new ArrayList<>();
        for(String part:s.split("[,;\n]")){Matcher m=Pattern.compile("(?:\\b(?:alan|bolge|nesne)\\s*(\\d+)|\\b(\\d+)\\s*\\.?\\s*(?:alan|bolge|nesne))").matcher(part);int[] moves=find(part,MATCH);
            if(m.find()){try{int n=Integer.parseInt(m.group(1)!=null?m.group(1):m.group(2));if(moves.length>0&&n>0&&n<=12)target.put(n,moves);}catch(NumberFormatException ignored){}}
            else for(int n:moves)if(!global.contains(n))global.add(n);
        }
        int[] moves=target.isEmpty()?all:array(global);
        return new MotionPlan(moves,env,mode,speed,all.length>0||env.length>0,explicit,target);
    }
    /** Seconds local to the active sequence segment. Negative means not active. */
    public static float localTime(int index,int count,int mode,float t,float duration){
        if(count<=0||duration<=0)return -1;
        float time=Math.max(0,Math.min(duration-.0001f,t));
        if(mode==SINGLE)return index==count-1?time:-1;
        if(mode==TOGETHER)return time;
        float slot=duration/count;int active=Math.min(count-1,(int)(time/slot));return index==active?time-active*slot:-1;
    }
}
