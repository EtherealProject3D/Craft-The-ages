package ages.update;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static ages.update.ProfileUpdate.*;

/** Both peers use their bundled catalog. The wire supplies indices and content only. */
final class LanAssetInstall {
    interface Source {
        /** One file, bounded by the catalog size and ending at EOF. */
        InputStream open(int index)throws IOException;
        default void begin(long bytes){}
        default void check()throws IOException{}
    }
    record Result(int changed,boolean shared,boolean sharedChanged,boolean stoneChanged){}

    private static boolean matches(Path root,AssetCatalog.Entry entry)throws IOException{
        Path file=checked(root,entry.name());
        if(Files.notExists(file))return false;
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid LAN pack file");
        return Files.size(file)==entry.size()&&hash(file).equals(entry.hash());
    }

    // A folder is one pack. Never install a playlist without all its recordings.
    private static BitSet group(List<AssetCatalog.Entry> entries,String prefix){
        var mask=new BitSet();
        for(int i=0;i<entries.size();i++)if(entries.get(i).name().startsWith(prefix))mask.set(i);
        return mask;
    }
    private static boolean partial(BitSet files,BitSet mask){
        var missing=(BitSet)mask.clone();
        missing.andNot(files);
        return files.intersects(mask)&&!missing.isEmpty();
    }
    static BitSet available(Path root)throws IOException{
        root=root.toRealPath();
        var entries=AssetCatalog.entries();
        var files=new BitSet();
        for(int i=0;i<entries.size();i++)if(matches(root,entries.get(i)))files.set(i);
        for(String prefix:List.of(SHARED,STONE)){
            var mask=group(entries,prefix);
            if(partial(files,mask))files.andNot(mask);
        }
        return files;
    }

    static Result receive(Path root,BitSet offered,Source source)throws IOException{
        root=root.toRealPath();
        var entries=AssetCatalog.entries();
        var files=(BitSet)offered.clone();
        if(files.length()>entries.size())throw new IOException("Unknown LAN asset");
        var shared=group(entries,SHARED);
        var stone=group(entries,STONE);
        if(partial(files,shared)||partial(files,stone))throw new IOException("Incomplete LAN pack");
        var needed=new BitSet();
        for(int i=files.nextSetBit(0);i>=0;i=files.nextSetBit(i+1)){
            source.check();
            if(!matches(root,entries.get(i)))needed.set(i);
        }
        boolean enable=files.intersects(shared);
        if(needed.isEmpty())return new Result(0,enable,false,false);

        source.begin(needed.stream().mapToLong(i->entries.get(i).size()).sum());
        var update=new ProfileUpdate(root);
        try{
            for(int i=needed.nextSetBit(0);i>=0;i=needed.nextSetBit(i+1)){
                source.check();
                var entry=entries.get(i);
                try(var in=source.open(i)){
                    update.stage(entry.name(),entry.name(),entry.hash(),in);
                }
            }
            source.check();
            if(!update.changes.isEmpty())apply(update.root,update.job,update.changes,enable);
            return new Result(update.changes.size(),enable,needed.intersects(shared),needed.intersects(stone));
        }finally{
            update.discard();
        }
    }

    private LanAssetInstall(){}
}
