package ages.town;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

final class Peddler extends Resident {
    static final Identifier ID=Identifier.parse("crafttheages:peddler");
    static final EntityType<Peddler> TYPE=EntityType.Builder.of(Peddler::new,MobCategory.MISC)
        .sized(.6f,1.8f).noSave().noLootTable().build(ResourceKey.create(Registries.ENTITY_TYPE,ID));
    boolean north;
    private String escort="";
    private int steps;
    private net.minecraft.core.BlockPos checkpoint;
    private boolean paid;
    int escort(ServerPlayer p){
        if(paid||!escort.isEmpty()&&!escort.equals(p.getStringUUID())){Law.tell(p,"Escort already assigned.");return 0;}
        if(escort.isEmpty()){escort=p.getStringUUID();checkpoint=blockPosition();}
        if(steps>=6){
            var bag=new Purse(p);
            if(!bag.earn(12)){Law.tell(p,Purse.FULL);return 0;}
            bag.commit();paid=true;Law.tell(p,"Safe passage · 12 nickel.");return 1;
        }
        Law.tell(p,"Walk beside me for six stages · "+steps+"/6. Ask again on arrival.");return 1;
    }
    private int stock=6,step=-1;
    Peddler(EntityType<? extends Peddler> type,Level level){
        super(type,level);
        uniform(Trade.PEDDLER);
        setCustomName(Component.literal("Traveling merchant · 8 nickel per loaf"));
        setCustomNameVisible(true);
    }
    static void register(){
        Registry.register(BuiltInRegistries.ENTITY_TYPE,ID,TYPE);
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            Mob.createMobAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,.24));
    }
    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(tickCount==10)Haul.attach(w,this,"");
        if(tickCount%80!=0)return;
        advanceEscort(w);
        travel(w);
    }
    void advanceEscort(ServerLevel w){
        if(checkpoint!=null&&!paid&&steps<6){
            var guide=w.players().stream().filter(p->p.getStringUUID().equals(escort)&&!p.isSpectator()&&distanceToSqr(p)<196).findFirst();
            if(guide.isPresent()&&checkpoint.distSqr(blockPosition())>=9){
                steps++;
                Commerce.message(guide.get(),steps==6?"Escort complete · /ages freight escort":"Road escort "+steps+"/6");
            }
            checkpoint=blockPosition();
        }
    }
    private void travel(ServerLevel w){
        if(tickCount>4800||Math.floorMod(w.getOverworldClockTime(),24000)>12000){discard();return;}
        int a=north?getBlockZ():getBlockX();
        for(int attempt=0;attempt<2;attempt++,step=-step){
            int d=Roads.bend(a+step*6)-Roads.bend(a);
            var next=blockPosition().offset(north?d:step*6,0,north?step*6:d);
            if(!w.hasChunkAt(next))continue;
            var target=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,next);
            if(Math.abs(target.getY()-getBlockY())>3||!w.getFluidState(target.below()).isEmpty())continue;
            var path=getNavigation().createPath(target,0);
            if(path!=null&&path.canReach()&&getNavigation().moveTo(path,.82))return;
        }
        getNavigation().stop();
    }
    @Override protected InteractionResult mobInteract(Player user,InteractionHand hand){
        if(user instanceof ServerPlayer p&&hand==InteractionHand.MAIN_HAND&&!Law.held(p)&&!p.isSpectator()){
            if(p.isSecondaryUseActive()){Roads.atlas(p);return InteractionResult.SUCCESS;}
            var purse=new Purse(p);
            if(stock<=0)Law.tell(p,"Sold out.");
            else if(purse.pay(8)!=null||!purse.give(Items.BREAD,1))Law.tell(p,"A loaf costs 8 nickel. Leave room for change.");
            else{purse.commit();stock--;Law.tell(p,"Bread bought for 8 nickel. Sneak and interact for directions.");}
        }
        return InteractionResult.SUCCESS;
    }
}
