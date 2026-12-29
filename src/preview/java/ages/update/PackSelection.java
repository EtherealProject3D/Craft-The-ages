package ages.update;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.PackRepository;
import static ages.update.ProfileUpdate.*;

/** Local Minecraft preferences. No options file is exchanged with the other player. */
public final class PackSelection {
    private static final System.Logger LOG=System.getLogger("crafttheages");
    private static final String ID="file/"+Path.of(SHARED).getFileName();
    private static final String OLD="file/"+Path.of(TAVERN).getFileName();
    private static Path pending;
    private static boolean save;

    private static boolean compatible(PackRepository repo){
        var pack=repo.getPack(ID);
        return pack!=null&&pack.getCompatibility().isCompatible();
    }
    // Keep the existing position in the stack, including other players' overrides.
    private static void select(List<String> ids){
        int before=ids.indexOf(OLD);
        if(!ids.contains(ID)){
            if(before<0)ids.add(ID);
            else ids.set(before,ID);
        }
        ids.removeIf(OLD::equals);
    }
    /** Called before vanilla discards missing pack IDs and opens the initial resources. */
    public static void onLoad(Options options,PackRepository repo){
        Path root=FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        try{
            if(migratePack(root))repo.reload();
        }catch(IOException e){LOG.log(System.Logger.Level.WARNING,"Could not rename the tavern pack",e);}
        try{
            pending=pendingPack(root);
        }catch(IOException e){LOG.log(System.Logger.Level.WARNING,"Could not check pack sync",e);}
        boolean renamed=options.resourcePacks.contains(OLD)&&!repo.isAvailable(OLD);
        if((pending!=null||renamed)&&compatible(repo)){
            select(options.resourcePacks);
            options.incompatibleResourcePacks.removeIf(OLD::equals);
            save=true;
        }
    }
    static void started(Minecraft mc){
        if(save)mc.options.save();
        if(pending==null)return;
        String status=mc.getResourcePackRepository().getSelectedIds().contains(ID)
            ?"Craft The Ages enabled.":"Could not enable Craft The Ages. Check Resource Packs.";
        try{
            Files.deleteIfExists(pending);
            Files.writeString(mc.gameDirectory.toPath().resolve(AREA+"/result"),status);
        }catch(IOException e){LOG.log(System.Logger.Level.WARNING,"Could not finish pack activation",e);}
    }
    /** A matching transfer has no install job or restart, so use the pack screen's save and reload path. */
    static String enableNow(Minecraft mc){
        var repo=mc.getResourcePackRepository();
        repo.reload();
        if(!compatible(repo))return "Check Craft The Ages in Resource Packs.";
        var ids=new ArrayList<>(repo.getSelectedIds());
        if(ids.contains(ID)&&!ids.contains(OLD))return "Files match. Craft The Ages is enabled.";
        select(ids);
        repo.setSelected(ids);
        mc.options.updateResourcePacks(repo);
        return "Files match. Enabling Craft The Ages.";
    }
    /** A LAN update can change the contents of a pack that's already selected. */
    static CompletableFuture<Void> activate(Minecraft mc,LanAssetInstall.Result result)throws IOException{
        var repo=mc.getResourcePackRepository();
        boolean select=result.shared()&&!repo.getSelectedIds().contains(ID);
        if(result.changed()==0&&!select)return CompletableFuture.completedFuture(null);
        repo.reload();
        if(result.shared()&&!compatible(repo))throw new IOException("Craft The Ages pack unavailable");
        if(select){
            var ids=new ArrayList<>(repo.getSelectedIds());
            select(ids);
            repo.setSelected(ids);
            select(mc.options.resourcePacks);
            mc.options.incompatibleResourcePacks.removeIf(OLD::equals);
            mc.options.save();
        }
        if(select||result.sharedChanged()||result.stoneChanged()&&repo.getSelectedIds().contains("file/S03 Prototype"))
            return mc.reloadResourcePacks();
        return CompletableFuture.completedFuture(null);
    }
    private PackSelection(){}
}
