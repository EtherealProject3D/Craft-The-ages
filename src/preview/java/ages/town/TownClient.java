package ages.town;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public final class TownClient implements ClientModInitializer {
    // Publish a selectable preset once. Never replace a player-edited copy.
    private static void offerRealms(){
        var loader=net.fabricmc.loader.api.FabricLoader.getInstance();
        if(!loader.isModLoaded("reterraforged"))return;
        var path=loader.getConfigDir().resolve("reterraforged/presets/Medieval Realms.json");
        try(var in=TownClient.class.getResourceAsStream("/medieval-realms.json")){
            java.nio.file.Files.createDirectories(path.getParent());
            java.nio.file.Files.copy(in,path);
        }catch(java.nio.file.FileAlreadyExistsException existing){
            // Owned by the player.
        }catch(java.io.IOException failure){
            System.getLogger("crafttheages").log(System.Logger.Level.WARNING,"Cannot offer Medieval Realms",failure);
        }
    }
    @Override public void onInitializeClient(){
        offerRealms();
        BuilderBar.register();
        TavernMusic.register();
        SignboardRenderer.register();
        GameScreen.register();
        GuestLedgerScreen.register();
        DiningScreen.register();
        ages.update.UpdateScreen.register();
        ages.TavernVolume.clock=parent->net.minecraft.client.Minecraft.getInstance().gui.setScreen(new ClockScreen(parent));
        SentencePose.register();
        ages.forest.ForestClient.register();
        ages.forest.FallRenderer.register();
        net.minecraft.client.gui.screens.MenuScreens.register(TownPreview.MARKET,TradeScreen::new);
        ages.JournalClient.supplements.add((player,pages)->{
            if(player.getInventory().getNonEquipmentItems().stream().anyMatch(stack->stack.is(ages.Ages.item("field_guide")))){
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Homesteading\n\n/ages farm claim\nChoose open land. Mark a field, orchard or pasture at your feet. Grow seeds from grass. Harvest ripe plants by hand. Rotate crops for a bonus."));
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Life outdoors\n\n/ages trail\nRead nearby tracks. Winter stops outdoor crops. Take a blanket or light a fire to keep warm. Feed pasture animals grain when grass freezes."));
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Wagon journeys\n\n/ages freight\nUse a kit on your own horse. Load market goods. Sneak empty-handed to unload. Visit two markets for orders or escort a traveling trader."));
            }
            if(ages.CommerceAccess.discovered(player,1)){
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Woodland notes\\n\\nUse a flint hatchet on slender limbs and outer tips. Branches grow back in daylight if the trunk is intact. Two branches make four planks. Save three more for a campfire."));
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Working wood\\n\\nFace a clear lane. Chop the base. Copper cuts softwoods, bronze adds hardwoods, iron handles the widest trunks. Chop fallen sections before rot sets in. Placed logs stay square."));
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Chopping block\n\nTwo branches above two planks. Hold wood with an axe in your off hand. Use the block for three planks per branch or six per log. Sneak to switch a log between round and square."));
            }
            int seen=player.getAttachedOrElse(Wildlife.SEEN,0);
            if((seen&1)!=0)pages.add(net.minecraft.network.chat.Component.literal(
                "Field notes · Deer\n\nHold wheat to avoid startling deer. Feed a pair for a fawn.\n\nAt a bench, put a knife and a carcass at opposite ends of one row. Cook the game and save five hides for a tent."));
            if((seen&2)!=0)pages.add(net.minecraft.network.chat.Component.literal(
                "Field notes · Boar\n\nFeed a nearby pair carrots to breed them. A boar provides pork and pig hide. A butcher buys both."));
            if((seen&4)!=0)pages.add(net.minecraft.network.chat.Component.literal(
                "Field notes · Bear\n\nA scatter of deer may mean a bear is near. These solitary animals hunt in woodland. Give them room. Tanners buy wild hides."));
            var proof=player.getAttached(Bandit.PROOF);
            if(proof!=null)pages.add(net.minecraft.network.chat.Component.literal(
                "Camp capture\n\n"+proof+" detained.\n\nVisit a guard or open Law & bounties at the market board. Report your capture for 12 nickel. One bounty payment per town per day."));
            if(!player.getAttachedOrElse(Commerce.NOTES,java.util.List.of()).isEmpty())
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Town circular\n\nOpen chat and type /ages for a clickable menu.\n\nGuild · paid work\nWorks · project funding\nMap · town bearings\nAccess · land & partners\nCourt · local charges"));
            if(ages.CommerceAccess.discovered(player,19)){
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Frontier smithing\n\nUpgrade template\nD S D\nD N D\nD D D\n\nD diamond\nS tool steel ingot\nN netherrack\n\nUse at a smithing table with diamond gear and netherite."));
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Brewing supplies\n\nBlaze rod\n· G M\n· S Q\nM G ·\nG glowstone dust\nM magma block\nS tool steel ingot\nQ quartz\n\nNether wart\nCrimson fungi either side of magma over soul sand."));
                pages.add(net.minecraft.network.chat.Component.literal(
                    "Beyond the market\n\nEnder pearl\n· A ·\nG Q G\n· A ·\nA amethyst shard\nG gold ingot\nQ quartz\n\nEcho shard\nSurround sculk with four amethyst shards in a cross."));
            }
            for(String entry:player.getAttachedOrElse(Bonds.notes,java.util.List.of()))
                pages.add(net.minecraft.network.chat.Component.literal("People I know\n"+entry));
            for(String entry:player.getAttachedOrElse(Law.NOTICES,java.util.List.of()))
                pages.add(net.minecraft.network.chat.Component.literal(entry));
            for(String entry:player.getAttachedOrElse(Commerce.NOTES,java.util.List.of()))
                pages.add(net.minecraft.network.chat.Component.literal(entry));
        });
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementBefore(
            net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.HOTBAR,
            Identifier.parse("crafttheages:town_clock"),(g,tick)->{
                var mc=net.minecraft.client.Minecraft.getInstance();
                if(mc.level==null||mc.player==null||mc.gui.screen()!=null)return;
                int minutes=Math.floorMod(mc.level.getOverworldClockTime()+6000,24000)*60/1000;
                String clock=String.format(java.util.Locale.ROOT,"%02d:%02d",minutes/60,minutes%60);
                int x=(g.guiWidth()-mc.font.width(clock))/2;
                int top=net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voxelmap")?23:3;
                g.fill(x-5,top,x+mc.font.width(clock)+5,top+13,0x990e211e);
                g.text(mc.font,clock,x,top+3,0xffffde98,true);
            });
        for(var type:java.util.List.of(Wildlife.DEER,Wildlife.BOAR,Wildlife.BEAR))
            EntityRendererRegistry.register(type,c->new WildRenderer(c,type));
        EntityRendererRegistry.register(TownPreview.SEAT,NoopRenderer::new);
        EntityRendererRegistry.register(TownPreview.VISITOR,Renderer::new);
        EntityRendererRegistry.register(Wagon.TYPE,WagonRenderer::new);
        EntityRendererRegistry.register(MillRotor.TYPE,MillRenderer::new);
        EntityRendererRegistry.register(Peddler.TYPE,Renderer::new);
        EntityRendererRegistry.register(Bandit.TYPE,Renderer::new);
        EntityRendererRegistry.register(TownPreview.AGENT,Renderer::new);
        EntityRendererRegistry.register(TownPreview.RESIDENT,Renderer::new);
    }

    private static final class Appearance extends HumanoidRenderState {
        Identifier texture;
        boolean carrying;
    }
    private static final class Person extends HumanoidModel<Appearance>{
        Person(EntityRendererProvider.Context ctx){super(ctx.bakeLayer(ModelLayers.PLAYER));}
        @Override public void setupAnim(Appearance state){
            super.setupAnim(state);
            if(state.carrying){
                leftArm.xRot=rightArm.xRot=-1.16f;
                rightArm.yRot=-.18f;
                leftArm.yRot=.18f;
            }else if(state.isPassenger&&state.isUsingItem){
                var arm=state.mainArm==net.minecraft.world.entity.HumanoidArm.RIGHT?rightArm:leftArm;
                arm.xRot=-1.96f+0.14f*(float)Math.cos(state.ticksUsingItem*0.9);
                arm.yRot=arm==rightArm?-0.46f:0.46f;
            }
        }
    }
    private static final class Renderer extends HumanoidMobRenderer<Resident,Appearance,HumanoidModel<Appearance>>{
        private static final Identifier[][] SKINS=java.util.Arrays.stream(Resident.Trade.values())
            .map(role->java.util.stream.IntStream.range(0,Visitor.skinCount(role))
                .mapToObj(i->Identifier.fromNamespaceAndPath("crafttheages","textures/entity/resident/"+
                    role.name().toLowerCase(java.util.Locale.ROOT)+(i==0?"":"_"+i)+".png"))
                .toArray(Identifier[]::new)).toArray(Identifier[][]::new);
        Renderer(EntityRendererProvider.Context context){
            super(context,new Person(context),0.42f);
        }
        @Override public Appearance createRenderState(){return new Appearance();}
        @Override public Identifier getTextureLocation(Appearance state){return state.texture;}
        @Override public void extractRenderState(Resident resident,Appearance state,float partialTick){
            super.extractRenderState(resident,state,partialTick);
            state.carrying=Dining.carrying(resident);
            if(Seat.mount(resident.getVehicle())){
                float facing=resident.getVehicle().getYRot();
                float look=net.minecraft.util.Mth.wrapDegrees(state.bodyRot+state.yRot-facing);
                state.bodyRot=facing;
                state.yRot=Math.clamp(look,-55f,55f);
            }
            var choices=SKINS[resident.trade().ordinal()];
            state.texture=choices[Math.floorMod(resident.appearance(),choices.length)];
        }
    }
}
