package ages.town;

import ages.Ages;
import ages.Decor;
import ages.KitchenBlocks;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** One kitchen ticket owns a pass. Only collection transfers its plates to the server. */
final class InnCooking {
    private InnCooking(){}
    private static final Map<ServerLevel,Map<BlockPos,Ticket>> orders=new WeakHashMap<>();
    private static final Set<String> dishes=Set.of("bread","cheese","smoked_meat","cooked_beef",
        "cooked_porkchop","baked_potato","cooked_cod");
    private enum Step { PAN, PREP, HEAT, FETCH, PLATE, RETURN, READY }
    private record Post(BlockPos block,BlockPos stand){
        boolean overlaps(Post other){return block.equals(other.block)||stand.equals(other.stand);}
        boolean intact(ServerLevel w,String id){
            if(!w.hasChunkAt(block)||!w.hasChunkAt(stand))return false;
            var state=w.getBlockState(block);
            return Decor.id(state).equals(id)&&block.atY(stand.getY())
                .relative(state.getValue(HORIZONTAL_FACING)).equals(stand);
        }
    }
    private record Bench(Post prep,Post rack,Post oven){
        boolean uses(Post p){
            return prep.overlaps(p)||rack.overlaps(p)||oven.overlaps(p);
        }
        boolean intact(ServerLevel w){
            return prep.intact(w,"kitchen_prep_counter")&&rack.intact(w,"copper_pan_rack")
                &&oven.intact(w,"stone_hearth_oven");
        }
    }

    static final class Ticket {
        private final Town town;
        private final Plan.Lot lot;
        private final Post pass;
        private final List<String> keys;
        private final List<InnPlates.Source> sources;
        private boolean fetched;
        private final List<Display.ItemDisplay> meals=new ArrayList<>();
        private final long expires;
        private Bench bench;
        private Resident cook;
        private Step step=Step.PAN;
        private long lastTick;
        private int progress,plates;
        private Ticket(Town town,Plan.Lot lot,Post pass,List<String> keys,List<InnPlates.Source> sources,long expires){
            this.sources=sources;
            this.town=town;this.lot=lot;this.pass=pass;this.keys=List.copyOf(keys);this.expires=expires;
        }
        private void next(Step step){this.step=step;progress=0;}
        // Bread and potatoes can be prepared between orders. These short
        // batches never reserve crockery or produce sellable food.
        private boolean batch(){return sources.isEmpty();}
        private int taken(){return plates+(fetched?1:0);}
        private boolean stocked(ServerLevel w){
            for(int i=taken();i<sources.size();i++){
                var pos=sources.get(i).shelf();
                if(!w.hasChunkAt(pos)||KitchenBlocks.plates(w.getBlockState(pos))<reserved(w,pos))return false;
            }
            return true;
        }
        private boolean intact(ServerLevel w){
            return w.getGameTime()<expires&&pass.intact(w,"kitchen_serving_counter")
                &&w.getBlockState(pass.block.above()).isAir()
                &&stocked(w)
                &&(cook==null||cook.isAlive()&&w.getGameTime()-lastTick<40&&bench.intact(w))
                &&meals.stream().allMatch(Entity::isAlive);
        }
    }

    static void register(){
        ServerTickEvents.END_LEVEL_TICK.register(w->{
            var queue=orders.get(w);
            if(queue==null||queue.isEmpty())return;
            // Release stock while the chunk is still loaded, before it leaves simulation.
            for(var job:List.copyOf(queue.values()))
                if(!w.isPositionEntityTicking(job.pass.block)||!job.intact(w))cancel(w,job);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            for(var w:server.getAllLevels()){
                var queue=orders.get(w);
                if(queue!=null)for(var job:List.copyOf(queue.values()))cancel(w,job);
                orders.remove(w);
            }
        });
    }
    static int reserved(ServerLevel w,BlockPos shelf){
        int count=0;
        for(var ticket:orders.getOrDefault(w,Map.of()).values())
            for(int i=ticket.taken();i<ticket.sources.size();i++)
                if(ticket.sources.get(i).shelf().equals(shelf))count++;
        return count;
    }

    static Ticket request(ServerLevel w,Town town,BlockPos pass,List<String> keys){
        if(pass==null||keys.isEmpty()||keys.size()>4||!dishes.containsAll(keys)||!w.hasChunkAt(pass)
                ||!Hours.kitchen(w))return null;
        var site=town.premises.stream().filter(s->s.role()==Resident.Trade.INNKEEPER
            &&pass.getY()==s.lot().y()+1&&s.covers(town,pass)).findFirst().orElse(null);
        if(site==null)return null;
        var state=w.getBlockState(pass);
        if(!Decor.id(state).equals("kitchen_serving_counter")||!w.getBlockState(pass.above()).isAir())return null;
        var queue=orders.computeIfAbsent(w,k->new LinkedHashMap<>());
        var post=new Post(pass.immutable(),pass.relative(state.getValue(HORIZONTAL_FACING)));
        // Give a guest immediate priority over background work.
        for(var current:List.copyOf(queue.values()))
            if(current.batch()&&current.town.id.equals(town.id))cancel(w,current);
        if(queue.containsKey(pass))return null;
        var sources=InnPlates.plan(w,new BarLayout(w,town,site.lot()),pass,keys.size());
        if(sources==null)return null;
        var ticket=new Ticket(town,site.lot(),post,keys,sources,w.getGameTime()+900);
        return queue.putIfAbsent(post.block,ticket)==null?ticket:null;
    }
    static boolean active(ServerLevel w,Ticket job){
        return job!=null&&orders.getOrDefault(w,Map.of()).get(job.pass.block)==job;
    }
    static boolean ready(ServerLevel w,Ticket job){
        return active(w,job)&&job.step==Step.READY&&job.intact(w);
    }
    static void collect(ServerLevel w,Ticket job){
        if(ready(w,job))finish(w,job,false);
    }
    static void cancel(ServerLevel w,Ticket job){
        if(active(w,job))finish(w,job,true);
    }
    private static void finish(ServerLevel w,Ticket job,boolean refund){
        var pass=job.pass.block;
        orders.get(w).remove(pass);
        release(w,job);
        for(var meal:job.meals)meal.discard();
        if(refund)for(int i=0;i<job.taken();i++){
            var shelf=job.sources.get(i).shelf();
            if(w.hasChunkAt(shelf)&&KitchenBlocks.returnPlate(w,shelf))continue;
            if(w.hasChunkAt(pass))Block.popResource(w,pass,new ItemStack(Ages.item("empty_plate")));
        }
    }
    private static void release(ServerLevel w,Ticket job){
        var r=job.cook;
        if(r==null)return;
        var b=job.bench;
        if(job.step==Step.PREP&&w.hasChunkAt(b.prep.block))KitchenBlocks.prep(w,b.prep.block,"");
        if(job.step==Step.HEAT&&w.hasChunkAt(b.oven.block))KitchenBlocks.bake(w,b.oven.block,"");
        if(job.step!=Step.PAN){
            if(w.hasChunkAt(b.rack.block))KitchenBlocks.pan(w,b.rack.block,true);
            if(r.getMainHandItem().is(KitchenBlocks.panItem().getItem()))
                r.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
        r.getNavigation().stop();
        if(job.fetched||job.step==Step.HEAT)r.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
        job.cook=null;
        job.bench=null;
    }
    static boolean busy(Resident r){
        if(!(r.level() instanceof ServerLevel w))return false;
        for(var job:orders.getOrDefault(w,Map.of()).values())if(job.cook==r)return true;
        return false;
    }

    // Use the same connected floor as the server. A rack above a prep counter
    // shares its work spot, and another cook cannot claim either mid-order.
    private static Post station(ServerLevel w,BarLayout layout,Collection<Ticket> jobs,
                                String id,BlockPos from){
        var block=layout.nearest((pos,state)->{
            if(!Decor.id(state).equals(id))return false;
            if(id.equals("copper_pan_rack")?!KitchenBlocks.hasPan(state):pos.getY()!=from.getY())return false;
            var stand=pos.atY(from.getY()).relative(state.getValue(HORIZONTAL_FACING));
            if(!layout.reachable(stand))return false;
            var post=new Post(pos,stand);
            for(var j:jobs)if(j.bench!=null&&j.bench.uses(post))return false;
            return true;
        },from);
        if(block==null)return null;
        return new Post(block,block.atY(from.getY()).relative(w.getBlockState(block).getValue(HORIZONTAL_FACING)));
    }
    private static Bench survey(ServerLevel w,Ticket job,Resident r,Collection<Ticket> jobs){
        var layout=new BarLayout(w,job.town,job.lot);
        if(!layout.reachable(job.pass.stand))return null;
        var from=r.blockPosition().atY(job.pass.stand.getY());
        var prep=station(w,layout,jobs,"kitchen_prep_counter",from);
        if(prep==null)return null;
        var rack=station(w,layout,jobs,"copper_pan_rack",prep.block);
        var oven=station(w,layout,jobs,"stone_hearth_oven",prep.block);
        return rack==null||oven==null?null:new Bench(prep,rack,oven);
    }

    static boolean tick(ServerLevel w,Resident r,Town t){
        var queue=orders.computeIfAbsent(w,k->new LinkedHashMap<>());
        for(var job:queue.values())if(job.cook==r){
            if(job.batch()&&!InnStaff.onDuty(w,r)){cancel(w,job);return false;}
            return work(w,job);
        }
        if(r.tickCount%10!=0||!Hours.kitchen(w)||!r.getMainHandItem().isEmpty())return false;
        for(var job:queue.values()){
            if(job.cook!=null||job.step==Step.READY||!job.town.id.equals(t.id)||!job.intact(w))continue;
            var bench=survey(w,job,r,queue.values());
            if(bench==null)continue;
            return start(w,r,job,bench);
        }
        if(r.tickCount<r.nextPrep||!r.getOffhandItem().isEmpty())return false;
        r.nextPrep=r.tickCount+360+r.getRandom().nextInt(200);
        var lot=t.plan.lots.getFirst();
        var layout=new BarLayout(w,t,lot);
        var pass=layout.nearest((p,state)->Decor.id(state).equals("kitchen_serving_counter")
            &&!queue.containsKey(p)&&w.isEmptyBlock(p.above()),r.workplace());
        if(pass==null)return false;
        var post=new Post(pass,pass.relative(w.getBlockState(pass).getValue(HORIZONTAL_FACING)));
        var food=r.getRandom().nextBoolean()?"bread":"baked_potato";
        var batch=new Ticket(t,lot,post,List.of(food),List.of(),w.getGameTime()+320);
        var bench=survey(w,batch,r,queue.values());
        if(bench==null)return false;
        queue.put(pass,batch);
        return start(w,r,batch,bench);
    }
    private static boolean start(ServerLevel w,Resident r,Ticket job,Bench bench){
        r.changeService();
        job.cook=r;
        job.bench=bench;
        job.lastTick=w.getGameTime();
        return work(w,job);
    }
    private static boolean work(ServerLevel w,Ticket job){
        if(!job.intact(w)){cancel(w,job);return false;}
        var r=job.cook;
        job.lastTick=w.getGameTime();
        var b=job.bench;
        var post=switch(job.step){
            case PAN,RETURN -> b.rack;
            case PREP -> b.prep;
            case HEAT -> b.oven;
            case FETCH -> {
                var shelf=job.sources.get(job.plates);
                yield new Post(shelf.shelf(),shelf.stand());
            }
            case PLATE -> job.pass;
            case READY -> throw new IllegalStateException("Finished order assigned to cook");
        };
        boolean tend=job.step==Step.HEAT&&job.progress>8&&job.progress<8+46*job.keys.size();
        var stand=tend&&b.prep.stand.distSqr(b.oven.stand)==1?b.prep.stand:post.stand;
        if(!Dining.walk(w,r,stand,.72)&&!tend)return true;
        float yaw=(float)Math.toDegrees(Math.atan2(r.getX()-post.block.getX()-.5,post.block.getZ()+.5-r.getZ()));
        r.setYRot(yaw);
        r.setYBodyRot(yaw);
        BarService.face(r,post.block);
        // Crowds can push a cook away from a worktop. Resume at the same
        // step only once the cook is back within reach.
        int elapsed=job.progress++;
        if(elapsed==0||job.step==Step.PREP&&elapsed%9==0)r.wave();
        switch(job.step){
            case PAN -> {
                if(elapsed<8)break;
                if(!KitchenBlocks.hasPan(w.getBlockState(post.block))){cancel(w,job);return false;}
                KitchenBlocks.pan(w,post.block,false);
                r.setItemSlot(EquipmentSlot.MAINHAND,KitchenBlocks.panItem());
                job.next(Step.PREP);
            }
            case PREP -> {
                int index=elapsed/36;
                if(index>=job.keys.size()){
                    KitchenBlocks.prep(w,post.block,"");
                    r.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Market.goods.get(job.keys.getFirst()).item()));
                    job.next(Step.HEAT);
                }else if(elapsed%36==0)KitchenBlocks.prep(w,post.block,job.keys.get(index));
            }
            case HEAT -> {
                // Load the skillet, then step aside so the lit arch is visible.
                if(elapsed<8)break;
                if(elapsed==8){
                    r.wave();
                    r.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                    r.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
                }
                int dish=(elapsed-8)/46;
                if(dish>=job.keys.size()){
                    KitchenBlocks.bake(w,post.block,"");
                    r.wave();
                    r.setItemSlot(EquipmentSlot.MAINHAND,KitchenBlocks.panItem());
                    if(job.batch())job.next(Step.RETURN);
                    else nextPlate(job);
                }else{
                    if((elapsed-8)%46==0)KitchenBlocks.bake(w,post.block,job.keys.get(dish));
                    if(elapsed%7==0){
                        var mouth=Vec3.atCenterOf(post.block).relative(w.getBlockState(post.block).getValue(HORIZONTAL_FACING),.48);
                        w.sendParticles(ParticleTypes.SMOKE,mouth.x,mouth.y+.22,mouth.z,1,.08,.03,.08,.01);
                    }
                }
            }
            case FETCH -> {
                if(elapsed<6)break;
                if(!KitchenBlocks.takePlate(w,post.block)){cancel(w,job);return false;}
                job.fetched=true;
                r.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Ages.item("empty_plate")));
                job.next(Step.PLATE);
            }
            case PLATE -> {
                if(elapsed<8)break;
                if(!plate(w,job)){cancel(w,job);return false;}
                if(job.plates==job.keys.size())job.next(Step.RETURN);
                else nextPlate(job);
            }
            case RETURN -> {
                if(elapsed>=8){
                    if(job.batch())finish(w,job,false);
                    else{
                        release(w,job);
                        job.next(Step.READY);
                    }
                }
            }
        }
        return true;
    }
    private static void nextPlate(Ticket job){
        job.next(job.sources.get(job.plates).shelf().equals(job.pass.block)?Step.PLATE:Step.FETCH);
    }
    private static boolean plate(ServerLevel w,Ticket job){
        var pass=job.pass.block;
        if(job.fetched){
            job.cook.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
            job.fetched=false;
        }else if(!KitchenBlocks.takePlate(w,pass))return false;
        int i=job.plates++,count=job.keys.size();
        var plate=new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w){
            @Override public boolean shouldBeSaved(){return false;}
        };
        plate.setItemStack(new ItemStack(Ages.item("plated_"+job.keys.get(i))));
        plate.setItemTransform(ItemDisplayContext.NONE);
        plate.setTransformation(new com.mojang.math.Transformation(null,null,new Vector3f(count==1?.49f:.37f),null));
        double x=count==1||count==3&&i==2?0:i%2==0?-.215:.215;
        double z=count<=2?0:i<2?-.215:.215;
        plate.snapTo(Vec3.atBottomCenterOf(pass).add(x,1.006,z));
        if(!w.addFreshEntity(plate))return false;
        job.meals.add(plate);
        return true;
    }
}
