package ages.update;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.net.InetAddress;
import static ages.update.ProfileUpdate.*;

/** Exercise a real temporary profile and loopback transfer without a GitHub request. */
public final class UpdateCheck {
    private static void check(boolean ok){if(!ok)throw new AssertionError("Update check failed");}
    private static byte[] zip(String name,String value)throws IOException{
        var out=new ByteArrayOutputStream();
        try(var z=new ZipOutputStream(out)){
            z.putNextEntry(new ZipEntry(name));
            z.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }
    private static void stage(ProfileUpdate p,String old,String name,byte[] data)throws IOException{
        p.stage(old,name,hash(new ByteArrayInputStream(data)),new ByteArrayInputStream(data));
    }
    private static void apply(ProfileUpdate p)throws IOException{ProfileUpdate.apply(p.root,p.job,p.changes);}
    private interface Case {void run()throws Exception;}
    private static void blocked(Case attempt)throws Exception{
        try{attempt.run();throw new AssertionError("Expected update refusal");}catch(IOException expected){}
    }
    private static void test(Path tmp)throws Exception{
        Path host=dir(tmp,"host"),peer=dir(tmp,"peer");
        var address=InetAddress.getLoopbackAddress();
        String old=jar("1.2.0"),next=jar("1.3.0");
        dir(peer,"mods");
        byte[] original=zip("fabric.mod.json","old"),upgrade=zip("fabric.mod.json","next");
        Files.write(peer.resolve(old),original);
        Files.writeString(dir(peer,"saves").resolve("keep"),"world");
        Files.writeString(dir(peer,"config").resolve("keep"),"settings");
        blocked(()->checked(peer,"../mods/craft-the-ages-1.jar"));
        blocked(()->checked(peer,STONE+"assets/minecraft/../../../saves/keep.json"));
        blocked(()->checked(peer,"mods/unrelated.jar"));
        blocked(()->checked(peer,"options.txt"));
        var bad=new ProfileUpdate(peer);
        blocked(()->bad.stage(old,next,"0".repeat(64),new ByteArrayInputStream(upgrade)));
        bad.discard();
        var job=new ProfileUpdate(peer);
        stage(job,old,next,upgrade);
        Files.writeString(job.job.resolve("0"),"interrupted");
        blocked(()->apply(job));
        check(Arrays.equals(original,Files.readAllBytes(peer.resolve(old))));
        job.discard();
        var install=new ProfileUpdate(peer);
        stage(install,old,next,upgrade);
        apply(install);
        check(active(peer,CTA).equals(next)&&Arrays.equals(upgrade,Files.readAllBytes(peer.resolve(next))));
        apply(restore(peer));
        check(active(peer,CTA).equals(old)&&Arrays.equals(original,Files.readAllBytes(peer.resolve(old))));
        // A failure after installing the first file must restore the earlier JAR.
        var interrupted=new ProfileUpdate(peer);
        stage(interrupted,old,next,upgrade);
        stage(interrupted,SHADER,SHADER,zip("shaders/test","test"));
        Files.writeString(peer.resolve("shaderpacks"),"cannot create a directory here");
        blocked(()->apply(interrupted));
        check(active(peer,CTA).equals(old)&&Arrays.equals(original,Files.readAllBytes(peer.resolve(old))));
        Files.delete(peer.resolve("shaderpacks"));
        Files.createDirectories(host.resolve(TAVERN+"assets/crafttheages"));
        Files.writeString(host.resolve(TAVERN+"pack.mcmeta"),"{}");
        Files.writeString(host.resolve(TAVERN+"assets/crafttheages/tavern.json"),"[]");
        Files.writeString(host.resolve(TAVERN+"private.txt"),"must stay on host");
        Files.write(dir(host,"shaderpacks").resolve("ComplementaryUnbound_r5.10.1.zip"),zip("shaders/test","ok"));
        try(var share=new PackShare(host,address,0)){
            blocked(()->PackShare.receivePacks(peer,address,share.port(),"A".repeat(22)));
            var packs=PackShare.receivePacks(peer,address,share.port(),share.code);
            check(packs.changes.size()==3);
            apply(packs);
        }
        try(var share=new PackShare(host,address,0)){
            check(PackShare.receivePacks(peer,address,share.port(),share.code).changes.isEmpty());
        }
        check(!Files.exists(peer.resolve(TAVERN+"private.txt"))&&hash(peer.resolve(SHADER)).equals(hash(host.resolve(SHADER))));
        apply(restore(peer));
        check(!Files.exists(peer.resolve(SHADER))&&Files.readString(peer.resolve("saves/keep")).equals("world")
            &&Files.readString(peer.resolve("config/keep")).equals("settings"));
    }
    public static void run(){
        try{
            Path tmp=Files.createTempDirectory("crafttheages-update-check");
            try{test(tmp);}
            finally{
                try(var paths=Files.walk(tmp)){
                    for(var f:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(f);
                }
            }
            System.out.println("UPDATES checked interrupted downloads, rollback, backups, local pack pairing and unchanged files");
        }catch(Exception e){throw new AssertionError(e);}
    }
}
