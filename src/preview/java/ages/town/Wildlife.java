package ages.town;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

final class Wildlife {
    static final EntityType<Beast> DEER=species("deer",0.85f,1.6f,12,0.27,1);
    static final EntityType<Beast> BOAR=species("boar",0.95f,1,16,0.24,3);
    static final EntityType<Beast> BEAR=species("bear",1.35f,1.45f,32,0.23,5);
    static final AttachmentType<Integer> SEEN=AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath()
        .syncWith(net.minecraft.network.codec.ByteBufCodecs.INT,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:field_notes"));
    private static final AttachmentType<Long> RETURN=AttachmentRegistry.<Long>builder()
        .persistent(Codec.LONG).buildAndRegister(Identifier.parse("crafttheages:next_herd"));

    private static EntityType<Beast> species(String name,float width,float height,int health,double speed,int damage){
        var id=Identifier.parse("crafttheages:"+name);
        var type=EntityType.Builder.<Beast>of(Beast::new,MobCategory.CREATURE)
            .sized(width,height).eyeHeight(height*0.87f).clientTrackingRange(10).noLootTable()
            .build(ResourceKey.create(Registries.ENTITY_TYPE,id));
        Registry.register(BuiltInRegistries.ENTITY_TYPE,id,type);
        FabricDefaultAttributeRegistry.register(type,Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,speed)
            .add(Attributes.FOLLOW_RANGE,32).add(Attributes.MAX_HEALTH,health).add(Attributes.ATTACK_DAMAGE,damage));
        return type;
    }
    static void register(){
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%40==0)for(var p:w.players()){
                int before=p.getAttachedOrElse(SEEN,0);
                if(before==7||p.isSpectator())continue;
                int flags=before;
                for(var b:w.getEntitiesOfClass(Beast.class,p.getBoundingBox().inflate(24)))
                    if(p.hasLineOfSight(b))flags|=b.getType()==DEER?1:b.getType()==BOAR?2:4;
                if(flags!=before)p.setAttached(SEEN,flags);
            }
            if(w.getGameTime()%400!=0||!w.getGameRules().get(GameRules.SPAWN_MOBS)
                    ||Math.floorMod(w.getOverworldClockTime(),24000)>=12000)return;
            for(var player:w.players())if(!player.isSpectator())repopulate(w,player);
        });
    }
    private static BlockPos ground(ServerLevel w,BlockPos pos){
        if(!w.hasChunkAt(pos)||!w.getWorldBorder().isWithinBounds(pos))return null;
        var p=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
        var soil=w.getBlockState(p.below());
        if(!(soil.is(Blocks.GRASS_BLOCK)||soil.is(Blocks.PODZOL)||soil.is(Blocks.COARSE_DIRT))
            ||!w.getBlockState(p).isAir()||!w.getBlockState(p.above()).isAir()
            ||w.getNearestPlayer(p.getX(),p.getY(),p.getZ(),28,false)!=null||Town.find(w,p)!=null)return null;
        return p;
    }
    private static void repopulate(ServerLevel w,ServerPlayer player){
        var rng=w.getRandom();
        for(int i=0;i<5;i++){
            double theta=rng.nextDouble()*Math.PI*2;
            int r=36+rng.nextInt(30);
            var p=ground(w,player.blockPosition().offset((int)(r*Math.sin(theta)),0,(int)(r*Math.cos(theta))));
            if(p==null||Math.abs(p.getY()-player.getY())>32)continue;
            var biome=w.getBiome(p);
            boolean woods=biome.is(BiomeTags.IS_FOREST)||biome.is(BiomeTags.IS_TAIGA);
            if(!woods&&!biome.is(Biomes.PLAINS)&&!biome.is(Biomes.MEADOW)&&!biome.is(Biomes.SUNFLOWER_PLAINS))continue;
            var chunk=w.getChunkAt(p);
            if(chunk.getAttachedOrElse(RETURN,0L)>w.getGameTime())continue;
            var nearby=w.getEntitiesOfClass(Beast.class,new AABB(p).inflate(96,40,96));
            int limit=w.getAttachedOrElse(Council.HERDS,8);
            if(nearby.size()>=limit)return;
            var type=woods&&rng.nextInt(6)==0&&nearby.stream().noneMatch(e->e.getType()==BEAR)?BEAR:
                rng.nextInt(woods?2:4)==0?BOAR:DEER;
            int count=Math.min(limit-nearby.size(),type==BEAR?1:2+rng.nextInt(3));
            boolean added=false;
            for(int n=0;n<count;n++){
                var site=n==0?p:ground(w,p.offset(rng.nextInt(11)-5,0,rng.nextInt(11)-5));
                if(site==null)continue;
                var animal=type.create(w,EntitySpawnReason.NATURAL);
                if(animal==null)continue;
                // Keep these herds outside the natural spawn budget for ordinary livestock.
                animal.setPersistenceRequired();
                animal.snapTo(site.getX()+0.5,site.getY(),site.getZ()+0.5,rng.nextFloat()*360,0);
                if(w.noCollision(animal)&&w.isUnobstructed(animal)&&w.addFreshEntity(animal))added=true;
            }
            if(added){
                chunk.setAttached(RETURN,w.getGameTime()+24000);
                return;
            }
        }
    }
}
