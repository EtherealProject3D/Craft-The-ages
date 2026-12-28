package ages.town;

import ages.*;
import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static ages.town.Law.tell;
import static ages.Ages.item;

public final class Farm {
    static final AttachmentType<Map<String,Ledger>> FARMS=AttachmentRegistry.<Map<String,Ledger>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,Ledger.CODEC)).buildAndRegister(Identifier.parse("crafttheages:homesteads"));
    static final AttachmentType<Map<String,Integer>> SOIL=AttachmentRegistry.<Map<String,Integer>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,Codec.INT)).buildAndRegister(Identifier.parse("crafttheages:husbandry"));
    static int read(ServerLevel w,BlockPos pos,String key){
        return w.getChunkAt(pos).getAttachedOrElse(SOIL,Map.of()).getOrDefault(pos.asLong()+key,0);
    }
    static void write(ServerLevel w,BlockPos pos,String key,int amount){
        var chunk=w.getChunkAt(pos);
        var map=new HashMap<>(chunk.getAttachedOrElse(SOIL,Map.of()));
        if(amount==0)map.remove(pos.asLong()+key);else map.put(pos.asLong()+key,amount);
        chunk.setAttached(SOIL,Map.copyOf(map));
    }
    static Map<String,Ledger> all(ServerLevel w){return w.getAttachedOrElse(FARMS,Map.of());}
    static void save(ServerLevel w,String id,Ledger b){
        var entries=new HashMap<>(all(w));
        if(b==null)entries.remove(id);else entries.put(id,b);
        w.setAttached(FARMS,Map.copyOf(entries));
    }
    static BlockPos center(Ledger b){return BlockPos.of(Long.parseLong(b.claims().get("center")));}
    static boolean contains(Ledger b,BlockPos pos,int extra){
        var c=center(b);
        int radius=b.counts().get("radius")+extra;
        return Math.abs(pos.getX()-c.getX())<=radius&&Math.abs(pos.getZ()-c.getZ())<=radius&&Math.abs(pos.getY()-c.getY())<=16+extra;
    }
    static Ledger here(ServerLevel w,BlockPos pos){
        for(var b:all(w).values())if(contains(b,pos,0))return b;
        return null;
    }
    static boolean restricted(ServerPlayer p,BlockPos pos){return restricted(p,pos,true);}
    static boolean restricted(ServerPlayer p,BlockPos pos,boolean edit){
        if(p.level()!=p.level().getServer().overworld())return false;
        var b=here(p.level(),pos);
        if(b==null||HomeAccess.farm(b,p.getStringUUID()).permits(edit?HomeAccess.BUILD:HomeAccess.request(p.level(),pos)))return false;
        Commerce.message(p,"Private homestead · "+b.claims().get("name"));
        return true;
    }
    static boolean clear(ServerLevel w,String id,BlockPos center,int radius){
        var spawn=w.getRespawnData().pos();
        if(Math.abs(center.getX()-spawn.getX())<radius+24&&Math.abs(center.getZ()-spawn.getZ())<radius+24)return false;
        if(all(w).entrySet().stream().anyMatch(e->!e.getKey().equals(id)&&contains(e.getValue(),center,radius)))return false;
        for(int x=-radius;x<=radius;x+=8)for(int z=-radius;z<=radius;z+=8){
            var point=center.offset(x,0,z);
            if(!w.hasChunkAt(point)||!w.getWorldBorder().isWithinBounds(point)||Town.find(w,point)!=null)return false;
        }
        return true;
    }
    static int command(ServerPlayer p,String[] args){
        var w=p.level();
        String id=p.getStringUUID(),op=args.length>1?args[1]:"show",arg=args.length>2?args[2]:"";
        var pos=p.blockPosition();
        if(p.isSpectator()||Law.held(p))return 0;
        var b=all(w).get(id);
        if(op.equals("claim")){
            if(b!=null){tell(p,"One wilderness home per player.");return 0;}
            if(!clear(w,id,pos,16)){tell(p,"Choose open wilderness away from spawn, other farms and towns.");return 0;}
            b=new Ledger(Law.day(w),new HashMap<>(),new HashMap<>());
            b.claims().put("center",""+pos.asLong());
            b.claims().put("owner",id);
            b.claims().put("name",p.getGameProfile().name()+" Farm");
            b.counts().put("radius",16);
            save(w,id,b);
        }
        if(b==null){
            tell(p,"Claim a 33 × 33 wilderness home. Leave 40 blocks around world spawn.");
            Council.links(p,"Claim here=farm claim","Field guide=trail","Freight=freight");return 0;
        }
        var next=b.copy(b.day());
        var c=next.counts();var m=next.claims();
        var purse=new Purse(p);
        switch(op){
            case "name"->{
                String label=String.join(" ",Arrays.copyOfRange(args,2,args.length));
                if(label.isBlank()||label.length()>32){tell(p,"Use /ages farm name followed by up to 32 characters.");return 0;}
                m.put("name",label);
            }
            case "expand"->{
                int radius=c.get("radius")+8;
                if(radius>32||!clear(w,id,center(b),radius)||!purse.take(Items.OAK_PLANKS,32)){
                    tell(p,"Expansion needs 32 oak planks and open land. Maximum width 65.");return 0;}
                c.put("radius",radius);
            }
            case "field","pasture","orchard"->{
                if(!contains(b,pos,0)){tell(p,"Stand inside your farm.");return 0;}
                m.put(op,""+pos.asLong());
            }
            case "invite","helper","share"->{
                var guest=w.getServer().getPlayerList().getPlayerByName(arg);
                if(guest==null||guest==p){tell(p,"Name another online player.");return 0;}
                HomeAccess.grant(m,null,guest.getStringUUID(),guest.getGameProfile().name(),op.equals("share")?"guest":op);
                tell(guest,"Farm access · "+op+" at "+m.get("name")+" by "+p.getGameProfile().name());
            }
            case "revoke"->m.entrySet().removeIf(e->HomeAccess.farmGrant(e.getKey())&&e.getValue().equalsIgnoreCase(arg));
            case "hire"->{
                var town=Town.find(w,pos);
                if(town==null||!Bonds.clear(p,town)||!purse.take(Purse.GOLD,1)||c.getOrDefault("labour",0)>27){
                    tell(p,"Hire in town with one gold. Up to 30 harvests in advance.");return 0;}
                c.merge("labour",3,Integer::sum);m.put("origin",town.name);
            }
            case "collect"->{
                if(!contains(b,pos,0)){tell(p,"Return to your farm to collect.");return 0;}
                for(var crop:FarmGoods.CROPS){
                    if(!purse.give(item(crop),c.getOrDefault(crop,0))){tell(p,Purse.FULL);return 0;}
                    c.remove(crop);
                }
            }
            case "release"->{
                if(!arg.equals("confirm")){tell(p,"Collect goods first. Unused shifts are lost.");
                    Council.links(p,"Confirm release=farm release confirm");return 0;}
                if(FarmGoods.CROPS.stream().anyMatch(c::containsKey)){tell(p,"Collect all produce first.");return 0;}
                save(w,id,null);tell(p,"Homestead released.");return 1;
            }
            default->{}
        }
        if(!next.equals(b)){purse.commit();save(w,id,next);}
        tell(p,m.get("name")+" · "+center(b).toShortString()+" · radius "+c.get("radius")+" · "+c.getOrDefault("labour",0)+" harvests");
        for(String zone:List.of("field","pasture","orchard"))if(m.containsKey(zone))
            tell(p,zone+" · "+BlockPos.of(Long.parseLong(m.get(zone))).toShortString());
        for(String crop:FarmGoods.CROPS)if(c.containsKey(crop))tell(p,crop+" × "+c.get(crop));
        tell(p,"/ages farm name followed by a name. Mark a zone at your feet.");
        tell(p,"/ages farm invite Name for entry, helper Name for storage, beds and workstations, share Name for building and farm work.");
        tell(p,"/ages farm revoke Name removes a guest.");
        m.forEach((k,v)->{if(HomeAccess.farmGrant(k))tell(p,(k.startsWith("guest.")?"share":k.split("[.]")[0])+" · "+v);});
        Council.links(p,"Field=farm field","Pasture=farm pasture","Orchard=farm orchard","Collect=farm collect");
        Council.links(p,"Hire 3 for 1 gold=farm hire","Expand 32 oak planks=farm expand","Release=farm release");
        return 1;
    }
    static boolean zone(Ledger home,String zone,BlockPos pos){
        if(home==null||!home.claims().containsKey(zone))return false;
        return BlockPos.of(Long.parseLong(home.claims().get(zone))).distSqr(pos)<=64;
    }
    public static int growth(ServerLevel w,BlockPos pos,String crop){
        var soil=w.getBlockState(pos.below());
        boolean watered=soil.hasProperty(BlockStateProperties.MOISTURE)&&soil.getValue(BlockStateProperties.MOISTURE)>0;
        int season=Frontier.season(w);
        if(season==3&&!Frontier.covered(w,pos))return 0;
        float temp=w.getBiome(pos).value().getBaseTemperature();
        boolean warm=crop.equals("grapes")||crop.equals("hops")||crop.equals("onion");
        int chance=watered?3:8;
        if(warm&&temp<.6f||!warm&&temp>1)chance+=3;
        if(read(w,pos.below(),"fertile")>0)chance--;
        if(season==1&&warm)chance--;
        if(Frontier.drought(w)&&!watered)chance+=5;
        return Math.max(1,chance);
    }
    static int harvest(ServerLevel w,BlockPos pos,FarmGoods.Plant plant){
        var soil=pos.below();
        int previous=read(w,soil,"last"),current=FarmGoods.CROPS.indexOf(plant.species)+1;
        int fertile=read(w,soil,"fertile");
        int count=2;
        if(fertile>0){count++;write(w,soil,"fertile",fertile-1);}
        if(previous>0&&previous!=current)count++;
        if(Frontier.season(w)==2)count++;
        write(w,soil,"last",current);
        w.setBlock(pos,plant.getStateForAge(0),3);
        return count;
    }
    static void tend(ServerLevel w,String id,Ledger b){
        if(b.day()>=Law.day(w)||!b.claims().containsKey("field")||b.counts().getOrDefault("labour",0)==0)return;
        var field=BlockPos.of(Long.parseLong(b.claims().get("field")));
        if(!w.hasChunkAt(field))return;
        var next=b.copy(Law.day(w));
        int done=0;
        for(var pos:BlockPos.betweenClosed(field.offset(-4,-1,-4),field.offset(4,1,4))){
            if(!contains(b,pos,0)||!w.hasChunkAt(pos))continue;
            var s=w.getBlockState(pos);
            if(s.getBlock() instanceof FarmGoods.Plant crop&&crop.isMaxAge(s)&&next.counts().getOrDefault(crop.species,0)<=123){
                next.counts().merge(crop.species,harvest(w,pos,crop),Integer::sum);
                if(++done==8)break;
            }
        }
        if(done>0){next.counts().merge("labour",-1,Integer::sum);save(w,id,next);}
    }
    static void register(){
        Kitchen.register();
        Husbandry.register();
        PlayerBlockBreakEvents.AFTER.register((level,p,pos,state,be)->{
            if(!(level instanceof ServerLevel w)||p.preventsBlockDrops())return;
            if((state.is(Blocks.SHORT_GRASS)||state.is(Blocks.TALL_GRASS))&&w.getRandom().nextInt(5)==0)
                Block.popResource(w,pos,new ItemStack(item(FarmGoods.CROPS.get(w.getRandom().nextInt(8))+"_seeds")));
            if(FarmGoods.STATIONS.containsKey(state.getBlock()))write(w,pos,"supply",0);
            if(ages.forest.Forest.orchardTree(state))write(w,pos,"graft",0);
            if(state.is(Blocks.FARMLAND)){write(w,pos,"last",0);write(w,pos,"fertile",0);}
        });
        UseBlockCallback.EVENT.register((user,level,hand,hit)->{
            if(!(user instanceof ServerPlayer p)||hand!=InteractionHand.MAIN_HAND||p.isSpectator())return InteractionResult.PASS;
            var w=p.level();
            if(w!=w.getServer().overworld())return InteractionResult.PASS;
            var pos=hit.getBlockPos();
            var state=w.getBlockState(pos);
            var stack=p.getMainHandItem();
            var station=FarmGoods.STATIONS.get(state.getBlock());
            if(station!=null&&!p.isSecondaryUseActive()){
                if(Commerce.denied(p,pos))return InteractionResult.FAIL;
                Kitchen.use(p,pos,station);
                return InteractionResult.SUCCESS;
            }
            if(state.getBlock() instanceof FarmGoods.Plant plant&&plant.isMaxAge(state)&&stack.isEmpty()){
                if(Commerce.denied(p,pos))return InteractionResult.FAIL;
                Block.popResource(w,pos,new ItemStack(item(plant.species),harvest(w,pos,plant)));
                return InteractionResult.SUCCESS;
            }
            if(state.is(Blocks.FARMLAND)&&stack.is(item("compost"))){
                if(Commerce.denied(p,pos))return InteractionResult.FAIL;
                write(w,pos,"fertile",3);
                if(!p.isCreative())stack.shrink(1);
                Commerce.message(p,"Composted · three harvests");
                return InteractionResult.SUCCESS;
            }
            if(stack.is(item("watering_can"))&&(state.is(Blocks.WATER)||state.is(Blocks.WATER_CAULDRON)||w.getBlockState(pos.above()).is(Blocks.WATER))){
                p.setItemInHand(hand,new ItemStack(item("filled_watering_can")));
                return InteractionResult.SUCCESS;
            }
            if(stack.is(item("filled_watering_can"))){
                int wet=0;
                if(state.getBlock() instanceof CropBlock)pos=pos.below();
                for(var soil:BlockPos.betweenClosed(pos.offset(-2,0,-2),pos.offset(2,0,2))){
                    if(!w.hasChunkAt(soil))continue;
                    var s=w.getBlockState(soil);
                    if(!s.is(Blocks.FARMLAND)||Commerce.denied(p,soil))continue;
                    w.setBlock(soil,s.setValue(BlockStateProperties.MOISTURE,7),2);
                    wet++;
                }
                if(wet>0)p.setItemInHand(hand,new ItemStack(item("watering_can")));
                return InteractionResult.SUCCESS;
            }
            if(ages.forest.Forest.orchardTree(state)&&zone(here(w,pos),"orchard",pos)){
                if(Commerce.denied(p,pos))return InteractionResult.FAIL;
                if(stack.is(Items.APPLE)&&read(w,pos,"graft")==0){
                    write(w,pos,"graft",(int)Law.day(w)+1);
                    if(!p.isCreative())stack.shrink(1);
                    tell(p,"Grafted. Check back in two days.");
                    return InteractionResult.SUCCESS;
                }
                if(stack.isEmpty()&&read(w,pos,"graft")>0){
                    if(Frontier.season(w)!=3&&Law.day(w)+1-read(w,pos,"graft")>=2){
                        Block.popResource(w,pos,new ItemStack(Items.APPLE,3));
                        write(w,pos,"graft",(int)Law.day(w)+1);
                    }else tell(p,"No ripe fruit today.");
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%400==0)all(w).forEach((id,b)->tend(w,id,b));
        });
    }
}
