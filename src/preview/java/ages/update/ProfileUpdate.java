package ages.update;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;
import static java.nio.file.StandardCopyOption.*;

/** A bounded, profile-local transaction. This class also runs from the installed
 * mod's own code after Quit, when Windows releases the game's open ZIP handles. */
public final class ProfileUpdate {
    static final String BACKUPS="Craft the Ages Backups";
    static final String AREA="crafttheages-updates";
    static final String CTA="mods/craft-the-ages-", API="mods/fabric-api-";
    static final String SHARED="resourcepacks/Craft The Ages/", TAVERN="resourcepacks/Craft the Ages Tavern/";
    static final String STONE="resourcepacks/S03 Prototype/";
    static final String FAITHFUL="resourcepacks/Faithful 64x - Release 15.zip";
    static final String SHADER="shaderpacks/ComplementaryUnbound_r5.10.1.zip";
    private static final Pattern PACK=Pattern.compile(
        "pack\\.mcmeta|pack\\.png|assets/(?:crafttheages|minecraft)/(?:[a-z0-9_-]+/)*[a-z0-9_-]+\\.(?:json|png|png\\.mcmeta|ogg)");
    static final long PACK_LIMIT=512L*1024*1024;
    private static final long RELEASE_LIMIT=128L*1024*1024;
    static String jar(String version){return CTA+version+".jar";}
    static boolean pack(String path){
        if(path.equals(FAITHFUL)||path.equals(SHADER))return true;
        for(String prefix:List.of(SHARED,TAVERN,STONE))
            if(path.startsWith(prefix)&&PACK.matcher(path.substring(prefix.length())).matches())return true;
        return false;
    }
    static boolean allowed(String path){
        return pack(path)||path.matches("mods/(?:craft-the-ages-|fabric-api-)[0-9][A-Za-z0-9.+_-]{1,88}\\.jar");
    }
    // A local rename keeps user additions, even files that aren't shared over LAN.
    static boolean migratePack(Path root)throws IOException{
        if(Files.exists(root.resolve(SHARED),LinkOption.NOFOLLOW_LINKS)
                ||!Files.isRegularFile(root.resolve(TAVERN+"pack.mcmeta"),LinkOption.NOFOLLOW_LINKS))return false;
        Path old=checked(root,TAVERN+"pack.mcmeta").getParent();
        Files.move(old,checked(root,SHARED+"pack.mcmeta").getParent());
        return true;
    }
    static String currentName(String name){
        return name.startsWith(TAVERN)?SHARED+name.substring(TAVERN.length()):name;
    }
    static Path checked(Path root,String name)throws IOException{
        if(!allowed(name))throw new IOException("Unsupported file in update");
        Path file=root.resolve(name);
        for(Path f=file;!f.equals(root);f=f.getParent()){
            if(Files.isSymbolicLink(f))throw new IOException("Linked files cannot be updated");
            if(Files.exists(f)&&!f.toRealPath().startsWith(root.toRealPath()))throw new IOException("Outside profile");
        }
        return file;
    }
    static Path dir(Path parent,String name)throws IOException{
        Path d=parent.resolve(name);
        if(Files.isSymbolicLink(d))throw new IOException("Linked update directory");
        Files.createDirectories(d);
        if(!d.toRealPath().startsWith(parent.toRealPath()))throw new IOException("Outside profile");
        return d;
    }
    static String hash(InputStream stream)throws IOException{
        try{
            var digest=MessageDigest.getInstance("SHA-256");
            stream.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(),digest));
            return HexFormat.of().formatHex(digest.digest());
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static String hash(Path f)throws IOException{
        if(!Files.exists(f))return "-";
        try(var in=Files.newInputStream(f)){return hash(in);}
    }
    static String active(Path root,String prefix)throws IOException{
        try(var paths=Files.list(root.resolve("mods"))){
            var found=paths.map(f->"mods/"+f.getFileName()).filter(n->n.startsWith(prefix)&&n.endsWith(".jar")).toList();
            if(found.size()!=1)throw new IOException("Expected one "+(prefix.equals(CTA)?"Craft the Ages":"Fabric API")+" JAR");
            checked(root,found.getFirst());
            return found.getFirst();
        }
    }
    record Change(String oldFile,String newFile,String before,String after){
        Change reverse(){return new Change(newFile,oldFile,after,before);}
    }
    final Path root,job;
    final List<Change> changes=new ArrayList<>();
    boolean enablePack;
    private long total;
    ProfileUpdate(Path root)throws IOException{
        this.root=root.toRealPath();
        this.job=Files.createTempDirectory(dir(this.root,AREA),"job-");
    }
    void stage(String oldFile,String newFile,String expected,InputStream in)throws IOException{
        String before=hash(checked(root,oldFile));
        checked(root,newFile);
        if(!expected.matches("[a-f0-9]{64}"))throw new IOException("Invalid download hash");
        if(oldFile.equals(newFile)&&before.equals(expected))return;
        var staged=job.resolve(""+changes.size());
        try(var out=Files.newOutputStream(staged,StandardOpenOption.CREATE_NEW)){
            byte[] buffer=new byte[32768];
            for(int n;(n=in.read(buffer))!=-1;){
                if((total+=n)>(pack(newFile)?PACK_LIMIT:RELEASE_LIMIT))throw new IOException("Update too large");
                out.write(buffer,0,n);
            }
        }
        if(!hash(staged).equals(expected))throw new IOException("Download verification failed");
        changes.add(new Change(oldFile,newFile,before,expected));
    }
    private static List<Change> read(Path file)throws IOException{
        var list=new ArrayList<Change>();
        try(var in=new DataInputStream(Files.newInputStream(file))){
            int n=in.readInt();
            if(n<1||n>512)throw new IOException("Bad update size");
            for(int i=0;i<n;i++)list.add(new Change(in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF()));
        }
        return list;
    }
    private static Path write(Path dir,List<Change> changes)throws IOException{
        var file=dir.resolve("files");
        try(var out=new DataOutputStream(Files.newOutputStream(file,StandardOpenOption.CREATE_NEW))){
            out.writeInt(changes.size());
            for(var c:changes){out.writeUTF(c.oldFile);out.writeUTF(c.newFile);out.writeUTF(c.before);out.writeUTF(c.after);}
        }
        return file;
    }
    private static void verify(Path root,Path job,List<Change> changes)throws IOException{
        Set<String> seen=new HashSet<>();
        int i=0;
        for(var c:changes){
            var from=checked(root,c.oldFile);var to=checked(root,c.newFile);
            String family=c.oldFile.startsWith(CTA)?CTA:c.oldFile.startsWith(API)?API:null;
            if(family==null?!c.oldFile.equals(c.newFile):!c.newFile.startsWith(family)||!active(root,family).equals(c.oldFile)||c.after.equals("-"))
                throw new IOException("Unexpected update target");
            if(!seen.add(c.newFile)||!hash(from).equals(c.before)||(!from.equals(to)&&Files.exists(to)))
                throw new IOException("Profile changed. Check files again");
            Path staged=job.resolve(""+i++);
            if(Files.isSymbolicLink(staged)||!hash(staged).equals(c.after))throw new IOException("Staged file changed");
            if(family!=null||c.newFile.endsWith(".zip")&&!c.after.equals("-")){
                try(var z=new ZipFile(staged.toFile())){
                    if(family!=null&&z.getEntry("fabric.mod.json")==null)throw new IOException("Invalid mod");
                }
            }
        }
    }
    // Backups are kept as exact files outside mods. The inverse plan is only
    // usable while the installed files still match this particular transaction.
    static void apply(Path root,Path job,List<Change> changes)throws IOException{
        apply(root,job,changes,false);
    }
    static void apply(Path root,Path job,List<Change> changes,boolean enablePack)throws IOException{
        verify(root,job,changes);
        Path backup=Files.createTempDirectory(dir(root,BACKUPS),"update-");
        int done=0;
        try{
            for(var c:changes){
                Path from=checked(root,c.oldFile),to=checked(root,c.newFile);
                Files.createDirectories(to.getParent());
                if(!c.before.equals("-")){
                    var copy=backup.resolve(""+done);
                    Files.copy(from,copy);
                    if(!hash(copy).equals(c.before))throw new IOException("Could not verify backup");
                }
                if(c.after.equals("-"))Files.delete(from);
                else{
                    Files.move(job.resolve(""+done),to,ATOMIC_MOVE,REPLACE_EXISTING);
                }
                done++;
                if(!from.equals(to))Files.delete(from);
                if(!hash(to).equals(c.after))throw new IOException("Could not verify install");
            }
            write(backup,changes.stream().map(Change::reverse).toList());
            // Only the successful transaction named by "previous" can request activation.
            if(enablePack)Files.createFile(backup.resolve("enable-pack"));
            Path area=dir(root,AREA);
            Files.writeString(area.resolve("previous"),backup.getFileName().toString());
        }catch(IOException e){
            while(done>0){
                var c=changes.get(--done);
                try{
                    if(!c.before.equals("-"))Files.copy(backup.resolve(""+done),root.resolve(c.oldFile),REPLACE_EXISTING);
                    if(!c.oldFile.equals(c.newFile)||c.before.equals("-"))Files.deleteIfExists(root.resolve(c.newFile));
                }catch(IOException failure){e.addSuppressed(failure);}
            }
            throw e;
        }
    }
    private static Path previousBackup(Path root)throws IOException{
        String previous=Files.readString(root.resolve(AREA+"/previous"));
        if(!previous.matches("update-[0-9]+"))throw new IOException("Unknown backup");
        Path backup=root.resolve(BACKUPS).resolve(previous);
        if(Files.isSymbolicLink(backup.getParent())||!Files.isDirectory(backup,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Backup unavailable");
        return backup;
    }
    static Path pendingPack(Path root)throws IOException{
        if(!Files.isRegularFile(root.resolve(AREA+"/previous"),LinkOption.NOFOLLOW_LINKS))return null;
        Path marker=previousBackup(root).resolve("enable-pack");
        return Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)?marker:null;
    }
    static ProfileUpdate restore(Path root)throws IOException{
        var backup=previousBackup(root);
        var update=new ProfileUpdate(root);
        boolean migrated=!Files.exists(root.resolve(TAVERN))&&Files.isRegularFile(root.resolve(SHARED+"pack.mcmeta"));
        for(var c:read(backup.resolve("files"))){
            update.changes.add(migrated?new Change(currentName(c.oldFile),currentName(c.newFile),c.before,c.after):c);
        }
        for(int i=0;i<update.changes.size();i++){
            if(!update.changes.get(i).after.equals("-"))Files.copy(backup.resolve(""+i),update.job.resolve(""+i));
        }
        verify(root,update.job,update.changes);
        return update;
    }
    void discard()throws IOException{
        try(var files=Files.list(job)){
            for(var f:files.toList())Files.deleteIfExists(f);
        }
        Files.deleteIfExists(job);
    }
    void finishOnExit()throws IOException{
        verify(root,job,changes);
        String digest=hash(write(job,changes));
        // Only the currently installed updater code is run. Nothing downloaded
        // is executed during installation. Use the game's own Java runtime.
        var code=job.resolve("code");
        for(String file:List.of("ProfileUpdate.class","ProfileUpdate$Change.class")){
            Path target=code.resolve("ages/update/"+file);
            Files.createDirectories(target.getParent());
            try(var in=ProfileUpdate.class.getResourceAsStream(file)){Files.copy(Objects.requireNonNull(in),target);}
        }
        Path bin=Path.of(System.getProperty("java.home"),"bin");
        Path java=Files.exists(bin.resolve("javaw.exe"))?bin.resolve("javaw.exe"):bin.resolve("java");
        var process=new ProcessBuilder(java.toString(),"-cp",code.toString(),ProfileUpdate.class.getName(),
            ""+ProcessHandle.current().pid(),digest,Boolean.toString(enablePack)).directory(job.toFile()).redirectErrorStream(true)
            .redirectOutput(job.resolve("apply.log").toFile()).start();
        try{
            for(int i=0;i<100&&process.isAlive();i++){
                if(Files.exists(job.resolve("ready")))return;
                Thread.sleep(50);
            }
            process.destroy();
            throw new IOException("Could not start update. See apply.log");
        }catch(InterruptedException e){process.destroy();Thread.currentThread().interrupt();throw new IOException(e);}
    }
    public static void main(String[] args)throws Exception{
        Path job=Path.of("").toRealPath(),area=job.getParent(),root=area.getParent();
        if(!area.getFileName().toString().equals(AREA)||!job.getFileName().toString().startsWith("job-"))throw new IOException();
        Path result=area.resolve("result");
        try{
            var parent=ProcessHandle.current().parent().orElseThrow();
            if(parent.pid()!=Long.parseLong(args[0]))throw new IOException("Invalid update session");
            Files.createFile(job.resolve("ready"));
            parent.onExit().get(180,TimeUnit.SECONDS);
            Path plan=job.resolve("files");
            if(!hash(plan).equals(args[1]))throw new IOException("Invalid update plan");
            apply(root,job,read(plan),Boolean.parseBoolean(args[2]));
            Files.writeString(result,"Update verified. Your backup is ready.");
        }catch(Exception ex){
            Files.writeString(result,"Update failed. Check the backup and apply.log.");
            throw ex;
        }
    }
}
