package ages;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;

final class PlaytestLog {
    record Check(String name,String steps,List<String> stops,String route,String evaluation,String activity){}
    private record Verification(String version,Map<String,Result> routes){}
    private final Map<String,Result> verification;
    private static Map<String,Result> loadVerification(){
        try(var in=PlaytestLog.class.getResourceAsStream("/ages-verification.json")){
            if(in==null)return Map.of();
            var results=new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),Verification.class);
            return version.equals(results.version)?Map.copyOf(results.routes):Map.of();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    record Chapter(String title,String tip,List<Check> tests){}
    enum Result { Untested, Pass, Fail, Skip }
    static final boolean towns=PlaytestLog.class.getResource("/ages-town-playtest.json")!=null;
    final List<Chapter> chapters;
    final List<Check> checks;
    final int session;
    static final String version=FabricLoader.getInstance().getModContainer("crafttheages").orElseThrow()
        .getMetadata().getVersion().getFriendlyString();

    private static final int BUILDINGS=6;
    // One building review spans multiple workshop saves and generated towns.
    static PlaytestLog buildings(Path root){return new PlaytestLog(root,"buildings",BUILDINGS);}

    private static List<Chapter> readChapters(int session){
        String resource=switch(session){
            case BUILDINGS -> "/ages-building-checklist.json";
            case 5 -> "/ages-design-playtest.json";
            case 4 -> "/ages-terrain-playtest.json";
            case 3 -> "/ages-town-playtest.json";
            default -> "/ages-playtest.json";
        };
        try(var in=PlaytestLog.class.getResourceAsStream(resource);
            var reader=new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)){
            return List.of(new Gson().fromJson(reader,Chapter[].class));
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    private final Properties values=new Properties();
    private final Path file;
    private boolean dirty,readOnly;
    String message="";
    boolean error;
    PlaytestLog(Path root,String world,int session){
        this.session=session;
        verification=session==3?loadVerification():Map.of();
        chapters=readChapters(session);
        checks=chapters.stream().flatMap(c->c.tests.stream()).toList();
        // Keep world paths and server addresses out of filenames and reports.
        var id=UUID.nameUUIDFromBytes(world.getBytes(StandardCharsets.UTF_8));
        file=root.resolve("crafttheages-playtests").resolve(session==BUILDINGS
            ?"building-checklist.properties":"session"+session+"-"+id+".properties");
        if(Files.exists(file)){
            try(var in=Files.newBufferedReader(file)){values.load(in);}
            catch(IOException|IllegalArgumentException e){
                readOnly=true;
                failure("Cannot load progress. Export before closing.");
            }
        }else if(session==4&&world.startsWith("local/")){
            inheritTerrain();
        }else if(session==3&&world.startsWith("local/")){
            inheritFilter();
        }
    }
    // Terrain tours and first-day checks often take place in different saves.
    // Carry only the most recent explicit mark per check, never notes or identities.
    private void inheritTerrain(){
        if(!Files.isDirectory(file.getParent()))return;
        var dates=new HashMap<String,java.nio.file.attribute.FileTime>();
        try(var files=Files.newDirectoryStream(file.getParent(),"session4-*.properties")){
            for(var path:files){
                if(!Files.isRegularFile(path)||Files.isSymbolicLink(path))continue;
                var prior=new Properties();
                try(var in=Files.newBufferedReader(path)){prior.load(in);}
                var time=Files.getLastModifiedTime(path);
                for(var check:checks){
                    var name=check.name;
                    var value=prior.getProperty("result."+name);
                    if(value==null||dates.containsKey(name)&&dates.get(name).compareTo(time)>=0)continue;
                    dates.put(name,time);
                    put("prior."+name,value);
                }
            }
        }catch(IOException|IllegalArgumentException|DirectoryIteratorException e){
            message="Some earlier terrain marks unavailable.";
        }
    }
    // Only the latest town checklist contributes to a new local world's filter.
    // Keep actual results, notes and the exported pass count specific to this world.
    private void inheritFilter(){
        if(!Files.isDirectory(file.getParent()))return;
        try(var files=Files.newDirectoryStream(file.getParent(),"session3-*.properties")){
            Path latest=null;
            for(var path:files){
                if(!Files.isRegularFile(path)||Files.isSymbolicLink(path))continue;
                if(latest==null||Files.getLastModifiedTime(path).compareTo(Files.getLastModifiedTime(latest))>0)
                    latest=path;
            }
            if(latest==null)return;
            var prior=new Properties();
            try(var in=Files.newBufferedReader(latest)){prior.load(in);}
            for(var check:checks){
                String name=check.name;
                if("Pass".equals(prior.getProperty("result."+name,prior.getProperty("prior."+name))))
                    put("prior."+name,"Pass");
            }
        }catch(IOException|IllegalArgumentException|DirectoryIteratorException e){
            message="Prior checklist unavailable. Showing all tests.";
        }
    }
    private void failure(String text){message=text;error=true;}
    String get(String key){return values.getProperty(key,"");}
    void put(String key,String value){
        if(!get(key).equals(value)){
            values.setProperty(key,value);
            dirty=true;
            if(!error) message="";
        }
    }
    String key(int i){return checks.get(i).name;}
    boolean isTavern(int i){return session==BUILDINGS&&TavernPlot.TYPE.equals(key(i));}
    static final String ACTIVITIES="Immersive Workplace Activities";
    // One activity review per building type, independent of its layout and workshop plots.
    boolean activityReviewed(int i){return get("activity."+key(i)).equals(Result.Pass.name());}
    void toggleActivity(int i){
        put("activity."+key(i),(activityReviewed(i)?Result.Untested:Result.Pass).name());
    }
    Result result(int i){
        // Older checklists had a single Tavern mark. Only explicit plot checks count now.
        if(isTavern(i))return TavernPlot.ALL.stream().allMatch(plot->plot.reviewed(this))?Result.Pass:Result.Untested;
        try{return Result.valueOf(get("result."+key(i)));}
        catch(IllegalArgumentException e){return Result.Untested;}
    }
    boolean prior(int i){return get("result."+key(i)).isEmpty()&&get("prior."+key(i)).equals("Pass");}
    boolean passed(int i){return result(i)==Result.Pass||prior(i);}
    Result automated(int i){
        String route=checks.get(i).route;
        return route==null?Result.Untested:verification.getOrDefault(route,Result.Untested);
    }
    int automaticCount(Result status){
        int n=0;
        for(int i=0;i<checks.size();i++)if(checks.get(i).route!=null&&automated(i)==status)n++;
        return n;
    }
    boolean failed(int i){return result(i)==Result.Fail||automated(i)==Result.Fail
        ||result(i)==Result.Untested&&get("prior."+key(i)).equals("Fail");}
    boolean visible(int i){
        if(showPassed()||failed(i)||result(i)==Result.Skip)return true;
        if(automated(i)==Result.Pass)return false;
        return !passed(i);
    }
    boolean needsReview(int i){return visible(i)&&!failed(i)&&result(i)==Result.Untested&&automated(i)!=Result.Pass;}
    String status(int i){
        if(result(i)==Result.Fail||result(i)==Result.Skip)return result(i).name();
        if(checks.get(i).route!=null&&automated(i)!=Result.Untested)return "Auto "+automated(i).name();
        if(failed(i))return "Retest";
        return prior(i)?"Prior pass":result(i).name();
    }
    boolean showPassed(){return get("showPassed").equals("yes");}
    int priorCount(){
        int n=0;
        for(int i=0;i<checks.size();i++)if(prior(i))n++;
        return n;
    }
    void mark(int i,Result result){
        put("result."+key(i),result.name());
        values.remove("prior."+key(i));
    }
    int last(){
        String name=get("lastName");
        for(int i=0;i<checks.size();i++)if(key(i).equals(name))return i;
        try{return Math.clamp(Integer.parseInt(get("last")),0,checks.size()-1);}
        catch(NumberFormatException e){return 0;}
    }
    int count(Result value){
        int n=0;
        for(int i=0;i<checks.size();i++)if(result(i)==value)n++;
        return n;
    }
    String summary(){
        if(session==BUILDINGS)return count(Result.Pass)+" of "+checks.size()+" reviewed";
        return (session==3?"Your marks · ":"")+count(Result.Pass)+" passed   "+count(Result.Fail)+" failed   "+count(Result.Skip)+" skipped   "+count(Result.Untested)+(session==3?" unmarked":" left");
    }
    void save(){
        if(!dirty||readOnly)return;
        try{
            Files.createDirectories(file.getParent());
            Path temp=Files.createTempFile(file.getParent(),"progress-",".tmp");
            try{
                try(var out=Files.newBufferedWriter(temp)){values.store(out,"Craft the Ages - Session "+session);}
                try{Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
                catch(AtomicMoveNotSupportedException e){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
                dirty=false;
                if(error){error=false;message="Progress saved";}
            }finally{Files.deleteIfExists(temp);}
        }catch(IOException e){failure("Save failed. Export before closing.");}
    }
    void export(){
        save();
        String title=session==BUILDINGS?"Building checklist":"Session "+session;
        var text=new StringBuilder("Craft the Ages · "+title+" · ").append(version).append("\n\n")
            .append(get("world")).append("\n\n").append(summary()).append("\n");
        if(session==3)text.append("Automated results for this release · ").append(automaticCount(Result.Pass))
            .append(" passed, ").append(automaticCount(Result.Fail)).append(" failed, ")
            .append(automaticCount(Result.Untested)).append(" pending\n");
        if(priorCount()>0)text.append(priorCount()).append(" untested here passed in a previous world.\n");
        int i=0;
        for(var chapter:chapters){
            text.append("\n").append(chapter.title).append("\n");
            for(var test:chapter.tests){
                String mark=session==BUILDINGS?(passed(i)?"x":" "):result(i).name();
                text.append("\n[").append(mark).append("] ").append(i+1).append(". ")
                    .append(test.name).append("\n").append(test.steps).append("\n");
                if(test.route!=null)text.append("Automated [").append(automated(i)).append("] · ").append(test.route).append("\n");
                if(test.evaluation!=null)text.append("Player evaluation · ").append(test.evaluation).append("\n");
                if(prior(i))text.append("Passed in a previous world.\n");
                var note=get("note."+key(i));
                if(!note.isBlank())text.append(note).append("\n");
                if(session==BUILDINGS&&test.activity!=null){
                    text.append(activityReviewed(i)?"[x] ":"[ ] ").append(ACTIVITIES).append(" · ")
                        .append(test.name).append("\n").append(test.activity).append("\n");
                    var activityNote=get("activityNote."+key(i));
                    if(!activityNote.isBlank())text.append(activityNote).append("\n");
                }
                if(isTavern(i))TavernPlot.appendReport(this,text);
                i++;
            }
        }
        try{
            Files.createDirectories(file.getParent());
            String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
            String name=(session==BUILDINGS?"buildings":"session"+session)+"-"+stamp+".txt";
            Files.writeString(file.resolveSibling(name),text,StandardOpenOption.CREATE_NEW);
            message="Saved "+name;
            error=false;
        }catch(IOException e){failure("Export failed. Check profile folder access.");}
    }
}
