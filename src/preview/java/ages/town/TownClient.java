package ages.town;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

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
        BlockModelRenderState toque;
        Polishing polish;
    }
    private static final class Polishing {
        final ItemStackRenderState cup=new ItemStackRenderState();
        final BlockModelRenderState cloth=new BlockModelRenderState(),stripe=new BlockModelRenderState();
        final float reach,lift,stroke,turn;
        final boolean tankard,plate;
        Polishing(float age,String item){
            tankard=item.equals(ages.Vessel.TANKARD.emptyId);
            plate=item.equals("empty_plate");
            float phase=Math.min(age,Resident.WIPE_TICKS-age);
            reach=ease(phase/8);
            lift=ease((phase-8)/10);
            float rub=ease((phase-14)/5);
            stroke=rub*(float)Math.sin(age*.41);
            turn=rub*(float)Math.cos(age*.41);
        }
        private static float ease(float t){
            t=Math.clamp(t,0f,1f);
            return t*t*(3-2*t);
        }
    }
    private static final class Person extends HumanoidModel<Appearance>{
        Person(EntityRendererProvider.Context ctx){super(ctx.bakeLayer(ModelLayers.PLAYER));}
        @Override public void setupAnim(Appearance state){
            super.setupAnim(state);
            if(state.carrying){
                leftArm.xRot=rightArm.xRot=-1.16f;
                rightArm.yRot=-.18f;
                leftArm.yRot=.18f;
            }else if(state.polish!=null){
                var p=state.polish;
                // Keep the cup hand steady while the other circles its rim.
                leftArm.setRotation(Mth.lerp(p.reach,leftArm.xRot,-1.17f-.27f*p.lift),(.13f+.09f*p.lift)*p.reach,0);
                rightArm.setRotation(Mth.lerp(p.reach,rightArm.xRot,-1.20f-.51f*p.lift-.09f*p.turn),
                    -(.22f+.15f*p.lift+.1f*p.stroke)*p.reach,0);
                head.xRot=Mth.lerp(p.reach,head.xRot,.61f-.11f*p.lift);
                head.yRot=Mth.lerp(p.reach,head.yRot,-.08f+.05f*p.stroke);
            }else if(state.isPassenger&&state.isUsingItem){
                var arm=state.mainArm==net.minecraft.world.entity.HumanoidArm.RIGHT?rightArm:leftArm;
                arm.xRot=-1.96f+0.14f*(float)Math.cos(state.ticksUsingItem*0.9);
                arm.yRot=arm==rightArm?-0.46f:0.46f;
            }
        }
    }
    // Render in model pixels so the towel can fold over the rim without
    // putting a second copy of the borrowed vessel in an equipment slot.
    private static final class BarTools extends RenderLayer<Appearance,HumanoidModel<Appearance>>{
        BarTools(Renderer renderer){super(renderer);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector out,int light,Appearance s,float yaw,float pitch){
            if(s.toque!=null&&!s.isInvisible){
                pose.pushPose();
                pose.rotateDegrees(Axis.YP,yaw);
                pose.rotateDegrees(Axis.XP,pitch);
                pose.scale(1/16f,1/16f,1/16f);
                // Fitted band and gathered crown follow the head as the cook works.
                fold(pose,out,light,s.toque,-4.55f,-9,-4.55f,9.1f,2.5f,9.1f);
                fold(pose,out,light,s.toque,-5,-11,-5,10,2.6f,10);
                for(int i=-2;i<=2;i++)
                    fold(pose,out,light,s.toque,2*i-.94f,-12+.22f*Math.abs(i),-5.1f,1.88f,3,10.2f);
                pose.popPose();
            }
            var p=s.polish;
            if(p==null||p.reach<1||s.isInvisible)return;
            pose.pushPose();
            pose.scale(1/16f,1/16f,1/16f);
            pose.pushPose();
            pose.translate(1.9f-.8f*p.lift,4.7f-1.8f*p.lift,-9.4f);
            pose.rotate(Axis.ZP,-.12f*p.lift);
            pose.rotate(Axis.YP,-.32f*p.stroke);
            pose.rotateDegrees(Axis.XP,180);
            if(p.plate){
                pose.translate(-1,1,-.4f);
                pose.rotate(Axis.XP,.75f);
                pose.scale(8.5f,8.5f,8.5f);
            }else pose.scale(13.6f,13.6f,13.6f);
            if(p.tankard)pose.translate(1/16f,0,0); // Offset the handle.
            p.cup.submit(pose,out,light,OverlayTexture.NO_OVERLAY,s.outlineColor);
            pose.popPose();

            // A short fold goes across the lip. The longer striped end hangs
            // in front of the knuckles and follows the wiping hand.
            pose.translate(-3.7f+1.45f*p.lift+.88f*p.stroke,2.45f-2.6f*p.lift-.46f*p.turn,-11.45f+.38f*p.turn);
            pose.rotate(Axis.ZP,.14f-.13f*p.stroke);
            fold(pose,out,light,p.cloth,-1.55f,-.46f,-.4f,3.85f,.95f,3.7f);
            fold(pose,out,light,p.cloth,-1.55f,.49f,-.4f,3.3f,4.65f,.7f);
            fold(pose,out,light,p.cloth,-1.9f,.1f,.3f,2.65f,4.35f,.62f);
            fold(pose,out,light,p.stripe,-1.55f,3.91f,-.43f,3.3f,.52f,.76f);
            pose.popPose();
        }
        private static void fold(PoseStack pose,SubmitNodeCollector out,int light,BlockModelRenderState material,
                                 float x,float y,float z,float width,float height,float depth){
            pose.pushPose();
            pose.translate(x,y,z);
            pose.scale(width,height,depth);
            material.submit(pose,out,light,OverlayTexture.NO_OVERLAY,0);
            pose.popPose();
        }
    }
    private static final class Renderer extends HumanoidMobRenderer<Resident,Appearance,HumanoidModel<Appearance>>{
        private static final BlockDisplayContext CONTEXT=BlockDisplayContext.create();
        private final BlockModelResolver blocks;
        private static final Identifier[][] SKINS=java.util.Arrays.stream(Resident.Trade.values())
            .map(role->java.util.stream.IntStream.range(0,Visitor.skinCount(role))
                .mapToObj(i->Identifier.fromNamespaceAndPath("crafttheages","textures/entity/resident/"+
                    role.name().toLowerCase(java.util.Locale.ROOT)+(i==0?"":"_"+i)+".png"))
                .toArray(Identifier[]::new)).toArray(Identifier[][]::new);
        Renderer(EntityRendererProvider.Context context){
            super(context,new Person(context),0.42f);
            blocks=context.getBlockModelResolver();
            addLayer(new BarTools(this));
        }
        @Override public Appearance createRenderState(){return new Appearance();}
        @Override public Identifier getTextureLocation(Appearance state){return state.texture;}
        @Override public void extractRenderState(Resident resident,Appearance state,float partialTick){
            super.extractRenderState(resident,state,partialTick);
            state.carrying=Dining.carrying(resident);
            state.polish=null;
            state.toque=null;
            if(InnStaff.cook(resident)&&!resident.isSleeping()){
                state.toque=new BlockModelRenderState();
                blocks.update(state.toque,Blocks.WOOL.white().defaultBlockState(),CONTEXT);
            }
            if(resident.wipingGlassware()&&!state.isPassenger&&!state.isUsingItem&&!resident.isSleeping()
                    &&resident.getMainHandItem().isEmpty()&&resident.getOffhandItem().isEmpty()){
                String vessel=resident.wipingVessel();
                var p=new Polishing(resident.wipeAge(partialTick),vessel);
                state.carrying=false;
                state.polish=p;
                if(p.reach>=1){
                    itemModelResolver.updateForLiving(p.cup,new ItemStack(ages.Ages.item(vessel)),ItemDisplayContext.NONE,resident);
                    blocks.update(p.cloth,Blocks.WOOL.white().defaultBlockState(),CONTEXT);
                    blocks.update(p.stripe,Blocks.WOOL.cyan().defaultBlockState(),CONTEXT);
                }
            }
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
