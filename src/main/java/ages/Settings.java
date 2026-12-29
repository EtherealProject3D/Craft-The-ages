package ages;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public record Settings(int dayMinutes,int nightMinutes,int hostilePercent,int pitSeconds,boolean shelter,boolean graphicCapitalPunishment,int seasonDays,int spoilDays,boolean exposure) {
    private static Path file(){return FabricLoader.getInstance().getConfigDir().resolve("crafttheages.properties");}
    static Settings load() {return load(file());}
    static Settings load(Path path) {
        Properties props=new Properties();
        props.setProperty("dayMinutes","20");
        props.setProperty("nightMinutes","20");
        props.setProperty("overworldMonsterPercent","25");
        props.setProperty("pitSeconds","90");
        props.setProperty("requireShelter","true");
        props.setProperty("graphicCapitalPunishment","false");
        props.setProperty("seasonDays","12");
        props.setProperty("spoilDays","0");
        props.setProperty("exposure","true");
        try {
            if (Files.exists(path)) {
                try (var in=Files.newInputStream(path)) { props.load(in); }
                if(!props.containsKey("clockVersion")){
                    if("20".equals(props.getProperty("dayMinutes"))&&"10".equals(props.getProperty("nightMinutes"))){
                        Path copy=path.resolveSibling("crafttheages.properties.before-40-minute-clock");
                        if(!Files.exists(copy))Files.copy(path,copy);
                        props.setProperty("nightMinutes","20");
                    }
                    store(path,props);
                }
            } else {
                Files.createDirectories(path.getParent());
                store(path,props);
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return new Settings(number(props,"dayMinutes",1,240),number(props,"nightMinutes",1,240),
            number(props,"overworldMonsterPercent",0,100),number(props,"pitSeconds",1,3600),
            Boolean.parseBoolean(props.getProperty("requireShelter")),Boolean.parseBoolean(props.getProperty("graphicCapitalPunishment")),number(props,"seasonDays",0,120),
            number(props,"spoilDays",0,120),Boolean.parseBoolean(props.getProperty("exposure")));
    }
    private static void store(Path path,Properties props) throws IOException {
        props.setProperty("clockVersion","2");
        Path temp=Files.createTempFile(path.getParent(),"crafttheages-",".tmp");
        try{
            try(var out=Files.newOutputStream(temp)){props.store(out,"Craft the Ages");}
            Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(temp);}
    }
    public static void saveClock(int day,int night) throws IOException {
        if(day<1||day>240||night<1||night>240)throw new IllegalArgumentException("Invalid minutes");
        Properties props=new Properties();
        try(var in=Files.newInputStream(file())){props.load(in);}
        props.setProperty("dayMinutes",String.valueOf(day));
        props.setProperty("nightMinutes",String.valueOf(night));
        store(file(),props);
        Ages.CONFIG=load();
    }
    static int number(Properties p,String key,int min,int max) {
        return Math.clamp(Integer.parseInt(p.getProperty(key)),min,max);
    }
    public float rate(long time) { return 10f / (Math.floorMod(time,24000)<12000?dayMinutes:nightMinutes); }
}
