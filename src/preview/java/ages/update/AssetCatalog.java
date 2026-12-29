package ages.update;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Both peers resolve file indices against this release's local catalog.
 * To refresh, write one UTF-8 TSV row per approved file in ordinal path order
 * (profile-relative path with /, byte count, lowercase SHA-256). No pack data. */
final class AssetCatalog {
    record Entry(String name,long size,String hash){}
    private static List<Entry> catalog;

    static synchronized List<Entry> entries()throws IOException{
        if(catalog!=null)return catalog;
        var stream=AssetCatalog.class.getResourceAsStream("/ages/lan-assets.tsv");
        if(stream==null)throw new IOException("Missing LAN asset catalog");
        var list=new ArrayList<Entry>();
        long total=0;
        try(var in=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                var fields=line.split("\t",-1);
                String name=fields[0];
                if(fields.length!=3||list.size()>=512||!ProfileUpdate.pack(name)
                        ||name.startsWith(ProfileUpdate.TAVERN)
                        ||(!list.isEmpty()&&name.compareTo(list.getLast().name())<=0)
                        ||!fields[1].matches("[1-9][0-9]{0,8}")||!fields[2].matches("[a-f0-9]{64}"))
                    throw new IOException("Invalid LAN asset catalog row "+(list.size()+1));
                long size=Long.parseLong(fields[1]);
                if(size>64L*1024*1024||(total+=size)>ProfileUpdate.PACK_LIMIT)
                    throw new IOException("LAN asset catalog exceeds transfer limits");
                list.add(new Entry(name,size,fields[2]));
            }
        }
        if(list.isEmpty())throw new IOException("Empty LAN asset catalog");
        return catalog=List.copyOf(list);
    }
}
