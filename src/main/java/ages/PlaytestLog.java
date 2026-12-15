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
    record Check(String name,String steps){}
    record Chapter(String title,String tip,List<Check> tests){}
    enum Result { Untested, Pass, Fail, Skip }
    static final boolean towns=PlaytestLog.class.getResource("/ages-town-playtest.json")!=null;
    final List<Chapter> chapters;
    final List<Check> checks;
    final int session;
    static final String version=FabricLoader.getInstance().getModContainer("crafttheages").orElseThrow()
        .getMetadata().getVersion().getFriendlyString();

    private static List<Chapter> readChapters(int session){
        try(var in=PlaytestLog.class.getResourceAsStream(session==3?"/ages-town-playtest.json":"/ages-playtest.json");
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
        chapters=readChapters(session);
        checks=chapters.stream().flatMap(c->c.tests.stream()).toList();
        // Keep world paths and server addresses out of filenames and reports.
        var id=UUID.nameUUIDFromBytes(world.getBytes(StandardCharsets.UTF_8));
        file=root.resolve("crafttheages-playtests").resolve("session"+session+"-"+id+".properties");
        if(Files.exists(file)){
            try(var in=Files.newBufferedReader(file)){values.load(in);}
            catch(IOException|IllegalArgumentException e){
                readOnly=true;
                failure("Cannot load progress. Export before closing.");
            }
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
    Result result(int i){
        try{return Result.valueOf(get("result."+key(i)));}
        catch(IllegalArgumentException e){return Result.Untested;}
    }
    void mark(int i,Result result){put("result."+key(i),result.name());}
    int last(){
        try{return Math.clamp(Integer.parseInt(get("last")),0,checks.size()-1);}
        catch(NumberFormatException e){return 0;}
    }
    int count(Result value){
        int n=0;
        for(int i=0;i<checks.size();i++)if(result(i)==value)n++;
        return n;
    }
    String summary(){
        return count(Result.Pass)+" passed   "+count(Result.Fail)+" failed   "+count(Result.Skip)+" skipped   "+count(Result.Untested)+" left";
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
        var text=new StringBuilder("Craft the Ages · Session "+session+" · ").append(version).append("\n\n")
            .append(get("world")).append("\n\n").append(summary()).append("\n");
        int i=0;
        for(var chapter:chapters){
            text.append("\n").append(chapter.title).append("\n");
            for(var test:chapter.tests){
                text.append("\n[").append(result(i)).append("] ").append(i+1).append(". ")
                    .append(test.name).append("\n").append(test.steps).append("\n");
                var note=get("note."+key(i++));
                if(!note.isBlank())text.append(note).append("\n");
            }
        }
        try{
            Files.createDirectories(file.getParent());
            String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
            String name="session"+session+"-"+stamp+".txt";
            Files.writeString(file.resolveSibling(name),text,StandardOpenOption.CREATE_NEW);
            message="Saved "+name;
            error=false;
        }catch(IOException e){failure("Export failed. Check profile folder access.");}
    }
}
