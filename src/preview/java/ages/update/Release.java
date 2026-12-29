package ages.update;

import com.google.gson.JsonParser;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.*;
import static ages.update.ProfileUpdate.*;

/** Only the project release channel and the official Fabric Maven supply code.
 * Pack sharing is separate and has no path into the mods directory. */
record Release(String version,String digest,String notes,String api,String apiHash){
    private static final String BASE="https://github.com/EtherealProject3D/Craft-The-ages/releases/";
    private static final HttpClient CLIENT=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private static InputStream get(String url)throws Exception{
        URI uri=URI.create(url);
        for(int i=0;i<5;i++){
            if(!"https".equals(uri.getScheme())||!Set.of("github.com","release-assets.githubusercontent.com",
                    "objects.githubusercontent.com","maven.fabricmc.net").contains(uri.getHost()))
                throw new IOException("Unexpected release host");
            var response=CLIENT.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                .header("User-Agent","CraftTheAges/26.3").GET().build(),HttpResponse.BodyHandlers.ofInputStream());
            if(response.statusCode()==200){
                var body=response.body();
                CompletableFuture.delayedExecutor(90,TimeUnit.SECONDS).execute(()->{
                    try{body.close();}catch(IOException ignored){}
                });
                return body;
            }
            response.body().close();
            if(response.statusCode()/100!=3)throw new IOException("Release feed unavailable ("+response.statusCode()+")");
            uri=uri.resolve(response.headers().firstValue("location").orElseThrow());
        }
        throw new IOException("Too many release redirects");
    }
    static Release latest()throws Exception{
        try(var in=get(BASE+"latest/download/crafttheages-26.3.properties")){
            return parse(in);
        }
    }
    static Release parse(InputStream in)throws Exception{
        var p=new Properties();
        byte[] raw=in.readNBytes(8193);
        if(raw.length>8192)throw new IOException("Invalid release file");
        p.load(new ByteArrayInputStream(raw));
        var r=new Release(p.getProperty("version",""),p.getProperty("sha256",""),
            p.getProperty("changes","").strip(),p.getProperty("api",""),p.getProperty("apiHash",""));
        if(!"26.3".equals(p.getProperty("minecraft"))||!r.version.matches("[0-9][A-Za-z0-9.+-]{1,76}")
                ||!r.digest.matches("[a-f0-9]{64}")||!r.api.matches("[0-9.]+\\+26\\.3")||!r.apiHash.matches("[a-f0-9]{64}"))
            throw new IOException("Incompatible release file");
        if(!FabricLoader.getInstance().isModLoaded("fabric-api")||!meets("fabricloader",p.getProperty("loader","0.20.1")))
            throw new IOException("Check Fabric Loader and API versions");
        return r;
    }
    private static boolean meets(String id,String required)throws VersionParsingException{
        return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getVersion()
            .compareTo(Version.parse(required))>=0;
    }
    boolean needsMod()throws VersionParsingException{return !meets("crafttheages",version);}
    boolean needsApi()throws VersionParsingException{return !meets("fabric-api",api);}
    boolean available()throws VersionParsingException{return needsMod()||needsApi();}
    ProfileUpdate download(Path root)throws Exception{
        var job=new ProfileUpdate(root);
        try{
            if(needsMod()){
                String name=jar(version);
                try(var stream=get(BASE+"download/v"+version+"/"+name.substring(5))){
                    job.stage(active(root,CTA),name,digest,stream);
                }
                validate(job,"crafttheages",version);
            }
            if(needsApi()){
                String name=API+api+".jar";
                try(var stream=get("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/"+api+"/"+name.substring(5))){
                    job.stage(active(root,API),name,apiHash,stream);
                }
                validate(job,"fabric-api",api);
            }
            return job;
        }catch(Exception ex){job.discard();throw ex;}
    }
    static void validate(ProfileUpdate job,String id,String version)throws IOException{
        try(var zip=new ZipFile(job.job.resolve(""+(job.changes.size()-1)).toFile());
            var in=zip.getInputStream(zip.getEntry("fabric.mod.json"))){
            var meta=JsonParser.parseReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if(!meta.get("id").getAsString().equals(id)||!meta.get("version").getAsString().equals(version))
                throw new IOException("Wrong mod or version");
            if(id.equals("crafttheages")&&(!meta.getAsJsonObject("depends").get("minecraft").getAsString().equals("26.3")
                ||meta.getAsJsonObject("entrypoints").keySet().stream().anyMatch(k->k.contains("gametest"))))
                throw new IOException("Incompatible JAR");
        }
    }
}
