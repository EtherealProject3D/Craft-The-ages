package ages.update;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import static ages.update.ProfileUpdate.*;

/** Opt-in, short-lived sharing for the two local pack folders and two archives.
 * Both peers need the random code shown in the host's menu. No code or config
 * can be requested and file names never come from a remote directory listing. */
final class PackShare implements AutoCloseable {
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final int PORT=39436;
    private final ServerSocket listener;
    private final Path root;
    final String code;
    volatile String status="Waiting for the other computer";
    private volatile Socket session;
    private final Instant end=Instant.now().plusSeconds(600);

    static InetAddress local()throws IOException{
        for(var nic:NetworkInterface.networkInterfaces().toList())
            if(nic.isUp()&&!nic.isVirtual())for(var addr:nic.inetAddresses().toList())
                if(addr instanceof Inet4Address&&addr.isSiteLocalAddress())return addr;
        throw new IOException("Connect to a private home network first");
    }
    PackShare(Path root,InetAddress address,int port)throws IOException{
        this.root=root;
        if(!address.isSiteLocalAddress()&&!address.isLoopbackAddress())throw new IOException("Use a private LAN");
        listener=new ServerSocket(port,1,address);
        listener.setSoTimeout(2000);
        code=Base64.getUrlEncoder().withoutPadding().encodeToString(random(16));
        Thread.ofVirtual().start(this::serve);
    }
    static PackShare open(Path root)throws IOException{return new PackShare(root,local(),PORT);}
    int port(){return listener.getLocalPort();}
    String address(){return listener.getInetAddress().getHostAddress();}
    public void close(){
        try{listener.close();if(session!=null)session.close();}catch(IOException ignored){}
    }
    private static byte[] random(int n){var bytes=new byte[n];RANDOM.nextBytes(bytes);return bytes;}
    private static byte[] key(String code)throws IOException{
        if(!code.matches("[\\w-]{22}"))throw new IOException("Enter the full pairing code");
        return Base64.getUrlDecoder().decode(code);
    }
    private static byte[] protect(int mode,byte[] key,byte[] iv,byte[] bytes)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
        return cipher.doFinal(bytes);
    }
    private static void frame(DataOutputStream out,byte[] key,byte[] payload)throws Exception{
        byte[] nonce=random(12);
        byte[] data=protect(Cipher.ENCRYPT_MODE,key,nonce,payload);
        out.writeInt(data.length);out.write(nonce);out.write(data);out.flush();
    }
    private static byte[] receive(DataInputStream in,byte[] key,int max)throws Exception{
        int n=in.readInt();
        if(n<16||n>max+16)throw new IOException("Unexpected pack size");
        byte[] iv=new byte[12],data=new byte[n];
        in.readFully(iv);in.readFully(data);
        return protect(Cipher.DECRYPT_MODE,key,iv,data);
    }
    private static DataInputStream input(Socket socket)throws IOException{
        socket.setSoTimeout(30000);
        return new DataInputStream(new BufferedInputStream(socket.getInputStream()));
    }
    private static DataOutputStream output(Socket socket)throws IOException{
        return new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }
    private List<String> packs()throws IOException{
        var list=new ArrayList<String>();
        // Share one copy. A profile that still has the old folder may be the host.
        String shared=Files.isRegularFile(checked(root,SHARED+"pack.mcmeta"))?SHARED:TAVERN;
        for(String folder:List.of(STONE,shared)){
            Path path=checked(root,folder+"pack.mcmeta").getParent();
            if(Files.isRegularFile(path.resolve("pack.mcmeta")))try(var files=Files.walk(path)){
                for(var file:files.filter(f->Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)).toList()){
                    var name=root.relativize(file).toString().replace('\\','/');
                    if(pack(name))list.add(name);
                }
            }
        }
        for(String name:List.of(FAITHFUL,SHADER))if(Files.isRegularFile(checked(root,name)))list.add(name);
        if(list.isEmpty()||list.size()>512)throw new IOException("Check the host's pack folders");
        return list;
    }
    private void serve(){
        try{
            while(!listener.isClosed()&&Instant.now().isBefore(end)){
                try(Socket s=listener.accept()){
                    session=s;
                    if(!s.getInetAddress().isSiteLocalAddress()&&!s.getInetAddress().isLoopbackAddress())continue;
                    var in=input(s);var out=output(s);var key=key(code);
                    var challenge=random(32);out.write(challenge);out.flush();
                    if(!MessageDigest.isEqual(challenge,receive(in,key,32)))continue;
                    status="Comparing packs";
                    var list=packs();
                    out.writeInt(list.size());
                    long total=0;
                    for(String name:list){
                        var path=checked(root,name);
                        if((total+=Files.size(path))>PACK_LIMIT)throw new IOException("Too many pack files");
                        String digest=hash(path);
                        frame(out,key,(name+"\n"+digest).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        if(in.readBoolean())frame(out,key,Files.readAllBytes(path));
                    }
                    status="Transfer complete";
                    return;
                }catch(SocketTimeoutException idle){
                    if(session!=null)status="Connection timed out";
                }catch(Exception ex){
                    if(!listener.isClosed())status="Check the code and pack folders";
                }finally{session=null;}
            }
            status="Sharing stopped";
        }finally{close();}
    }
    static ProfileUpdate fetch(Path root,String address,String code)throws Exception{
        if(!address.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))throw new IOException("Enter the host's LAN address");
        var ip=InetAddress.getByName(address);
        if(!ip.isSiteLocalAddress())throw new IOException("Use a private LAN address");
        return receivePacks(root,ip,PORT,code);
    }
    static ProfileUpdate receivePacks(Path root,InetAddress address,int port,String code)throws Exception{
        var key=key(code);
        var job=new ProfileUpdate(root);
        try(var s=new Socket()){
            s.connect(new InetSocketAddress(address,port),6000);
            var in=input(s);var out=output(s);
            byte[] challenge=new byte[32];in.readFully(challenge);frame(out,key,challenge);
            int count=in.readInt();
            if(count<1||count>512)throw new IOException("Invalid pack list");
            Set<String> received=new HashSet<>();
            for(int i=0;i<count;i++){
                var parts=new String(receive(in,key,512),java.nio.charset.StandardCharsets.UTF_8).split("\n");
                if(parts.length!=2||!pack(parts[0])||!parts[1].matches("[a-f0-9]{64}"))throw new IOException("Unexpected pack entry");
                String file=currentName(parts[0]);
                if(!received.add(file))throw new IOException("Duplicate pack file");
                if(file.equals(SHARED+"pack.mcmeta"))job.enablePack=true;
                boolean changed=!hash(checked(root,file)).equals(parts[1]);
                out.writeBoolean(changed);out.flush();
                if(changed)job.stage(file,file,parts[1],new ByteArrayInputStream(receive(in,key,64*1024*1024)));
            }
            return job;
        }catch(Exception ex){job.discard();throw ex;}
    }
}
