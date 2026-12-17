package ages;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public record Settings(int dayMinutes,int nightMinutes,int hostilePercent,int pitSeconds,boolean shelter,boolean graphicCapitalPunishment) {
    static Settings load() {
        Path path=FabricLoader.getInstance().getConfigDir().resolve("crafttheages.properties");
        Properties props=new Properties();
        props.setProperty("dayMinutes","20");
        props.setProperty("nightMinutes","10");
        props.setProperty("overworldMonsterPercent","25");
        props.setProperty("pitSeconds","90");
        props.setProperty("requireShelter","true");
        props.setProperty("graphicCapitalPunishment","false");
        try {
            if (Files.exists(path)) {
                try (var in=Files.newInputStream(path)) { props.load(in); }
            } else {
                Files.createDirectories(path.getParent());
                try (var out=Files.newOutputStream(path)) { props.store(out,"Craft the Ages - restart to apply"); }
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return new Settings(number(props,"dayMinutes",1,240),number(props,"nightMinutes",1,240),
            number(props,"overworldMonsterPercent",0,100),number(props,"pitSeconds",1,3600),
            Boolean.parseBoolean(props.getProperty("requireShelter")),Boolean.parseBoolean(props.getProperty("graphicCapitalPunishment")));
    }
    static int number(Properties p,String key,int min,int max) {
        return Math.clamp(Integer.parseInt(p.getProperty(key)),min,max);
    }
    float rate(long time) { return 10f / (Math.floorMod(time,24000)<12000?dayMinutes:nightMinutes); }
}
