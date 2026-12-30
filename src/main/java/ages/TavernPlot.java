package ages;

import java.util.ArrayList;
import java.util.List;

/** Workshop 01. Keep the plaque ID stable even if a layout's style or size changes. */
public record TavernPlot(String id, String size, String footprint, String style) {
    static final String TYPE="Tavern";
    static final List<String> STYLES=List.of("Alehouse","Merchant's House","Stone Taproom","Games Hall","Garden Tavern");
    public static final List<TavernPlot> ALL;
    static {
        var plots=new ArrayList<TavernPlot>();
        row(plots,"A","Compact","11 × 9");
        row(plots,"B","Standard","11 × 12");
        row(plots,"C","Grand","13 × 15");
        ALL=List.copyOf(plots);
    }
    private static void row(List<TavernPlot> plots,String letter,String size,String footprint){
        for(int i=0;i<STYLES.size();i++)plots.add(new TavernPlot(letter+(i+1),size,footprint,STYLES.get(i)));
    }
    static TavernPlot find(String id){
        for(var plot:ALL)if(plot.id.equals(id))return plot;
        return null;
    }
    String label(){return id+" · "+size+" "+style;}
    String key(){return TYPE+"."+id;}
    boolean reviewed(PlaytestLog log){return log.get("result."+key()).equals(PlaytestLog.Result.Pass.name());}
    void toggle(PlaytestLog log){
        log.put("result."+key(),(reviewed(log)?PlaytestLog.Result.Untested:PlaytestLog.Result.Pass).name());
    }
    static String progress(PlaytestLog log){
        return ALL.stream().filter(p->p.reviewed(log)).count()+" / "+ALL.size();
    }
    static void appendReport(PlaytestLog log,StringBuilder text){
        text.append("Tavern Workshop 01 · ").append(progress(log)).append(" reviewed\n");
        for(var plot:ALL){
            text.append(plot.reviewed(log)?"[x] ":"[ ] ").append(plot.label()).append("\n");
            String note=log.get("note."+plot.key());
            if(!note.isBlank())text.append(note).append("\n");
        }
    }
}
