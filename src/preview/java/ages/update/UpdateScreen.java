package ages.update;

import ages.Ages;
import ages.Settings;
import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;

/** The update controls are available before joining a world, never during play. */
public final class UpdateScreen extends Screen {
    private static final Path ROOT=FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
    private static final Path OPT_OUT=ROOT.resolve("config/crafttheages-manual-updates");
    private static final System.Logger LOG=System.getLogger("crafttheages");
    private static final int GOLD=0xfff2ca79,PAPER=0xffffedcb,GREEN=0xffa4e1be;
    private static volatile Release release;
    private static volatile String checkMessage="Check for a new release";
    private static volatile boolean checking,checked,newer;
    private final Screen parent;
    private enum Page { HOME, SETTINGS, NOTES, LAN, HOST, JOIN, READY }
    private Page page=Page.HOME;
    private int x,y,w,day=Ages.CONFIG.dayMinutes(),night=Ages.CONFIG.nightMinutes();
    private EditBox ip,pair;
    private String message="";
    private PackShare share;
    private ProfileUpdate staged;
    private boolean busy,available;
    private String action;
    public static void register(){
        ClientLifecycleEvents.CLIENT_STARTED.register(PackSelection::started);
        ClientLoginNetworking.registerGlobalReceiver(VersionCheck.CHANNEL,
            (mc,listener,in,callbacks)->CompletableFuture.completedFuture(VersionCheck.packet()));
        ScreenEvents.AFTER_INIT.register((mc,screen,width,height)->{
            if(!(screen instanceof TitleScreen)||mc.level!=null)return;
            if(!checked&&!Files.exists(OPT_OUT)&&System.getProperty("fabric.client.gametest")==null)check();
            var button=Button.builder(Component.literal("Craft the Ages"),
                b->mc.gui.setScreen(new UpdateScreen(screen))).bounds(6,6,112,20).build();
            Screens.getWidgets(screen).add(button);
            ScreenEvents.afterTick(screen).register(s->{
                if(newer)button.setMessage(Component.literal("Craft the Ages ↑"));
            });
        });
    }
    private static synchronized void check(){
        if(checking)return;
        checked=true;checking=true;checkMessage="Checking GitHub...";
        Thread.ofVirtual().start(()->{
            try{
                var latest=Release.latest();
                newer=latest.available();release=latest;
                checkMessage=newer?"Available   "+latest.version():"You have the latest build";
            }catch(Exception e){
                newer=false;release=null;checkMessage="Check failed. You can still play.";
                LOG.log(System.Logger.Level.WARNING,"Release check",e);
            }finally{checking=false;}
        });
    }
    private UpdateScreen(Screen parent){
        super(Component.literal("Craft the Ages"));this.parent=parent;
        Path result=ROOT.resolve(ProfileUpdate.AREA+"/result");
        try{if(Files.exists(result))message=Files.readString(result).strip();}
        catch(IOException ignored){}
    }
    private void page(Page target){page=target;message="";rebuildWidgets();}
    private Button button(int left,int row,int width,String text,Runnable r){
        var b=Button.builder(Component.literal(text),ignore->r.run()).bounds(x+left,y+row,width,19).build();
        b.active=!busy;return addRenderableWidget(b);
    }
    private void half(int col,int row,String text,Runnable r){
        button(col*(w/2+2),row,w/2-2,text,r);
    }
    private void clock(boolean dayTime,int row){
        int initial=dayTime?day:night;
        addRenderableWidget(new AbstractSliderButton(x,y+row,w,20,Component.empty(),(initial-1)/239.0){
            {updateMessage();}
            int minutes(){return 1+(int)Math.round(value*239);}
            protected void updateMessage(){setMessage(Component.literal((dayTime?"Daylight    ":"Night    ")+minutes()+" min"));}
            protected void applyValue(){if(dayTime)day=minutes();else night=minutes();}
        });
    }
    private void save(){
        try{Settings.saveClock(day,night);page(Page.HOME);message="Clock saved for worlds you host.";}
        catch(Exception e){message="Could not save settings.";LOG.log(System.Logger.Level.WARNING,message,e);}
    }
    private void automatic(){
        try{
            if(Files.exists(OPT_OUT)){Files.delete(OPT_OUT);check();}
            else Files.createFile(OPT_OUT);
            rebuildWidgets();
        }catch(IOException e){message="Could not save update preference.";}
    }
    protected void init(){
        w=Math.min(344,width-36);x=(width-w)/2;y=(height-222)/2;
        available=newer;
        switch(page){
            case HOME -> {
                half(0,75,"Check for updates",()->{message="";check();});
                button(w/2+2,75,w/2-2,"Download update",()->{
                    var latest=release;
                    if(latest!=null)prepare("Release "+latest.version(),()->latest.download(ROOT));
                }).active=available&&!busy;
                half(0,98,"What's new",()->page(Page.NOTES));
                half(1,98,"Mod settings",()->page(Page.SETTINGS));
                button(0,121,w,"Sync packs over LAN",()->page(Page.LAN));
                button(0,144,w,"Restore last update",()->prepare("Restore backup",()->ProfileUpdate.restore(ROOT)))
                    .active=Files.isRegularFile(ROOT.resolve(ProfileUpdate.AREA+"/previous"))&&!busy;
            }
            case SETTINGS -> {
                clock(true,58);clock(false,81);
                button(0,106,w,"Reset clock to 20 + 20 minutes",()->{day=night=20;rebuildWidgets();});
                button(0,130,w,"Automatic release checks    "+(Files.exists(OPT_OUT)?"Off":"On"),this::automatic);
                button(0,153,w,"Save clock",this::save);
            }
            case LAN -> {
                button(0,113,w,"Share my packs for 10 minutes",()->{
                    try{share=PackShare.open(ROOT);page(Page.HOST);}
                    catch(IOException e){message="Could not start sharing. Check your LAN.";}
                });
                button(0,138,w,"Receive from the other computer",()->page(Page.JOIN));
            }
            case JOIN -> {
                ip=addRenderableWidget(new EditBox(font,x,y+65,w,19,Component.literal("LAN address")));
                ip.setHint(Component.literal("Host IPv4 address"));ip.setMaxLength(15);
                pair=addRenderableWidget(new EditBox(font,x,y+96,w,19,Component.literal("Pairing code")));
                pair.setHint(Component.literal("Pairing code"));pair.setMaxLength(22);
                button(0,133,w,"Compare and download",()->{
                    String host=ip.getValue().strip(),code=pair.getValue().strip();
                    prepare("Pack sync",()->PackShare.fetch(ROOT,host,code));
                });
            }
            case READY -> button(0,141,w,"Install and quit Minecraft",this::install);
            default -> {}
        }
        button(0,199,w,page==Page.HOME?"Done":page==Page.HOST?"Stop sharing":page==Page.READY?"Cancel":"Back",this::onClose);
    }
    private void prepare(String title,Callable<ProfileUpdate> task){
        busy=true;message="Checking files...";rebuildWidgets();
        Thread.ofVirtual().start(()->{
            try{
                var result=task.call();
                if(result.changes.isEmpty())result.discard();
                minecraft.execute(()->{
                    busy=false;
                    if(result.changes.isEmpty()){
                        message=result.enablePack?PackSelection.enableNow(minecraft):"All files already match.";
                        rebuildWidgets();return;
                    }
                    staged=result;action=title;page(Page.READY);
                });
            }catch(Exception e){
                LOG.log(System.Logger.Level.WARNING,"Update preparation",e);
                minecraft.execute(()->{busy=false;message="Check failed. No files were installed.";rebuildWidgets();});
            }
        });
    }
    private void install(){
        busy=true;message="Preparing to exit...";rebuildWidgets();
        Thread.ofVirtual().start(()->{
            try{staged.finishOnExit();minecraft.execute(()->minecraft.stop());}
            catch(Exception e){
                LOG.log(System.Logger.Level.WARNING,"Installation",e);
                minecraft.execute(()->{busy=false;page=Page.HOME;message="Could not start installation. Check the log.";rebuildWidgets();});
            }
        });
    }
    @Override public void tick(){
        if(page==Page.HOME&&available!=newer&&!busy)rebuildWidgets();
    }
    @Override public void removed(){if(share!=null)share.close();}
    @Override public void onClose(){
        if(busy)return;
        if(share!=null){share.close();share=null;}
        if(staged!=null){try{staged.discard();}catch(IOException ignored){}staged=null;}
        if(page==Page.HOME)minecraft.gui.setScreen(parent);
        else page(Page.HOME);
    }
    private void text(GuiGraphicsExtractor g,int row,String line,int color){
        g.text(font,font.plainSubstrByWidth(line,w),x,y+row,color,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        g.fill(x-10,y-7,x+w+10,y+226,0xfa152526);
        g.fill(x-10,y-7,x+w+10,y-5,0xffd7a25c);
        g.fill(x-5,y,x+w+5,y+24,0xff25453f);
        text(g,8,"CRAFT THE AGES    /    "+switch(page){
            case HOME -> "Fabric 26.3";case SETTINGS -> "Settings";case NOTES -> "What's new";case READY -> "Ready";
            default -> "LAN packs";},GOLD);
        switch(page){
            case HOME -> {
                text(g,35,"Installed    "+VersionCheck.VERSION,PAPER);
                text(g,52,checkMessage,newer?GREEN:GOLD);
            }
            case SETTINGS -> {
                text(g,31,"World clock    /    "+(day+night)+" minutes per cycle",GOLD);
                text(g,44,"Applies when this computer hosts.",PAPER);
            }
            case NOTES -> {
                var latest=release;
                text(g,37,latest==null?"Taverns and trade":latest.version(),GOLD);
                String notes=latest==null?"Sync packs over LAN to enable Craft The Ages automatically on the receiving computer. Your other resource packs and shader settings stay as you chose them.":latest.notes();
                int row=56;
                for(var line:font.split(Component.literal(notes),w)){
                    if(row>170)break;
                    g.text(font,line,x,y+row,PAPER,false);row+=12;
                }
            }
            case LAN -> {
                text(g,36,"Share only on a trusted home network.",GOLD);
                text(g,54,"Craft The Ages, Faithful 64x, S03 Prototype",PAPER);
                text(g,68,"and Complementary Unbound can transfer.",PAPER);
                text(g,87,"Only Craft The Ages turns on automatically.",GREEN);
            }
            case HOST -> {
                text(g,40,"Enter these on the receiving computer",GOLD);
                text(g,66,"Host address     "+share.address(),PAPER);
                text(g,87,"Pairing code     "+share.code,GREEN);
                text(g,117,share.status,PAPER);
                text(g,144,"Keep this page open. One transfer per code.",GOLD);
            }
            case JOIN -> {
                text(g,40,"Use the address and code from Share my packs.",PAPER);
                text(g,160,"Syncing Craft The Ages also enables it.",GOLD);
            }
            case READY -> {
                text(g,36,action,GOLD);
                text(g,54,staged.changes.size()+" verified file(s). Current files will be backed up.",PAPER);
                text(g,73,"The update completes after the game exits.",PAPER);
                text(g,87,"Wait a few seconds, then restart in Modrinth.",PAPER);
                var mod=staged.changes.stream().filter(c->c.newFile().startsWith(ProfileUpdate.CTA)).findFirst();
                if(mod.isPresent())text(g,110,mod.get().newFile().substring(5),GREEN);
                if(staged.enablePack)text(g,110,"Craft The Ages will turn on at startup.",GREEN);
            }
        }
        text(g,182,message,GOLD);
        super.extractRenderState(g,mx,my,partial);
    }
}
