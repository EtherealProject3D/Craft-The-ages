package ages.update;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static ages.update.ProfileUpdate.*;

/** Run against the release JAR. Both fixture roots are read-only. */
public final class LanAssetCheck {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }
    private static void reject(Path guest,BitSet offer,LanAssetInstall.Source source)throws IOException{
        try{
            LanAssetInstall.receive(guest,offer,source);
            throw new AssertionError("Accepted invalid transfer");
        }catch(IOException expected){
            check(!Files.exists(guest.resolve(AREA+"/previous")),"Committed a failed job");
        }
    }
    public static void main(String[] args)throws Exception{
        var host=Path.of(args[0]).toRealPath();
        var old=Path.of(args[1]).toRealPath();
        var guest=Files.createTempDirectory("cta-download-").toRealPath();
        try{
            var entries=AssetCatalog.entries();
            var offer=LanAssetInstall.available(host);
            check(offer.cardinality()==entries.size(),"Incomplete host fixture");
            var missing=new BitSet();
            for(int i=0;i<entries.size();i++){
                var file=entries.get(i);
                var before=checked(old,file.name());
                if(Files.isRegularFile(before)){
                    var to=checked(guest,file.name());
                    Files.createDirectories(to.getParent());
                    Files.copy(before,to);
                }
                if(!hash(before).equals(file.hash()))missing.set(i);
            }
            check(!missing.isEmpty()&&missing.cardinality()<entries.size(),"Use an older partial pack");
            var extra=guest.resolve(SHARED+"private.txt");
            Files.writeString(extra,"local");
            LanAssetInstall.Source noFiles=index->{throw new AssertionError("Unexpected request "+index);};
            var invalid=new BitSet();
            invalid.set(entries.size());
            reject(guest,invalid,noFiles);
            invalid.clear();
            invalid.set(0);
            reject(guest,invalid,noFiles);
            reject(guest,offer,index->new ByteArrayInputStream(new byte[(int)entries.get(index).size()]));
            reject(guest,offer,new LanAssetInstall.Source(){
                boolean started;
                public InputStream open(int index)throws IOException{
                    started=true;
                    return Files.newInputStream(host.resolve(entries.get(index).name()));
                }
                public void check()throws IOException{if(started)throw new IOException("Disconnected");}
            });
            check(!LanAssetInstall.available(guest).get(0),"Offered an incomplete sound pack");
            var requested=new BitSet();
            var result=LanAssetInstall.receive(guest,offer,index->{
                check(!requested.get(index),"Duplicate request");
                requested.set(index);
                return Files.newInputStream(host.resolve(entries.get(index).name()));
            });
            check(requested.equals(missing)&&result.changed()==missing.cardinality(),"Invalid delta");
            check(result.sharedChanged()&&pendingPack(guest)!=null,"Missing activation");
            check(LanAssetInstall.receive(guest,offer,noFiles).changed()==0,"Unnecessary installation");
            var undo=restore(guest);
            apply(guest,undo.job,undo.changes,undo.enablePack);
            for(var entry:entries)
                check(hash(guest.resolve(entry.name())).equals(hash(old.resolve(entry.name()))),"Restore failed");
            check("local".equals(Files.readString(extra)),"Touched extra files");
            System.out.println("Verified "+result.changed()+" changed files, "+(offer.cardinality()-result.changed())
                +" unchanged, no repeat downloads, invalid offers, corruption, disconnect and restore");
        }finally{
            try(var files=Files.walk(guest)){
                for(var file:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);
            }
        }
    }
}
