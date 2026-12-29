package ages.update;

import java.io.*;
import java.net.InetAddress;
import java.nio.file.*;
import java.util.Comparator;
import java.util.zip.ZipOutputStream;
import static ages.update.ProfileUpdate.*;

/** LAN-only check, runnable independently of the world generation and release checks. */
public final class PackSyncCheck {
    private static final InetAddress LOCAL=InetAddress.getLoopbackAddress();
    private static final String META="pack.mcmeta", INDEX="assets/crafttheages/tavern.json";
    private static final String PACK="{\"pack\":{\"description\":\"Music\",\"min_format\":[97,1],\"max_format\":[97,1]}}";

    private static void check(boolean ok,String detail){
        if(!ok)throw new AssertionError("Pack sync: "+detail);
    }
    private static void write(Path root,String name,String text)throws IOException{
        var file=root.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file,text);
    }
    private static ProfileUpdate receive(Path host,Path peer)throws Exception{
        try(var share=new PackShare(host,LOCAL,0)){
            return PackShare.receivePacks(peer,LOCAL,share.port(),share.code);
        }
    }
    private static void install(ProfileUpdate job)throws IOException{
        ProfileUpdate.apply(job.root,job.job,job.changes,job.enablePack);
    }
    static void test(Path tmp,Path peer)throws Exception{
        Path host=dir(tmp,"host");
        write(host,TAVERN+META,PACK);
        write(host,TAVERN+INDEX,"[]");
        write(host,TAVERN+"private.txt","keep local");
        Files.createDirectories(host.resolve("shaderpacks"));
        try(var zip=new ZipOutputStream(Files.newOutputStream(host.resolve(SHADER)))){zip.finish();}
        try(var share=new PackShare(host,LOCAL,0)){
            try{
                PackShare.receivePacks(peer,LOCAL,share.port(),"A".repeat(22));
                throw new AssertionError("Accepted an incorrect pairing code");
            }catch(IOException expected){}
        }
        var legacy=receive(host,peer);
        check(legacy.enablePack&&legacy.changes.size()==3&&pendingPack(peer)==null,"legacy offer or premature activation");
        install(legacy);
        check(pendingPack(peer)!=null&&Files.isRegularFile(pendingPack(peer)),"missing activation marker");
        check(!Files.exists(peer.resolve(TAVERN))&&!Files.exists(peer.resolve(SHARED+"private.txt")),"legacy copy or private file");
        check(Files.mismatch(peer.resolve(SHARED+INDEX),host.resolve(TAVERN+INDEX))==-1
            &&hash(peer.resolve(SHADER)).equals(hash(host.resolve(SHADER))),"changed bytes");

        Files.delete(pendingPack(peer));
        check(migratePack(host)&&!migratePack(host)&&Files.exists(host.resolve(SHARED+"private.txt")),"folder migration");
        var same=receive(host,peer);
        check(same.changes.isEmpty()&&same.enablePack,"matching files still need selection");
        same.discard();
        install(restore(peer));
        check(pendingPack(peer)==null&&!Files.exists(peer.resolve(SHADER))&&!Files.exists(peer.resolve(SHARED+META)),"restore");

        write(host,TAVERN+META,PACK);
        write(host,TAVERN+INDEX,"[\"crafttheages:tavern.old\"]");
        check(!migratePack(host)&&Files.readString(host.resolve(SHARED+INDEX)).equals("[]")
            &&Files.exists(host.resolve(TAVERN+INDEX)),"overwrote an existing pack");
        var current=receive(host,peer);
        check(current.enablePack&&current.changes.size()==3,"shared folder must take precedence");
        // Block the final archive after the resource files are installed.
        Files.deleteIfExists(peer.resolve("shaderpacks"));
        Files.writeString(peer.resolve("shaderpacks"),"blocked");
        try{
            install(current);
            throw new AssertionError("Expected an interrupted install");
        }catch(IOException expected){}
        check(pendingPack(peer)==null&&!Files.exists(peer.resolve(SHARED+META)),"failed sync left pack enabled");
        Files.delete(peer.resolve("shaderpacks"));
        install(receive(host,peer));
        check(Files.readString(peer.resolve(SHARED+INDEX)).equals("[]")&&pendingPack(peer)!=null,"wrong playlist");
        install(restore(peer));
        var other=dir(tmp,"other");
        write(other,STONE+META,PACK);
        var unrelated=receive(other,peer);
        check(!unrelated.enablePack,"unrelated transfer requested activation");
        install(unrelated);
        check(pendingPack(peer)==null,"stale activation request");

        // A backup made before the rename must restore the original bytes at the new path.
        Path old=dir(tmp,"old");
        write(old,TAVERN+META,PACK);
        write(old,TAVERN+INDEX,"[]");
        var update=new ProfileUpdate(old);
        var stream=new ByteArrayInputStream("[\"crafttheages:tavern.000\"]".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String digest=hash(stream);
        stream.reset();
        update.stage(TAVERN+INDEX,TAVERN+INDEX,digest,stream);
        install(update);
        check(migratePack(old),"legacy backup migration");
        install(restore(old));
        check(Files.readString(old.resolve(SHARED+INDEX)).equals("[]")&&!Files.exists(old.resolve(TAVERN)),"legacy backup restore");
    }
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("crafttheages-pack-check");
        try{test(tmp,dir(tmp,"peer"));}
        finally{
            try(var paths=Files.walk(tmp)){
                for(var f:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);
            }
        }
        System.out.println("PACKS verified LAN pairing, migration, activation, matching files, rollback and restore");
    }
}
